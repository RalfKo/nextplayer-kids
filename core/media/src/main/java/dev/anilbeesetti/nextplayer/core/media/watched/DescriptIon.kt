package dev.anilbeesetti.nextplayer.core.media.watched

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset

/**
 * Editing of `descript.ion` files (file comments as used by 4DOS, Total Commander and Double
 * Commander): one line per file, `name comment`, with the name in quotes if it contains spaces.
 */
internal object DescriptIon {

    /** Separates a comment from the program specific data Total Commander appends to it. */
    private const val EXTRA_DATA_SEPARATOR = '\u0004'

    private val UTF8_BOM = byteArrayOf(
        0xEF.toByte(),
        0xBB.toByte(),
        0xBF.toByte(),
    )
    private val UTF16_LE_BOM = byteArrayOf(
        0xFF.toByte(),
        0xFE.toByte(),
    )
    private val UTF16_BE_BOM = byteArrayOf(
        0xFE.toByte(),
        0xFF.toByte(),
    )

    /**
     * Returns [content] with [mark] added to the comment of [fileName], or null if nothing has to
     * be written (the mark is already there, or the file cannot be decoded without losing data).
     * A null [content] stands for a file that doesn't exist yet.
     */
    fun addMark(content: ByteArray?, fileName: String, mark: String): ByteArray? {
        val bytes = content ?: ByteArray(0)
        val (charset, bom) = when {
            bytes.startsWith(UTF16_LE_BOM) -> Charsets.UTF_16LE to UTF16_LE_BOM

            bytes.startsWith(UTF16_BE_BOM) -> Charsets.UTF_16BE to UTF16_BE_BOM

            // Also the target for ANSI files: the check mark has no ANSI representation.
            else -> Charsets.UTF_8 to UTF8_BOM
        }
        val hasBom = bytes.startsWith(bom)
        val body = if (hasBom) {
            bytes.copyOfRange(
                bom.size,
                bytes.size,
            )
        } else {
            bytes
        }
        val text = if (charset == Charsets.UTF_8) {
            decodeStrict(
                normalizeSeparator(body),
                charset,
            )
                ?: if (hasBom) {
                    null
                } else {
                    String(
                        body,
                        Charset.forName("windows-1252"),
                    )
                }
        } else {
            decodeStrict(
                body,
                charset,
            )
        } ?: return null

        val updated = addMarkToText(
            text,
            fileName,
            mark,
        ) ?: return null
        return bom + updated.toByteArray(charset)
    }

    private fun addMarkToText(text: String, fileName: String, mark: String): String? {
        val newline = if ('\n' in text && "\r\n" !in text) "\n" else "\r\n"
        val lines = text.split("\n").toMutableList()
        for (index in lines.indices) {
            val line = lines[index].removeSuffix("\r")
            val (name, nameEnd) = parseName(line) ?: continue
            if (!name.equals(
                    fileName,
                    ignoreCase = true,
                )
            ) {
                continue
            }

            val rest = line.substring(nameEnd)
            val commentEnd = rest.indexOf(EXTRA_DATA_SEPARATOR).takeIf { it >= 0 } ?: rest.length
            val comment = rest.substring(
                0,
                commentEnd,
            ).trim()
            if (mark in comment.replace(
                    "\\n",
                    " ",
                ).split(Regex("\\s+"))
            ) {
                return null
            }

            val newComment = if (comment.isEmpty()) mark else "$comment $mark"
            val lineEnd = if (lines[index].endsWith("\r")) "\r" else ""
            lines[index] = line.substring(
                0,
                nameEnd,
            ) + " " + newComment +
                rest.substring(commentEnd) + lineEnd
            return lines.joinToString("\n")
        }

        val quotedName = if (' ' in fileName) "\"$fileName\"" else fileName
        val separator = if (text.isEmpty() || text.endsWith("\n")) "" else newline
        return "$text$separator$quotedName $mark$newline"
    }

    /** The file name of [line] and the index right behind it. */
    private fun parseName(line: String): Pair<String, Int>? {
        if (line.startsWith('"')) {
            val closing = line.indexOf(
                '"',
                startIndex = 1,
            )
            return if (closing > 1) {
                line.substring(
                    1,
                    closing,
                ) to closing + 1
            } else {
                null
            }
        }
        val end = line.indexOfFirst { it == ' ' || it == '\t' }.takeIf { it >= 0 } ?: line.length
        return if (end > 0) {
            line.substring(
                0,
                end,
            ) to end
        } else {
            null
        }
    }

    /** Total Commander writes the byte pair 04 C2, which on its own is not valid UTF-8. */
    private fun normalizeSeparator(bytes: ByteArray): ByteArray {
        val result = ArrayList<Byte>(bytes.size)
        for (index in bytes.indices) {
            val byte = bytes[index]
            val next = bytes.getOrNull(index + 1)
            val isLoneC2 = byte == 0xC2.toByte() &&
                bytes.getOrNull(index - 1) == 0x04.toByte() &&
                (next == null || next.toInt() and 0xC0 != 0x80)
            if (isLoneC2) {
                result += 0xC3.toByte()
                result += 0x82.toByte()
            } else {
                result += byte
            }
        }
        return result.toByteArray()
    }

    private fun decodeStrict(bytes: ByteArray, charset: Charset): String? = try {
        charset.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        null
    }

    private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
        size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }
}
