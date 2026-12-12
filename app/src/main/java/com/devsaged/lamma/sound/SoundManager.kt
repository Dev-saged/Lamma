package com.devsaged.lamma.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.devsaged.lamma.domain.sound.CommentaryEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap

class SoundManager(private val context: Context) {
    @Serializable data class ClipMeta(val id: String, val category: String, val text: String, val file: String)
    @Serializable data class PackMeta(val name: String, val dialect: String, val clips: List<ClipMeta>)

    private val updates = Mutex()
    private val ready = ConcurrentHashMap.newKeySet<Int>()
    private val pool = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build(),
    ).build().apply { setOnLoadCompleteListener { _, id, status -> if (status == 0) ready.add(id) } }
    @Volatile private var defaults: List<Pair<ClipMeta, Int>> = emptyList()
    @Volatile private var extra: List<Pair<ClipMeta, Int>> = emptyList()
    private val root get() = File(context.filesDir, "sound_packs")
    private val installed get() = File(root, "installed")
    private val previous get() = File(root, "previous")

    suspend fun initialize() = withContext(Dispatchers.IO) { updates.withLock {
        val base = "audio/default_pack"
        defaults = runCatching {
            val manifest = context.assets.open("$base/pack.json").bufferedReader().use { it.readText() }
            Json.decodeFromString(PackMeta.serializer(), manifest).clips.mapNotNull { clip ->
                runCatching { context.assets.openFd("$base/${clip.file}").use { clip to pool.load(it, 1) } }.getOrNull()
            }
        }.getOrDefault(emptyList())
        if (!installed.exists() && previous.exists()) previous.renameTo(installed)
        loadInstalled()
    } }

    suspend fun install(input: InputStream): String = withContext(Dispatchers.IO) { updates.withLock {
        root.mkdirs()
        val staging = java.nio.file.Files.createTempDirectory(root.toPath(), "pending-").toFile()
        try {
            val manifest = PackImporter.unpack(input, staging)
            previous.deleteRecursively()
            if (installed.exists()) check(installed.renameTo(previous))
            if (!staging.renameTo(installed)) {
                previous.renameTo(installed)
                error("Unable to store the new audio pack")
            }
            loadInstalled()
            previous.deleteRecursively()
            manifest.name
        } finally { staging.deleteRecursively() }
    } }

    fun packName(): String? = runCatching { PackImporter.validatedManifest(installed).name }.getOrNull()

    suspend fun removePack() = withContext(Dispatchers.IO) { updates.withLock {
        check(installed.deleteRecursively())
        previous.deleteRecursively()
        loadInstalled()
    } }

    private fun loadInstalled() {
        extra.forEach { (_, id) -> pool.unload(id); ready.remove(id) }
        extra = runCatching {
            PackImporter.validatedManifest(installed).clips.map { clip -> clip to pool.load(File(installed, clip.file).absolutePath, 1) }
        }.getOrDefault(emptyList())
    }

    fun play(clipId: String, volume: Float): Boolean {
        val found = (extra + defaults).firstOrNull { it.first.id == clipId && it.second in ready } ?: return false
        val v = volume.coerceIn(0f, 1f)
        return pool.play(found.second, v, v, 1, 0, 1f) != 0
    }

    fun availableClips(): List<CommentaryEngine.Clip> = (extra + defaults).filter { it.second in ready }
        .distinctBy { it.first.id }.map { (m, _) ->
            CommentaryEngine.Clip(m.id, CommentaryEngine.Category.valueOf(m.category), m.text)
        }
}
