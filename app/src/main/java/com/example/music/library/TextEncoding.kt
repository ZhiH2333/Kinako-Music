package com.example.music.library

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

object TextEncoding {
    private val utf8 = Charset.forName("UTF-8")
    private val gbk = charsetOrNull("GBK")
    private val shiftJis = charsetOrNull("Shift_JIS")
    private val utf16le = Charset.forName("UTF-16LE")
    private val utf16be = Charset.forName("UTF-16BE")

    fun decode(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return bytes.copyOfRange(3, bytes.size).toString(utf8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return bytes.copyOfRange(2, bytes.size).toString(utf16le)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return bytes.copyOfRange(2, bytes.size).toString(utf16be)
        }
        decodeStrict(bytes, utf8)?.let { return it }
        gbk?.let { charset -> decodeStrict(bytes, charset)?.let { return it } }
        shiftJis?.let { charset -> decodeStrict(bytes, charset)?.let { return it } }
        return bytes.toString(utf8)
    }

    fun decodeId3Text(bytes: ByteArray, encoding: Int): String {
        val charset = when (encoding) {
            1 -> Charset.forName("UTF-16")
            2 -> utf16be
            3 -> utf8
            else -> Charset.forName("ISO-8859-1")
        }
        val raw = bytes.toString(charset).trim { it <= ' ' || it == '\u0000' }
        if (encoding != 0) return raw
        return repairLatin1(raw)
    }

    fun repairLatin1(raw: String): String {
        if (raw.isEmpty()) return raw
        val latin = raw.toByteArray(Charset.forName("ISO-8859-1"))
        if (latin.contentEquals(raw.toByteArray(utf8)) && raw.any { it.code > 0x7F }) {
            decodeStrict(latin, utf8)?.let { return it }
        }
        val looksMojibake = raw.any { it.code in 0x80..0xFF }
        if (!looksMojibake) return raw
        gbk?.let { charset ->
            decodeStrict(latin, charset)?.takeIf { it.any { ch -> ch.code > 0xFF } }?.let { return it }
        }
        shiftJis?.let { charset ->
            decodeStrict(latin, charset)?.takeIf { it.any { ch -> ch.code > 0xFF } }?.let { return it }
        }
        return raw
    }

    private fun decodeStrict(bytes: ByteArray, charset: Charset): String? = try {
        charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString()
    } catch (_: CharacterCodingException) {
        null
    }

    private fun charsetOrNull(name: String): Charset? = runCatching { Charset.forName(name) }.getOrNull()
}
