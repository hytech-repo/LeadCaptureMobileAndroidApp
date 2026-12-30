package com.eva.lead.capture.utils

import com.eva.lead.capture.constants.AppConstants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidationAndSummaryTest {

    @Test
    fun barcodeRegex_matchesStandardBadgeAndLicenseCodes() {
        val regex = Regex(AppConstants.BARCODE_REGEX)
        assertTrue(regex.matches("A-0003"))
        assertTrue(regex.matches("EVA1024"))
        assertTrue(regex.matches("97QMSB"))
        assertTrue(regex.matches("GGE87Z"))
        assertFalse(regex.matches("{\"first_name\":\"John\"}"))
        assertFalse(regex.matches(""))
        assertFalse(regex.matches("-ABC"))
        assertFalse(regex.matches("ABC-"))
        assertFalse(regex.matches("A--1"))
    }

    @Test
    fun emailRegex_validatesEmailsCorrectly() {
        val regex = Regex(AppConstants.EMAIL_REGEX)
        assertTrue(regex.matches("anderson@uog.com"))
        assertTrue(regex.matches("first.last+tag@sub.domain.co"))
        assertFalse(regex.matches("invalid-email"))
        assertFalse(regex.matches("user@"))
    }

    @Test
    fun buildLocalSummary_truncatesLongTranscriptAt35Words() {
        val shortText = "Met with lead at booth 102"
        assertEquals(shortText, LocalAudioTranscriber.buildLocalSummary(shortText))

        val longWords = (1..45).joinToString(" ") { "word$it" }
        val summary = LocalAudioTranscriber.buildLocalSummary(longWords)
        assertTrue(summary.endsWith("..."))
        assertEquals(35, summary.removeSuffix("...").split(" ").size)
    }
}
