package app.wakt.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.wakt.data.local.WaktDatabase
import app.wakt.data.local.entity.SquadMemberCacheEntity
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.data.repository.IbadahRepository
import app.wakt.domain.engine.LunarSeason
import app.wakt.domain.model.DeedCategory
import app.wakt.domain.model.Prayer
import app.wakt.domain.model.PrayerStatus
import app.wakt.domain.model.RankTier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** Runs the real Room + DataStore write path on-device against an in-memory database. */
@RunWith(AndroidJUnit4::class)
class IbadahRepositoryTest {

    private class TestClock(var date: LocalDate) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?): Clock = this
        override fun instant(): Instant = date.atTime(12, 0).toInstant(ZoneOffset.UTC)
    }

    private val today = LocalDate.of(2026, 12, 10)
    private lateinit var db: WaktDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var storeFile: File
    private lateinit var clock: TestClock
    private lateinit var repo: IbadahRepository

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, WaktDatabase::class.java).build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        storeFile = File(context.cacheDir, "test_${System.nanoTime()}.preferences_pb")
        val prefs = UserPreferencesRepository(PreferenceDataStoreFactory.create(scope = scope) { storeFile })
        clock = TestClock(today)
        repo = IbadahRepository(db, prefs, clock)
    }

    @After fun tearDown() {
        db.close()
        scope.cancel()
        storeFile.delete()
    }

    private suspend fun prayAll(date: LocalDate, status: PrayerStatus = PrayerStatus.ON_TIME) =
        Prayer.entries.map { repo.logPrayer(date, it, status) }

    @Test fun perfectDayHitsLevel4AndCorrectXp() = runBlocking {
        prayAll(today)
        repo.logDeed(today, DeedCategory.SADAQAH)
        val day = db.dailyLogDao().get(today)!!
        assertEquals(750 + 90, day.totalXp) // 60 * 1.5
        assertEquals(4, day.contributionLevel)
        assertEquals(840, repo.observeStats().first()!!.lifetimeXp)
    }

    @Test fun multiplierAppliesRetroactivelyAndIsRemovedOnUnlog() = runBlocking {
        repo.logDeed(today, DeedCategory.SADAQAH)
        assertEquals(60, db.dailyLogDao().get(today)!!.totalXp)
        prayAll(today, PrayerStatus.PRAYED)
        assertEquals(500 + 90, db.dailyLogDao().get(today)!!.totalXp)
        val result = repo.logPrayer(today, Prayer.ISHA, PrayerStatus.NONE)
        assertEquals(400 + 60, db.dailyLogDao().get(today)!!.totalXp)
        assertEquals(-130, result.xpDelta)
    }

    @Test fun quranCapAndDeedRemoval() = runBlocking {
        repo.logDeed(today, DeedCategory.QURAN_PAGE, quantity = 8)
        val second = repo.logDeed(today, DeedCategory.QURAN_PAGE, quantity = 8)
        assertEquals(200, db.dailyLogDao().get(today)!!.totalXp)
        assertEquals(40, second.xpDelta) // only 2 of the 8 pages counted
        val id = db.deedLogDao().forDate(today).last().id
        repo.removeDeed(id)
        assertEquals(160, db.dailyLogDao().get(today)!!.totalXp)
        assertNull(repo.removeDeed(9_999))
    }

    @Test fun rankUpFlagFiresOnTheCrossingLog() = runBlocking {
        val results = prayAll(today) // 150 each: 150, 300, 450, 600 ← crosses 500
        assertEquals(listOf(false, false, false, true, false), results.map { it.rankedUp })
        assertEquals(RankTier.SALIK, results.last().rankAfter.tier)
    }

    @Test fun streaksAcrossDays() = runBlocking {
        for (i in 3 downTo 1) prayAll(today.minusDays(i.toLong()))
        repo.logPrayer(today, Prayer.FAJR, PrayerStatus.PRAYED) // today in progress
        val stats = repo.observeStats().first()!!
        assertEquals(3, stats.strictFardStreak)
        assertEquals(4, stats.activeIbadahStreak)
        assertEquals(3, stats.bestStrictFardStreak)
    }

    @Test fun excusedModeFreezesStreakAndPersistsDays() = runBlocking {
        clock.date = today.minusDays(5)
        prayAll(clock.date.minusDays(1))
        prayAll(clock.date)                       // streak = 2
        clock.date = clock.date.plusDays(1)
        repo.setExcusedMode(true)                 // travel for 3 days, nothing logged
        clock.date = clock.date.plusDays(3)
        repo.setExcusedMode(false)
        val frozen = (1..4).map { db.dailyLogDao().get(today.minusDays(5).plusDays(it.toLong()))!!.excused }
        assertEquals(listOf(true, true, true, true), frozen)
        prayAll(today.minusDays(1))
        val stats = repo.observeStats().first()!!
        assertEquals(3, stats.strictFardStreak)
    }

    @Test fun seasonXpOnlyCountsCurrentLunarMonth() = runBlocking {
        val lastSeasonDay = generateSequence(today) { it.minusDays(1) }
            .first { LunarSeason.idFor(it) != LunarSeason.idFor(today) }
        prayAll(lastSeasonDay)
        prayAll(today)
        val stats = repo.observeStats().first()!!
        assertEquals(1500, stats.lifetimeXp)
        assertEquals(750, stats.seasonXp)
        assertEquals(LunarSeason.idFor(today), stats.seasonId)
    }

    @Test fun heatmapRangeAndPendingSync() = runBlocking {
        prayAll(today.minusDays(10))
        prayAll(today)
        val range = repo.observeHeatmap(today.minusDays(7), today).first()
        assertEquals(listOf(today), range.map { it.date })
        assertEquals(2, db.dailyLogDao().pendingSync().size)
    }

    @Test fun squadCacheReplaceAndLevelsConverter() = runBlocking {
        val dao = db.squadMemberDao()
        fun member(id: String, xp: Int) = SquadMemberCacheEntity("s1", id, id, null, xp, xp, 3, listOf(0, 1, 2, 3, 4, 4, 3), updatedAt = 0)
        dao.replaceSquad("s1", listOf(member("a", 10), member("b", 30)))
        dao.replaceSquad("s1", listOf(member("b", 30), member("c", 20)))
        val board = dao.observeSeasonLeaderboard("s1").first()
        assertEquals(listOf("b", "c"), board.map { it.userId })
        assertEquals(listOf(0, 1, 2, 3, 4, 4, 3), board.first().last7Levels)
        dao.markNudged("s1", "c", "2026-12-10:ASR")
        assertEquals("2026-12-10:ASR", dao.observeSeasonLeaderboard("s1").first().last().lastNudgedWakt)
        assertFalse(board.any { it.userId == "a" })
        assertTrue(board.all { it.strictFardStreak == 3 })
    }
}
