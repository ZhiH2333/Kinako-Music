package com.example.music.library

import java.io.File

data class BackupCheck(
    val ok: Boolean,
    val reason: String,
    val userVersion: Int = 0,
    val pageSize: Int = 0,
)

object BackupIntegrity {
    private val header = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    fun inspect(bytes: ByteArray, minVersion: Int = 1, maxVersion: Int = 4): BackupCheck {
        if (bytes.size < 100) return BackupCheck(false, "备份过短或已截断")
        if (!bytes.copyOfRange(0, header.size).contentEquals(header)) {
            return BackupCheck(false, "不是 SQLite 数据库")
        }
        val pageSize = readPageSize(bytes)
        if (pageSize < 512 || pageSize > 65536 || pageSize and (pageSize - 1) != 0) {
            return BackupCheck(false, "页大小无效")
        }
        if (bytes.size % pageSize != 0) return BackupCheck(false, "文件长度与页大小不一致，可能被截断")
        val version = readInt(bytes, 60)
        if (version < minVersion || version > maxVersion) {
            return BackupCheck(false, "数据库版本 $version 不受支持", version, pageSize)
        }
        return BackupCheck(true, "ok", version, pageSize)
    }

    fun inspect(file: File, minVersion: Int = 1, maxVersion: Int = 4): BackupCheck {
        if (!file.isFile) return BackupCheck(false, "备份文件不存在")
        return inspect(file.readBytes(), minVersion, maxVersion)
    }

    fun checkpointOk(busy: Int, logPages: Int, checkpointed: Int): Boolean =
        busy == 0 && (logPages < 0 || checkpointed >= 0)

    private fun readPageSize(bytes: ByteArray): Int {
        val raw = ((bytes[16].toInt() and 0xff) shl 8) or (bytes[17].toInt() and 0xff)
        return if (raw == 1) 65536 else raw
    }

    private fun readInt(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xff) shl 24) or
            ((bytes[offset + 1].toInt() and 0xff) shl 16) or
            ((bytes[offset + 2].toInt() and 0xff) shl 8) or
            (bytes[offset + 3].toInt() and 0xff)
}
