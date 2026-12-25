package com.mibotiquin

import com.mibotiquin.presentation.ui.components.releaseNotes
import org.junit.Assert.assertEquals
import org.junit.Test

class ReleaseNotesTest {

    @Test
    fun `solo quedan las novedades, sin titulo ni firma del commit`() {
        val body = "feat: versión 9.9.9\n\n- Primera\n- Segunda, con - guion\n\nCo-Authored-By: Alguien <a@b.c>\n"
        assertEquals("• Primera\n• Segunda, con - guion", releaseNotes(body))
    }

    @Test
    fun `sin cuerpo o sin lista no hay notas`() {
        assertEquals("", releaseNotes(null))
        assertEquals("", releaseNotes("fix: algo"))
    }
}
