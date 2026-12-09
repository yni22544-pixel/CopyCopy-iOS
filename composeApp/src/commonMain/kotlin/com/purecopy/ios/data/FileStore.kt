package com.purecopy.ios.data

/** 极简本地文件存储，路径都相对应用文档目录（iOS）或 filesDir（Android）。 */
expect object FileStore {
    fun ensureDir(rel: String): Boolean
    fun write(rel: String, bytes: ByteArray): Boolean
    fun readBytes(rel: String): ByteArray?
    fun readText(rel: String): String?
    fun exists(rel: String): Boolean
    fun size(rel: String): Long
    fun delete(rel: String)
    fun list(rel: String): List<String>
}
