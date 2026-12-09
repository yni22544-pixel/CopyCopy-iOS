package com.purecopy.ios.data

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.posix.memcpy

@OptIn(ExperimentalForeignApi::class)
actual object FileStore {
    private val fm = NSFileManager.defaultManager

    private fun root(): String {
        val dirs = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true)
        return (dirs.firstOrNull() as? String) ?: "./"
    }

    private fun abs(rel: String): String = root().trimEnd('/') + "/" + rel.trimStart('/')

    private fun parentOf(path: String): String =
        if (path.contains('/')) path.substringBeforeLast('/') else path

    actual fun ensureDir(rel: String): Boolean {
        val path = abs(rel)
        return fm.createDirectoryAtPath(
            path,
            withIntermediateDirectories = true,
            attributes = null,
            error = null,
        ) || fm.fileExistsAtPath(path)
    }

    actual fun write(rel: String, bytes: ByteArray): Boolean {
        val path = abs(rel)
        fm.createDirectoryAtPath(parentOf(path), withIntermediateDirectories = true, attributes = null, error = null)
        val data = bytesToNSData(bytes)
        return fm.createFileAtPath(path, contents = data, attributes = null)
    }

    actual fun readBytes(rel: String): ByteArray? {
        val path = abs(rel)
        if (!fm.fileExistsAtPath(path)) return null
        val data = fm.contentsAtPath(path) ?: return null
        val length = data.length.toInt()
        if (length <= 0) return ByteArray(0)
        val out = ByteArray(length)
        out.usePinned { pinned -> memcpy(pinned.addressOf(0), data.bytes, data.length) }
        return out
    }

    actual fun readText(rel: String): String? = readBytes(rel)?.decodeToString()

    actual fun exists(rel: String): Boolean = fm.fileExistsAtPath(abs(rel))

    actual fun size(rel: String): Long {
        val path = abs(rel)
        val attrs = fm.attributesOfItemAtPath(path, error = null) ?: return 0L
        return (attrs["NSFileSize"] as? NSNumber)?.longLongValue ?: 0L
    }

    actual fun delete(rel: String) {
        fm.removeItemAtPath(abs(rel), error = null)
    }

    actual fun list(rel: String): List<String> {
        val items = fm.contentsOfDirectoryAtPath(abs(rel), error = null) ?: return emptyList()
        return items.mapNotNull { it as? String }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun bytesToNSData(bytes: ByteArray): NSData {
    if (bytes.isEmpty()) return NSData()
    return bytes.usePinned { pinned ->
        NSData.create(bytes = pinned.addressOf(0), length = bytes.size.toULong())
    }
}
