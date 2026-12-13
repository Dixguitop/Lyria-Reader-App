package com.lyria.reader.ui.intro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class IntroPickerTest {
    @Test fun emptySetReturnsNull() = assertNull(IntroPicker.pickIndex(0, null, Random(1)))

    @Test fun singleImageIsUsedEvenIfItWasTheLast() = assertEquals(0, IntroPicker.pickIndex(1, 0, Random(1)))

    @Test fun neverRepeatsLastWhenSeveralImages() {
        val random = Random(42)
        repeat(500) { assertNotEquals(7, IntroPicker.pickIndex(15, 7, random)) }
    }

    @Test fun staysInRangeAndCoversTheSet() {
        val random = Random(3)
        val seen = (1..2000).mapNotNull { IntroPicker.pickIndex(15, null, random) }.toSet()
        assertTrue(seen.all { it in 0 until 15 })
        assertEquals(15, seen.size)
    }

    @Test fun outOfRangeLastIsIgnored() {
        assertTrue(IntroPicker.pickIndex(3, 99, Random(5)) in 0 until 3)
    }

    @Test fun firstValidSkipsBrokenImagesCircularly() {
        assertEquals(0, IntroPicker.firstValid(4, 2) { it == 0 })
        assertEquals(2, IntroPicker.firstValid(4, 2) { true })
    }

    @Test fun firstValidReturnsNullWhenNoneIsValid() = assertNull(IntroPicker.firstValid(4, 1) { false })
}
