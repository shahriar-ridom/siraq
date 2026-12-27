package app.wakt.data.quran

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Where downloaded recitation and its queue live on the phone. */
@Singleton
class QuranFiles @Inject constructor(@param:ApplicationContext context: Context) {
    val root = File(context.filesDir, "quran")

    fun text(name: String) = File(root, name)
    fun audioDir(surah: Int) = File(root, "audio/$surah")
    fun audioFile(surah: Int, ayah: Int) = File(audioDir(surah), "$ayah.mp3")

    /** Written last by a finished download, so a half-done surah never counts as offline. */
    fun completeMarker(surah: Int) = File(audioDir(surah), ".complete")

    fun downloadedSurahs(): Set<Int> =
        File(root, "audio").listFiles().orEmpty().mapNotNull { dir -> dir.name.toIntOrNull()?.takeIf { completeMarker(it).exists() } }.toSet()

    fun deleteAudio(surah: Int) { audioDir(surah).deleteRecursively() }

    /** Removes the surah list and surahs saved as JSON by versions that fetched the text. */
    fun deleteFetchedText() {
        root.listFiles { f -> f.isFile && f.name.startsWith("surah") && f.name.endsWith(".json") }?.forEach { it.delete() }
    }

    /** Bytes used by downloaded recitation, for the storage line in the list. */
    fun audioBytes(): Long = File(root, "audio").walkTopDown().filter { it.isFile }.sumOf { it.length() }
}
