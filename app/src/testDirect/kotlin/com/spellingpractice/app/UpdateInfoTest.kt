package com.spellingpractice.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class UpdateInfoTest {
    @get:Rule val folder = TemporaryFolder()

    // SHA-256 of "app"
    private val info = UpdateInfo(3, "0.3", "https://example.com/a.apk", "a172cedcae47474b615c54d510a5d84a8dea3032e958587430b413538be3f333")

    @Test fun `reads a published version and ignores fields added later`() {
        val text = """{"versionCode":3,"versionName":"0.3","url":"https://example.com/a.apk","sha256":"${info.sha256}","added":1}"""
        assertEquals(info, UpdateInfo.parse(text))
    }

    @Test fun `downloads once, then reuses the file and clears older ones`() {
        File(folder.root, "2.apk").writeText("old")
        var downloads = 0
        val open = { _: String -> downloads++; "app".byteInputStream() }
        fetchUpdate(info, folder.root, open)
        val file = fetchUpdate(info, folder.root, open)
        assertEquals("app", file.readText())
        assertEquals(1, downloads)
        assertEquals(listOf("3.apk"), folder.root.list()!!.toList())
    }

    @Test fun `a damaged download is thrown away`() {
        assertThrows(IOException::class.java) { fetchUpdate(info, folder.root) { "ap".byteInputStream() } }
        assertTrue(folder.root.list()!!.isEmpty())
    }
}
