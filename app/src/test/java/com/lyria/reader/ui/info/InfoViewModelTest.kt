package com.lyria.reader.ui.info

import com.lyria.reader.R
import com.lyria.reader.testutil.noApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Solo valida las reglas locales (mismos mínimos que el servidor); no toca la red ni el dispatcher principal. */
class InfoViewModelTest {
    private val vm = InfoViewModel(noApi())

    @Test fun shortReportIsRejectedBeforeSending() {
        vm.sendReport("  hi ")
        assertEquals(R.string.info_report_short, vm.report.value.message)
        assertFalse(vm.report.value.sending)
    }

    @Test fun suggestionNeedsTitleAndDescription() {
        vm.sendSuggestion("ab", "descripción larga", "")
        assertEquals(R.string.info_sug_missing, vm.suggestion.value.message)
        vm.sendSuggestion("Título", "x", "")
        assertEquals(R.string.info_sug_missing, vm.suggestion.value.message)
        assertFalse(vm.suggestion.value.sending)
    }
}
