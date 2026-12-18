package com.eva.lead.capture.utils

import com.eva.lead.capture.domain.model.LeadQuickNote
import com.eva.lead.capture.domain.model.SavedQuestionAnswer
import com.eva.lead.capture.domain.model.entity.EvaLeadData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FileUtilsCsvTest {

    @Test
    fun escapeCsv_quotesFieldsWithCommasQuotesOrNewlines() {
        assertEquals("plain", FileUtils.escapeCsv("plain"))
        assertEquals("\"hello, world\"", FileUtils.escapeCsv("hello, world"))
        assertEquals("\"say \"\"hi\"\"\"", FileUtils.escapeCsv("say \"hi\""))
        assertEquals("\"line1\nline2\"", FileUtils.escapeCsv("line1\nline2"))
    }

    @Test
    fun buildLeadsCsvContent_includesAllLeadFieldsAndEscapedJson() {
        val lead = EvaLeadData(
            id = 1,
            leadId = 101,
            leadLocalId = "local-101",
            leadUniqueId = "L-101",
            tag = "hot",
            firstName = "Alice",
            lastName = "Smith",
            email = "alice@acme.com",
            phone = "+15551234567",
            designation = "VP Sales",
            companyName = "Acme, Inc.",
            leadSource = "qr",
            notes = "Met at booth\nFollow up",
            captureAt = "2026-12-18T10:00:00Z",
            capturedBy = "Laxmi",
            timestamp = 1797588000000L,
            audioFilePath = "note.m4a",
            imageFileNames = "card1.jpg,card2.jpg",
            createdAt = "2026-12-18T10:00:00Z",
            updatedAt = "2026-12-18T10:05:00Z",
            isSync = 1,
            fieldDetail = mapOf("website" to "https://acme.com"),
            quickNoteJson = listOf(LeadQuickNote(id = "qn_1", label = "Schedule Demo")),
            answerJson = listOf(SavedQuestionAnswer(questionId = "q1", question = "Plan", answer = listOf("Pro"))),
        )

        val csv = FileUtils.buildLeadsCsvContent(listOf(lead))
        val lines = csv.lines()

        assertTrue(lines[0].startsWith("id,lead_id,lead_local_id,lead_unique_id,tag,first_name,last_name"))
        assertTrue(csv.contains("local-101"))
        assertTrue(csv.contains("L-101"))
        assertTrue(csv.contains("\"Acme, Inc.\""))
        assertTrue(csv.contains("\"Met at booth\nFollow up\""))
        assertTrue(csv.contains("note.m4a"))
        assertTrue(csv.contains("\"card1.jpg,card2.jpg\""))
        assertTrue(csv.contains("https://acme.com"))
        assertTrue(csv.contains("Schedule Demo"))
        assertTrue(csv.contains("Pro"))
    }
}
