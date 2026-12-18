package com.eva.lead.capture.ui.fragments.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BusinessCardParserTest {

    @Test
    fun parsesStandardBusinessCardWithAllFields() {
        val lines = listOf(
            OcrLine("Eva Tech Hub Solutions", top = 20, left = 20, height = 42),
            OcrLine("John Anderson", top = 80, left = 20, height = 38),
            OcrLine("Senior Product Manager", top = 125, left = 20, height = 24),
            OcrLine("+1 (555) 234-5678", top = 180, left = 20, height = 20),
            OcrLine("john.anderson@evatechhub.com", top = 210, left = 20, height = 20),
            OcrLine("www.evatechhub.com", top = 240, left = 20, height = 20),
            OcrLine("Sector 62, Noida 201301", top = 270, left = 20, height = 20),
        )

        val result = BusinessCardParser.parse(lines)

        assertEquals("John", result["first_name"])
        assertEquals("Anderson", result["last_name"])
        assertEquals("Senior Product Manager", result["job_title"])
        assertEquals("Senior Product Manager", result["designation"])
        assertEquals("Eva Tech Hub Solutions", result["company"])
        assertEquals("Eva Tech Hub Solutions", result["company_name"])
        assertEquals("john.anderson@evatechhub.com", result["email"])
        assertEquals("+1 (555) 234-5678", result["phone"])
        assertEquals("https://www.evatechhub.com", result["website"])
    }

    @Test
    fun parsesAllCapsNameCompanyAndDesignation() {
        val lines = listOf(
            OcrLine("ACME TECHNOLOGIES PVT LTD", top = 20, left = 20, height = 40),
            OcrLine("RAJESH KUMAR", top = 90, left = 20, height = 36),
            OcrLine("HEAD OF SALES", top = 135, left = 20, height = 24),
            OcrLine("M: +91 98111 22334", top = 190, left = 20, height = 20),
            OcrLine("rajesh@acmetech.in", top = 220, left = 20, height = 20),
        )

        val result = BusinessCardParser.parse(lines)

        assertEquals("Rajesh", result["first_name"])
        assertEquals("Kumar", result["last_name"])
        assertEquals("HEAD OF SALES", result["job_title"])
        assertEquals("ACME TECHNOLOGIES PVT LTD", result["company"])
        assertEquals("+91 98111 22334", result["phone"])
        assertEquals("rajesh@acmetech.in", result["email"])
        assertNull(result["website"])
    }

    @Test
    fun parsesCompanyWithoutSuffixUsingEmailDomainHint() {
        val lines = listOf(
            OcrLine("MapleLMS", top = 20, left = 20, height = 44),
            OcrLine("Sarah Jenkins", top = 90, left = 20, height = 36),
            OcrLine("Marketing Director", top = 135, left = 20, height = 24),
            OcrLine("sarah.jenkins@maplelms.com", top = 180, left = 20, height = 20),
            OcrLine("555-867-5309", top = 210, left = 20, height = 20),
        )

        val result = BusinessCardParser.parse(lines)

        assertEquals("Sarah", result["first_name"])
        assertEquals("Jenkins", result["last_name"])
        assertEquals("Marketing Director", result["job_title"])
        assertEquals("MapleLMS", result["company"])
        assertEquals("sarah.jenkins@maplelms.com", result["email"])
        assertEquals("555-867-5309", result["phone"])
    }

    @Test
    fun stripsHonorificsAndCredentialsAndPrefersMobileOverFax() {
        val lines = listOf(
            OcrLine("Apex Healthcare Group", top = 10, left = 20, height = 40),
            OcrLine("Dr. Priya Sharma, PhD", top = 70, left = 20, height = 34),
            OcrLine("Chief Medical Officer", top = 110, left = 20, height = 22),
            OcrLine("Fax: +1 415 555 0000", top = 150, left = 20, height = 18),
            OcrLine("Tel: +1 415 555 1234", top = 180, left = 20, height = 18),
        )

        val result = BusinessCardParser.parse(lines)

        assertEquals("Priya", result["first_name"])
        assertEquals("Sharma", result["last_name"])
        assertEquals("Chief Medical Officer", result["job_title"])
        assertEquals("Apex Healthcare Group", result["company"])
        assertEquals("+1 415 555 1234", result["phone"])
    }

    @Test
    fun parsesExplicitlyLabeledFields() {
        val lines = listOf(
            OcrLine("Name: Elena Rostova", top = 10, left = 20, height = 30),
            OcrLine("Designation: Principal Architect", top = 50, left = 20, height = 24),
            OcrLine("Company: CloudScale Systems", top = 90, left = 20, height = 28),
            OcrLine("Email: elena@cloudscale.io", top = 130, left = 20, height = 20),
            OcrLine("Mobile: +44 7700 900077", top = 170, left = 20, height = 20),
        )

        val result = BusinessCardParser.parse(lines)

        assertEquals("Elena", result["first_name"])
        assertEquals("Rostova", result["last_name"])
        assertEquals("Principal Architect", result["job_title"])
        assertEquals("CloudScale Systems", result["company"])
        assertEquals("elena@cloudscale.io", result["email"])
        assertEquals("+44 7700 900077", result["phone"])
    }
}
