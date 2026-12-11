package com.devsaged.lamma.sound

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PackImporterTest {
    @get:Rule val temp = TemporaryFolder()
    private fun zip(vararg files: Pair<String, ByteArray>): ByteArrayInputStream {
        val stream = ByteArrayOutputStream()
        ZipOutputStream(stream).use { zip ->
            for ((name, data) in files) {
                zip.putNextEntry(ZipEntry(name)); zip.write(data); zip.closeEntry()
            }
        }
        return ByteArrayInputStream(stream.toByteArray())
    }

    @Test fun `accepts bounded flat pack with matching manifest`() {
        val manifest = """{"name":"Test","dialect":"ar","clips":[{"id":"sample","category":"COMEBACK","text":"Sample","file":"sample.wav"}]}"""
        val audio = java.nio.ByteBuffer.allocate(46).order(java.nio.ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(38); put("WAVEfmt ".toByteArray()); putInt(16)
            putShort(1); putShort(1); putInt(24000); putInt(48000); putShort(2); putShort(16)
            put("data".toByteArray()); putInt(2); putShort(9)
        }.array()
        val result = PackImporter.unpack(zip("pack.json" to manifest.toByteArray(), "sample.wav" to audio), temp.newFolder())
        assertEquals("sample", result.clips.single().id)
        assertThrows(IllegalArgumentException::class.java) {
            val truncated = audio.copyOf(44)
            PackImporter.unpack(zip("pack.json" to manifest.toByteArray(), "sample.wav" to truncated), temp.newFolder())
        }
    }

    @Test fun `rejects paths and oversized uncompressed entries`() {
        assertThrows(IllegalArgumentException::class.java) {
            PackImporter.unpack(zip("../sample.wav" to byteArrayOf(1)), temp.newFolder())
        }
        assertThrows(IllegalArgumentException::class.java) {
            PackImporter.unpack(zip("sample.wav" to ByteArray(400_001)), temp.newFolder())
        }
    }
}
