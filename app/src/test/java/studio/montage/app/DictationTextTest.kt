package studio.montage.app

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.montage.app.ui.DictationText

/**
 * How dictated text joins what is already written.
 *
 * The bug this prevents: every sentence after the first ending up glued to the previous word, or a
 * newline being swallowed when the writer already broke the line.
 */
class DictationTextTest {

    @Test fun firstSentenceGoesInAsIs() {
        assertEquals("النهارده نتكلم عن الذهب", DictationText.append("", "  النهارده نتكلم عن الذهب  "))
    }

    @Test fun nextSentenceGetsOneSpace() {
        assertEquals("النهارده نتكلم عن الذهب. وسعره زاد", DictationText.append("النهارده نتكلم عن الذهب.", "وسعره زاد"))
    }

    @Test fun existingTrailingSpaceIsNotDoubled() {
        assertEquals("كلمة تانية", DictationText.append("كلمة ", "تانية"))
    }

    @Test fun newlineIsKeptAndNoSpaceAdded() {
        assertEquals("مشهد أول\nمشهد تانى", DictationText.append("مشهد أول\n", "مشهد تانى"))
    }

    @Test fun nothingHeardChangesNothing() {
        assertEquals("نص مكتوب", DictationText.append("نص مكتوب", ""))
        assertEquals("نص مكتوب", DictationText.append("نص مكتوب", "   "))
    }

    @Test fun emptyAndNothingHeardStaysEmpty() {
        assertEquals("", DictationText.append("", "   "))
    }

    @Test fun repeatedDictationBuildsALine() {
        var s = ""
        for (part in listOf("واحد", "اتنين", "تلاتة")) s = DictationText.append(s, part)
        assertEquals("واحد اتنين تلاتة", s)
    }
}
