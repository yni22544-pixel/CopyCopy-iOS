package com.purecopy.ios.data

import java.io.File

actual object FileStore {
    private fun root(): File = CopyApp.appContext.filesDir

    private fun file(rel: String): File = File(root(), rel)

    actual fun ensureDir(rel: String): Boolean {
        val f = file(rel)
        return f.mkdirs() || f.exists()
    }

    actual fun write(rel: String, bytes: ByteArray): Boolean = runCatching {
        val f = file(rel)
        f.parentFile?.mkdirs()
        f.writeBytes(bytes)
        true
    }.getOrDefault(false)

    actual fun readBytes(rel: String): ByteArray? = runCatching {
        val f = file(rel)
        if (f.exists()) f.readBytes() else null
    }.getOrNull()

    actual fun readText(rel: String): String? = readBytes(rel)?.decodeToString()

    actual fun exists(rel: String): Boolean = file(rel).exists()

    actual fun size(rel: String): Long = file(rel).length()

    actual fun delete(rel: String) {
        file(rel).deleteRecursively()
    }

    actual fun list(rel: String): List<String> = file(rel).list()?.toList() ?: emptyList()
}
