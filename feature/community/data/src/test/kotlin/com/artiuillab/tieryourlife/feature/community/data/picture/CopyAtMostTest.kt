package com.artiuillab.tieryourlife.feature.community.data.picture

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class CopyAtMostTest {

    @Test
    fun aPictureWithinTheLimit_isCopiedWhole() {
        val bytes = ByteArray(10_000) { it.toByte() }
        val out = ByteArrayOutputStream()

        assertTrue(copyAtMost(ByteArrayInputStream(bytes), out, most = 10_000))
        assertArrayEquals(bytes, out.toByteArray())
    }

    @Test
    fun aPictureOverTheLimit_isRefused() {
        assertFalse(copyAtMost(ByteArrayInputStream(ByteArray(10_001)), ByteArrayOutputStream(), most = 10_000))
    }
}
