package com.yiqiu.shirohaquiz.importer.parser

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset

data class EncodingPreview(val label: String, val text: String)

internal object ImportEncoding {
    private val gb = Charset.forName("GB18030")
    private val latin = Charsets.ISO_8859_1
    private val windows = Charset.forName("windows-1252")

    private fun decode(bytes: ByteArray, charset: Charset): String? = try {
        charset.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        null
    }

    private fun encode(text: String, charset: Charset): ByteArray? = try {
        val buffer = charset.newEncoder().encode(CharBuffer.wrap(text))
        ByteArray(buffer.remaining()).also { buffer.get(it) }
    } catch (_: CharacterCodingException) {
        null
    }

    private fun readable(text: String) = text.none { it.code < 32 && it !in "\t\n\r" }

    fun plain(bytes: ByteArray): TextImportDecoder.DecodeResult {
        val utf8 = decode(bytes, Charsets.UTF_8)
        if (utf8 != null) {
            val text = utf8.removePrefix("\uFEFF")
            if (!readable(text)) return damaged()
            // U+FFFD already encoded in valid UTF-8 indicates the original bytes may be gone.
            if ('\uFFFD' in text) return damaged()
            val choices = mutableListOf(EncodingPreview("保留 UTF-8 原文", text))
            if (!utf8.startsWith("\uFEFF") && text.any { it.code > 127 } && text.none { it in '㐀'..'鿿' }) {
                val gbText = decode(bytes, gb)
                if (gbText != null && gbText.any { it in '㐀'..'鿿' } && readable(gbText) &&
                    encode(gbText, gb)?.contentEquals(bytes) == true) {
                    choices += EncodingPreview("按 GB18030 / GBK 读取", gbText)
                }
            }
            for (charset in listOf(gb, latin, windows)) {
                val originalBytes = encode(text, charset) ?: continue
                if (decode(originalBytes, charset) != text) continue
                val restored = decode(originalBytes, Charsets.UTF_8) ?: continue
                if (restored != text && readable(restored) && restored.any { it in '㐀'..'鿿' } &&
                    choices.none { it.text == restored }) {
                    choices += EncodingPreview("逆转 ${charset.name()} 错解码", restored)
                }
            }
            return TextImportDecoder.DecodeResult.Success(text, choices.takeIf { it.size > 1 }.orEmpty())
        }
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) return damaged()
        val decoded = decode(bytes, gb)
        if (decoded == null || !readable(decoded) || encode(decoded, gb)?.contentEquals(bytes) != true) return damaged()
        val choices = mutableListOf(EncodingPreview("GB18030 / GBK", decoded))
        val alternative = decode(bytes, windows)
        if (alternative != null && alternative != decoded && readable(alternative) &&
            encode(alternative, windows)?.contentEquals(bytes) == true) {
            choices += EncodingPreview("Windows-1252", alternative)
        }
        return TextImportDecoder.DecodeResult.Success(decoded, choices)
    }

    private fun damaged() = TextImportDecoder.DecodeResult.Failure("无法无损解码，或原文已含替换字符。请从原始题库重新导出 UTF-8 文件。")
}
