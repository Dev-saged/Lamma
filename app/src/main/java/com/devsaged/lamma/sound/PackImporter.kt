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
            require(identifier.matches(clip.id) && fileName.matches(clip.file) && clip.file.endsWith(".wav"))
            require(clip.text.length <= 240)
            val category = CommentaryEngine.Category.valueOf(clip.category)
            require(category !in setOf(CommentaryEngine.Category.ROUND_SFX, CommentaryEngine.Category.CELEBRATION_SFX))
            val audio = File(root, clip.file)
            require(audio.length() in 44L..400_000L)
            val header = ByteArray(12).also { bytes -> java.io.DataInputStream(audio.inputStream()).use { it.readFully(bytes) } }
            require(String(header, 0, 4, Charsets.US_ASCII) == "RIFF" && String(header, 8, 4, Charsets.US_ASCII) == "WAVE")
        }
        require(root.list().orEmpty().toSet() == pack.clips.map { it.file }.toSet() + "pack.json")
        return pack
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
