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
        val audio = ByteArray(44).also { "RIFF0000WAVE".toByteArray().copyInto(it) }
        val result = PackImporter.unpack(zip("pack.json" to manifest.toByteArray(), "sample.wav" to audio), temp.newFolder())
        assertEquals("sample", result.clips.single().id)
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
