package app.wakt.domain.dhikr

/**
 * Tasbih presets. Arabic is language-independent; transliteration and meaning come from string
 * resources (`dhikr_tr_<key>`, `dhikr_meaning_<key>`), so nothing translated is stored.
 */
enum class Dhikr(val key: String, val arabic: String, val defaultTarget: Int) {
    SUBHANALLAH("subhanallah", "سُبْحَانَ اللّٰهِ", 33),
    ALHAMDULILLAH("alhamdulillah", "اَلْحَمْدُ لِلّٰهِ", 33),
    ALLAHU_AKBAR("allahu_akbar", "اَللّٰهُ أَكْبَرُ", 33),
    TAHLIL("tahlil", "لَا إِلٰهَ إِلَّا اللّٰهُ", 100),
    ASTAGHFIRULLAH("astaghfirullah", "أَسْتَغْفِرُ اللّٰهَ", 100),
    SUBHANALLAHI_WA_BIHAMDIHI("subhanallahi_wa_bihamdihi", "سُبْحَانَ اللّٰهِ وَبِحَمْدِهِ", 100),
    HAWQALA("hawqala", "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللّٰهِ", 33),
    SALAWAT("salawat", "اَللّٰهُمَّ صَلِّ عَلَىٰ مُحَمَّدٍ وَعَلَىٰ آلِ مُحَمَّدٍ", 33),
    TAHLIL_FULL(
        "tahlil_full",
        "لَا إِلٰهَ إِلَّا اللّٰهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَىٰ كُلِّ شَيْءٍ قَدِيرٌ",
        100,
    );

    companion object {
        fun fromKey(key: String): Dhikr? = entries.firstOrNull { it.key == key }
    }
}

/** Fixed sequences from the Sunnah. Each step auto-advances once its count is reached. */
enum class TasbihRoutine(val key: String, val steps: List<Pair<Dhikr, Int>>) {
    /** Sahih Muslim 597: 33 + 33 + 33, completing a hundred with the full tahlil. */
    AFTER_SALAH(
        "after_salah",
        listOf(Dhikr.SUBHANALLAH to 33, Dhikr.ALHAMDULILLAH to 33, Dhikr.ALLAHU_AKBAR to 33, Dhikr.TAHLIL_FULL to 1),
    ),

    /** Tasbih Fatimah, Sahih al-Bukhari 3113 / Muslim 2727: 33 + 33 + 34 at bedtime. */
    BEFORE_SLEEP(
        "before_sleep",
        listOf(Dhikr.SUBHANALLAH to 33, Dhikr.ALHAMDULILLAH to 33, Dhikr.ALLAHU_AKBAR to 34),
    );

    companion object {
        fun fromKey(key: String): TasbihRoutine? = entries.firstOrNull { it.key == key }
    }
}

/** What the counter is counting. [key] is what gets persisted. */
sealed interface TasbihMode {
    val key: String

    data class Single(val dhikr: Dhikr) : TasbihMode { override val key get() = "d:${dhikr.key}" }
    data class Routine(val routine: TasbihRoutine) : TasbihMode { override val key get() = "r:${routine.key}" }
    /** A dua from the library, repeated its prescribed number of times. */
    data class Dua(val duaId: String) : TasbihMode { override val key get() = "u:$duaId" }
    /** Just a number, no text, no target. */
    data object Free : TasbihMode { override val key get() = "free" }

    companion object {
        val Default: TasbihMode = Routine(TasbihRoutine.AFTER_SALAH)

        fun fromKey(key: String?): TasbihMode = when {
            key == null -> Default
            key == "free" -> Free
            key.startsWith("d:") -> Dhikr.fromKey(key.drop(2))?.let(::Single) ?: Default
            key.startsWith("r:") -> TasbihRoutine.fromKey(key.drop(2))?.let(::Routine) ?: Default
            key.startsWith("u:") -> Dua(key.drop(2))
            else -> Default
        }
    }
}

/** Where the counter stands. [rounds] counts completed targets (or whole routines). */
data class TasbihProgress(val step: Int = 0, val count: Int = 0, val rounds: Int = 0)

/** How a tap should feel. */
enum class TasbihPulse {
    /** An ordinary bead. */
    TICK,
    /** Every 33rd bead of an open-ended count. */
    MILESTONE,
    /** A routine moved on to its next dhikr. */
    STEP,
    /** The target (or the whole routine) is complete. */
    DONE,
}

data class TasbihTap(val progress: TasbihProgress, val pulse: TasbihPulse)

/**
 * Pure counting rules. [targets] holds one target per step; 0 means open-ended (single step only).
 * After DONE the count stays on the target so it can be seen; the next tap starts a fresh round.
 */
object TasbihEngine {
    const val MILESTONE_EVERY = 33

    fun isFinished(targets: List<Int>, p: TasbihProgress): Boolean {
        val target = targets.getOrNull(p.step) ?: return false
        return target > 0 && p.step == targets.lastIndex && p.count >= target
    }

    fun tap(targets: List<Int>, p: TasbihProgress): TasbihTap {
        require(targets.isNotEmpty()) { "at least one step" }
        val start = if (isFinished(targets, p) || p.step > targets.lastIndex) TasbihProgress(rounds = p.rounds) else p
        val target = targets[start.step]
        val count = start.count + 1
        return when {
            target <= 0 -> TasbihTap(start.copy(count = count), if (count % MILESTONE_EVERY == 0) TasbihPulse.MILESTONE else TasbihPulse.TICK)
            count < target -> TasbihTap(start.copy(count = count), TasbihPulse.TICK)
            start.step < targets.lastIndex -> TasbihTap(start.copy(step = start.step + 1, count = 0), TasbihPulse.STEP)
            else -> TasbihTap(start.copy(count = count, rounds = start.rounds + 1), TasbihPulse.DONE)
        }
    }

    /** Takes one bead back. Steps back into the previous dhikr of a routine when at its start. */
    fun undo(targets: List<Int>, p: TasbihProgress): TasbihProgress = when {
        isFinished(targets, p) -> p.copy(count = p.count - 1, rounds = (p.rounds - 1).coerceAtLeast(0))
        p.count > 0 -> p.copy(count = p.count - 1)
        p.step > 0 -> p.copy(step = p.step - 1, count = (targets[p.step - 1] - 1).coerceAtLeast(0))
        else -> p
    }

    /** 0..1 across the whole routine, for the ring. Open-ended counts wrap every 33. */
    fun fraction(targets: List<Int>, p: TasbihProgress): Float {
        val total = targets.sum()
        if (targets.any { it <= 0 } || total <= 0) return (p.count % MILESTONE_EVERY) / MILESTONE_EVERY.toFloat()
        val done = targets.take(p.step).sum() + p.count
        return (done.toFloat() / total).coerceIn(0f, 1f)
    }
}
