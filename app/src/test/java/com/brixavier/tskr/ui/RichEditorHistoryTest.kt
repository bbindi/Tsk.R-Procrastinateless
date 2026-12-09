package com.brixavier.tskr.ui

import com.brixavier.tskr.ui.richeditor.RichEditorHistoryManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RichEditorHistoryTest {

    @Test
    fun r02_ac01_ac02_immediateUndoRevertsLatestEditWithoutWaitingForDebounce() {
        val history = RichEditorHistoryManager(maxHistorySize = 50)
        history.reset("<p></p>")
        assertFalse(history.canUndo)
        assertFalse(history.canRedo)

        // First edit recorded immediately
        assertTrue(history.record("<p>Hello</p>"))
        assertTrue(history.canUndo)

        // Second edit happens and Undo is invoked immediately even before second edit was separately recorded
        val undoneFromLive = history.undo(liveSnapshot = "<p>Hello World</p>")
        assertEquals("<p>Hello</p>", undoneFromLive)
        assertTrue(history.canRedo)
        assertTrue(history.canUndo)

        // Replay observation clears replay flag without adding duplicate entry
        assertFalse(history.record("<p>Hello</p>"))
        assertEquals("<p>Hello</p>", history.currentSnapshot)

        // Next undo reverts back to initial empty state
        assertEquals("<p></p>", history.undo())
        assertFalse(history.canUndo)
    }

    @Test
    fun r02_ac03_ac04_ac05_redoRestoresExactStateAndNewEditInvalidatesRedoTail() {
        val history = RichEditorHistoryManager(maxHistorySize = 50)
        history.reset("<p>Initial</p>")
        history.record("<p>Edit 1</p>")
        history.record("<p>Edit 2</p>")

        assertEquals("<p>Edit 1</p>", history.undo())
        history.record("<p>Edit 1</p>") // replay callback
        assertTrue(history.canRedo)

        assertEquals("<p>Edit 2</p>", history.redo())
        history.record("<p>Edit 2</p>") // replay callback
        assertFalse(history.canRedo)

        // Undo again, then make a new edit -> obsolete Redo history invalidated
        assertEquals("<p>Edit 1</p>", history.undo())
        history.record("<p>Edit 1</p>")
        assertTrue(history.record("<p>Branch Edit</p>"))
        assertFalse(history.canRedo)
        assertNull(history.redo())
        assertEquals("<p>Branch Edit</p>", history.currentSnapshot)
    }

    @Test
    fun r02_ac06_ac07_ac08_formattingListsAndLinksParticipateInHistory() {
        val history = RichEditorHistoryManager(maxHistorySize = 50)
        history.reset("<p>Text</p>")
        history.record("<p><b>Text</b></p>")
        history.record("<p><b><i>Text</i></b></p>")
        history.record("<ul><li><b><i>Text</i></b></li></ul>")
        history.record("<ul><li><a href=\"https://tskr.app\"><b><i>Text</i></b></a></li></ul>")

        assertEquals("<ul><li><b><i>Text</i></b></li></ul>", history.undo())
        history.record("<ul><li><b><i>Text</i></b></li></ul>")
        assertEquals("<p><b><i>Text</i></b></p>", history.undo())
        history.record("<p><b><i>Text</i></b></p>")
        assertEquals("<p><b>Text</b></p>", history.undo())
        history.record("<p><b>Text</b></p>")
        assertEquals("<p>Text</p>", history.undo())
        history.record("<p>Text</p>")

        assertEquals("<p><b>Text</b></p>", history.redo())
    }

    @Test
    fun r02_ac09_ac10_sectionIsolationAndBounded50EntryCap() {
        val sectionA = RichEditorHistoryManager(maxHistorySize = 50)
        val sectionB = RichEditorHistoryManager(maxHistorySize = 50)

        sectionA.reset("<p>A0</p>")
        sectionB.reset("<p>B0</p>")

        for (i in 1..65) {
            sectionA.record("<p>A$i</p>")
        }
        assertEquals(50, sectionA.size)
        assertEquals("<p>A65</p>", sectionA.currentSnapshot)
        assertEquals("<p>A64</p>", sectionA.undo())

        // Section B history remains completely isolated
        assertFalse(sectionB.canUndo)
        assertEquals("<p>B0</p>", sectionB.currentSnapshot)
    }
}
