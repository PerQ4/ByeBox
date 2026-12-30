package com.v2ray.ang.core

import java.io.File
import java.security.MessageDigest

internal object BundledGeoData {
    // Older versions copied the packaged databases here once. Xray now reads APK
    // assets on a filesystem miss, so only retire byte-identical legacy copies.
    private val legacy = mapOf(
        "geoip.dat" to (18534419L to "7806115947f8a704d347fa103aa83aadc2cd531a72b82c44d991d598ac23eae9"),
        "geosite.dat" to (8659692L to "725397e93d0043146973220c106eb7e53ccbfd39508a63389e9fa0f7d616c06d")
    )

    fun migrate(folder: File) {
        legacy.forEach { (name, previous) ->
            retireCopy(File(folder, name), previous.first, previous.second)
        }
    }

    internal fun retireCopy(file: File, length: Long, expected: String) {
        if (file.length() != length) return
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(65536)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        if (digest.digest().joinToString("") { "%02x".format(it) } != expected) return
        val backup = File(file.parentFile, file.name + ".bundled.bak")
        if (!backup.exists()) check(file.renameTo(backup) || !file.exists())
    }
}
