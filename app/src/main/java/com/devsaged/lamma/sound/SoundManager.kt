package com.devsaged.lamma.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.devsaged.lamma.domain.sound.CommentaryEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Offline playback of the bundled and imported voice/effect packs.
 * No network: packs live in assets (bundled) or filesDir/sound_packs (imported).
 */
class SoundManager(private val context: Context) {

    @Serializable
    data class ClipMeta(val id: String, val category: String, val text: String, val file: String)

    @Serializable
    data class PackMeta(val name: String, val dialect: String, val clips: List<ClipMeta>)

    private val json = Json { ignoreUnknownKeys = true }
    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        ).build()

    private var volume: Float = 0.8f
    @Volatile private var loadedPack: List<Pair<ClipMeta, Int>> = emptyList() // meta -> soundPool id

    fun setVolume(v: Float) { volume = v.coerceIn(0f, 1f) }

    /** Load the bundled default pack from assets. */
    suspend fun loadBundledPack(packDir: String = "audio/filasteeni_default") = withContext(Dispatchers.IO) {
        val meta = runCatching {
            context.assets.open("$packDir/pack.json").bufferedReader().use { it.readText() }
        }.getOrNull() ?: return@withContext
        val parsed = json.decodeFromString(PackMeta.serializer(), meta)
        loadedPack = parsed.clips.mapNotNull { clip ->
            runCatching {
                val afd = context.assets.openFd("$packDir/${clip.file}")
                clip to pool.load(afd, 1)
            }.getOrNull()
        }
    }

    /** Import an additional pack directory (already copied into filesDir). */
    suspend fun loadImportedPack(name: String) = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "sound_packs/$name")
        val metaFile = File(dir, "pack.json")
        if (!metaFile.exists()) return@withContext
        val parsed = json.decodeFromString(PackMeta.serializer(), metaFile.readText())
        loadedPack = parsed.clips.mapNotNull { clip ->
            val f = File(dir, clip.file)
            if (f.exists()) runCatching { clip to pool.load(f.absolutePath, 1) }.getOrNull() else null
        }
    }

    /** Play a selected clip; returns false when nothing could play. */
    fun play(clipId: String): Boolean {
        val found = loadedPack.firstOrNull { it.first.id == clipId } ?: return false
        pool.play(found.second, volume, volume, 1, 0, 1f)
        return true
    }

    /** Available clips as engine metadata. */
    fun availableClips(): List<CommentaryEngine.Clip> = loadedPack.map { (m, _) ->
        CommentaryEngine.Clip(m.id, runCatching {
            CommentaryEngine.Category.valueOf(m.category)
        }.getOrDefault(CommentaryEngine.Category.RANDOM_BANTER), m.text)
    }

    fun release() = pool.release()
}
