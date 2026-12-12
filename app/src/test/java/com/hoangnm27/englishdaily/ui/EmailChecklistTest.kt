package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.ui.screens.emailChecklist
import org.junit.Assert.assertEquals
import org.junit.Test

class EmailChecklistTest {
    private fun passed(text: String) = emailChecklist(text).map { it.first }

    @Test fun oneLineDraftPassesEveryCheck() {
        assertEquals(List(5) { true }, passed("Dear David, I would like a quotation for 100 iPad Air units. Thanks, Linh"))
    }

    @Test fun multiLineTemplatePassesEveryCheck() {
        val t = "Dear David,\n\nI am writing to ask for a quotation for 100 units.\n\nThank you in advance.\n\nBest regards,\nLinh"
        assertEquals(List(5) { true }, passed(t))
    }

    @Test fun bareTextFailsGreetingPurposeNumberAndSignOff() {
        assertEquals(listOf(false, false, false, false, false), passed("the boxes came yesterday and some look bad"))
    }
}
