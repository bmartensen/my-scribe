package com.martensening.my_scribe.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class EngineHelpersTest {
    @Test
    fun segmentsAreJoinedWithSingleSpaces() {
        assertEquals("Hallo Welt. Wie geht's?", TranscriptText.join(listOf(" Hallo Welt.", "  ", "\nWie  geht's?")))
    }

    @Test
    fun performanceCoresAreCountedBetweenTwoAndFour() {
        val oneFourThree = listOf(2_000_000L, 2_000_000, 2_000_000, 2_000_000, 2_800_000, 2_800_000, 2_800_000, 3_200_000)
        assertEquals(4, CpuThreads.choose(oneFourThree, 8))
        val twoSix = List(6) { 1_800_000L } + listOf(2_400_000L, 2_400_000)
        assertEquals(2, CpuThreads.choose(twoSix, 8))
        val onePrime = List(7) { 1_800_000L } + 3_000_000L
        assertEquals(2, CpuThreads.choose(onePrime, 8))
    }

    @Test
    fun uniformOrUnknownCoresFallBackToTheCoreCount() {
        assertEquals(4, CpuThreads.choose(List(8) { 2_000_000L }, 8))
        assertEquals(4, CpuThreads.choose(emptyList(), 8))
        assertEquals(2, CpuThreads.choose(emptyList(), 2))
        assertEquals(1, CpuThreads.choose(emptyList(), 1))
    }

    @Test
    fun languageCodesMapBackToLanguages() {
        assertEquals(Language.DE, Language.fromCode("de"))
        assertEquals(Language.AUTO, Language.fromCode("fr"))
        assertEquals(Language.AUTO, Language.fromCode(null))
    }
}
