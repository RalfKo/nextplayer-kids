package dev.anilbeesetti.nextplayer.core.media.watched

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DescriptIonTest {

    private val bom = "\uFEFF"

    @Test
    fun createsNewFileAsUtf8WithBom() {
        assertEquals(
            "$bom\"Paw Patrol.mp4\" A✓\r\n",
            add(
                null,
                "Paw Patrol.mp4",
            ),
        )
    }

    @Test
    fun nameWithoutSpacesIsNotQuoted() {
        assertEquals(
            "${bom}Film.mp4 A✓\r\n",
            add(
                null,
                "Film.mp4",
            ),
        )
    }

    @Test
    fun appendsLineForNewFileName() {
        assertEquals(
            "${bom}a.mp4 toll\r\nb.mp4 A✓\r\n",
            add(
                "${bom}a.mp4 toll",
                "b.mp4",
            ),
        )
    }

    @Test
    fun keepsExistingComment() {
        assertEquals(
            "${bom}\"Ein Film.mp4\" von Oma A✓\r\nb.mp4 x\r\n",
            add(
                "${bom}\"Ein Film.mp4\" von Oma\r\nb.mp4 x\r\n",
                "Ein Film.mp4",
            ),
        )
    }

    @Test
    fun secondChildIsAppended() {
        assertEquals(
            "${bom}a.mp4 V✓ A✓\n",
            add(
                "${bom}a.mp4 V✓\n",
                "a.mp4",
            ),
        )
    }

    @Test
    fun existingMarkChangesNothing() {
        assertNull(
            add(
                "${bom}a.mp4 toll A✓\r\n",
                "a.mp4",
            ),
        )
    }

    @Test
    fun fileNamesMatchIgnoringCase() {
        assertNull(
            add(
                "${bom}FILM.MP4 A✓\r\n",
                "Film.mp4",
            ),
        )
    }

    @Test
    fun convertsAnsiToUtf8WithBom() {
        val ansi = "a.mp4 schön\r\n".toByteArray(charset("windows-1252"))

        assertArrayEquals(
            "${bom}a.mp4 schön A✓\r\n".toByteArray(),
            DescriptIon.addMark(
                ansi,
                "a.mp4",
                "A✓",
            ),
        )
    }

    @Test
    fun keepsUtf16() {
        val input = "${bom}a.mp4 x\r\n".toByteArray(Charsets.UTF_16LE)

        assertArrayEquals(
            "${bom}a.mp4 x A✓\r\n".toByteArray(Charsets.UTF_16LE),
            DescriptIon.addMark(
                input,
                "a.mp4",
                "A✓",
            ),
        )
    }

    @Test
    fun markGoesBeforeTotalCommanderExtraData() {
        val input = bom.toByteArray() + "a.mp4 eins\\nzwei".toByteArray() +
            byteArrayOf(
                0x04,
                0xC2.toByte(),
            ) + "\r\n".toByteArray()

        assertArrayEquals(
            "${bom}a.mp4 eins\\nzwei A✓\u0004Â\r\n".toByteArray(),
            DescriptIon.addMark(
                input,
                "a.mp4",
                "A✓",
            ),
        )
    }

    @Test
    fun undecodableUtf8FileIsLeftAlone() {
        val input = bom.toByteArray() + byteArrayOf(
            0x61,
            0xFF.toByte(),
            0x20,
        )

        assertNull(
            DescriptIon.addMark(
                input,
                "a.mp4",
                "A✓",
            ),
        )
    }

    private fun add(content: String?, fileName: String): String? = DescriptIon.addMark(
        content?.toByteArray(),
        fileName,
        "A✓",
    )?.toString(Charsets.UTF_8)
}
