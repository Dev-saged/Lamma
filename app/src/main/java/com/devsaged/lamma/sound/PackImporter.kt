package com.devsaged.lamma.sound

import com.devsaged.lamma.domain.sound.CommentaryEngine
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

/** Imports one offline speech pack without trusting paths or ZIP size declarations. */
object PackImporter {
    private val fileName = Regex("(?:pack\\.json|[a-zA-Z0-9_-]{1,65}\\.wav)")
    private val identifier = Regex("[a-zA-Z0-9_-]{1,65}")
    private val json = Json { ignoreUnknownKeys = true }

    internal fun validatedManifest(root: File): SoundManager.PackMeta {
        val manifest = File(root, "pack.json")
        require(manifest.length() in 1L..64_000L)
        val pack = json.decodeFromString(SoundManager.PackMeta.serializer(), manifest.readText())
        require(pack.name.isNotBlank() && pack.name.length <= 80 && pack.dialect.length <= 80)
        require(pack.clips.size in 1..64 && pack.clips.distinctBy { it.id }.size == pack.clips.size)
        for (clip in pack.clips) {
            require(identifier.matches(clip.id) && !clip.id.startsWith("lamma_") && fileName.matches(clip.file) && clip.file.endsWith(".wav"))
            require(clip.text.length <= 240)
            val category = CommentaryEngine.Category.valueOf(clip.category)
            require(category !in setOf(CommentaryEngine.Category.ROUND_SFX, CommentaryEngine.Category.CELEBRATION_SFX))
            val audio = File(root, clip.file)
            require(audio.length() in 44L..400_000L)
            requirePcmWav(audio)

        }
        require(root.list().orEmpty().toSet() == pack.clips.map { it.file }.toSet() + "pack.json")
        return pack
    }

    private fun requirePcmWav(audio: File) {
        val bytes = audio.readBytes()
        val data = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        fun name(at: Int) = String(bytes, at, 4, Charsets.US_ASCII)
        require(name(0) == "RIFF" && name(8) == "WAVE")
        require(data.getInt(4).toLong() + 8L == bytes.size.toLong())
        var at = 12
        var format = false
        var sound = false
        while (at <= bytes.size - 8) {
            val size = data.getInt(at + 4)
            val start = at + 8
            require(size >= 0 && size <= bytes.size - start)
            when (name(at)) {
                "fmt " -> {
                    require(!format && size >= 16)
                    val sampleRate = data.getInt(start + 4)
                    require(data.getShort(start).toInt() == 1 && data.getShort(start + 2).toInt() == 1 &&
                        sampleRate in 8_000..48_000 && data.getInt(start + 8) == sampleRate * 2 &&
                        data.getShort(start + 12).toInt() == 2 && data.getShort(start + 14).toInt() == 16)
                    format = true
                }
                "data" -> {
                    require(format && !sound && size >= 2 && size % 2 == 0)
                    sound = true
                }
            }
            at = start + size + (size and 1)
        }
        require(format && sound && at == bytes.size)
    }

    fun unpack(input: InputStream, emptyDirectory: File): SoundManager.PackMeta {
        require(emptyDirectory.isDirectory && emptyDirectory.list().orEmpty().isEmpty())
        var total = 0
        var entries = 0
        val names = mutableSetOf<String>()
        ZipInputStream(input.buffered()).use { zip ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val entry = zip.nextEntry ?: break
                require(!entry.isDirectory && fileName.matches(entry.name) && names.add(entry.name) && ++entries <= 65)
                val limit = if (entry.name == "pack.json") 64_000 else 400_000
                var fileSize = 0
                File(emptyDirectory, entry.name).outputStream().use { out ->
                    while (true) {
                        val n = zip.read(buffer)
                        if (n < 0) break
                        fileSize += n; total += n
                        require(fileSize <= limit && total <= 12_000_000)
                        out.write(buffer, 0, n)
                    }
                }
                zip.closeEntry()
            }
        }
        return validatedManifest(emptyDirectory)
    }
}
