package com.perqa.byebox.core

import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ApkTransferTest {
    @get:Rule val folder = TemporaryFolder()
    private val sha = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"

    @Test fun verifiesBeforePublishing() = runBlocking {
        val apk = saveVerifiedApk("abc".byteInputStream(), folder.root, -1, sha.uppercase()) { _, _ ->
            assertTrue(folder.root.list()!!.none { it.endsWith(".apk") })
        }
        assertEquals("apk", apk.extension)
        assertEquals("abc", apk.readText())
    }

    @Test fun rejectsWrongLengthAndChecksum() {
        for ((size, hash) in listOf(2L to sha, 4L to sha, 3L to "0".repeat(64))) {
            assertThrows(IllegalStateException::class.java) {
                runBlocking { saveVerifiedApk("abc".byteInputStream(), folder.root, size, hash) { _, _ -> } }
            }
            assertTrue(folder.root.list()!!.isEmpty())
        }
    }

    @Test fun cancellationPreservesPreviousApk() = runBlocking {
        val previous = folder.newFile("byebox-old.apk")
        val job = launch {
            saveVerifiedApk("abc".byteInputStream(), folder.root, 3, sha) { _, _ -> cancel() }
        }
        job.join()
        assertTrue(job.isCancelled)
        assertEquals(listOf(previous), folder.root.listFiles()!!.toList())
    }
}
