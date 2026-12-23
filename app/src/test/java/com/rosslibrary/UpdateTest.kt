package com.rosslibrary

import com.rosslibrary.update.ApkDownloader
import com.rosslibrary.update.UpdateError
import com.rosslibrary.update.UpdateException
import com.rosslibrary.update.UpdateInfo
import com.rosslibrary.update.UpdateRules
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class UpdateTest {
    private val dir: File = Files.createTempDirectory("upd").toFile()
    private val body = "contenuto dell'apk"
    private val sha = MessageDigest.getInstance("SHA-256").digest(body.toByteArray()).joinToString("") { "%02x".format(it) }
    private fun downloader() = ApkDownloader(OkHttpClient(), retryDelayMs = 1, space = { _, _ -> true })

    @Test fun resumesAPartialFile() = runBlocking {
        MockWebServer().use { s ->
            s.start()
            val info = UpdateInfo(2, "0.2.0", s.url("/a.apk").toString(), sha, body.length.toLong())
            File(dir, ApkDownloader.partName(info)).writeText(body.take(5))
            s.enqueue(MockResponse(code = 206, body = body.drop(5)))
            assertEquals(body, downloader().download(info, dir).readText())
            assertEquals("bytes=5-", s.takeRequest().headers["Range"])
        }
    }

    @Test fun wrongHashIsDeleted() = runBlocking {
        MockWebServer().use { s ->
            s.start()
            s.enqueue(MockResponse(body = "file alterato!!!!!"))
            try {
                downloader().download(UpdateInfo(2, "0.2.0", s.url("/a.apk").toString(), sha), dir)
                fail()
            } catch (e: UpdateException) {
                assertEquals(UpdateError.HASH, e.kind)
            }
            assertTrue(dir.listFiles()!!.isEmpty())
        }
    }

    @Test fun rejectsInsecureInfo() {
        val ok = """{"versionCode":2,"versionName":"0.2.0","apkUrl":"https://x/a.apk","sha256":"$sha"}"""
        val info = UpdateRules.parse(Json, ok)
        assertTrue(UpdateRules.isNewer(info, 1))
        assertFalse(UpdateRules.isNewer(info, 2))
        assertTrue(runCatching { UpdateRules.parse(Json, ok.replace("https", "http")) }.isFailure)
        assertTrue(runCatching { UpdateRules.parse(Json, ok.replace(sha, "abc")) }.isFailure)
    }
}
