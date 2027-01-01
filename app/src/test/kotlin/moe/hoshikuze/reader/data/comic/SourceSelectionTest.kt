package moe.hoshikuze.reader.data.comic

import org.junit.Assert.assertEquals
import org.junit.Test

class SourceSelectionTest {
    @Test fun oldPreferenceKeepsBothTabsAndFocus() {
        val old = SourceSelection.restore(null, "jm")
        assertEquals(ComicSource.entries, old.enabled)
        assertEquals(ComicSource.JM, old.active)
    }

    @Test fun removingActiveSourceFallsBackAndLastSourceStaysEnabled() {
        val only = SourceSelection.restore(null, "copy").toggle(ComicSource.COPY)
        assertEquals(listOf(ComicSource.JM), only.enabled)
        assertEquals(ComicSource.JM, only.active)
        assertEquals(only, only.toggle(ComicSource.JM))
        assertEquals(only, SourceSelection.restore(setOf("jm"), "copy"))
        val both = only.toggle(ComicSource.COPY)
        assertEquals(ComicSource.entries, both.enabled)
        assertEquals(ComicSource.JM, both.active)
    }

    @Test fun invalidIdsNeverLeaveAnEmptyTabBar() {
        assertEquals(listOf(ComicSource.COPY), SourceSelection.restore(setOf("unknown"), "unknown").enabled)
    }
}
