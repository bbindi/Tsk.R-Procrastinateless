package com.brixavier.tskr.ui

import com.brixavier.tskr.model.document.DocumentBlock
import com.brixavier.tskr.model.document.PlanDocument
import com.brixavier.tskr.model.document.PlanDocumentSerializer
import com.brixavier.tskr.model.document.TextRun
import com.brixavier.tskr.ui.richeditor.RichEditorAdapter
import com.brixavier.tskr.ui.richeditor.calculatePinnedToolbarOffsetPx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RichEditorPersistenceAndPinningTest {

    @Test
    fun pinnedToolbarOffset_tracksSlotWhenAboveFoldAndPinsAtZeroWhenScrolledPast() {
        val slotY = 600

        // Not scrolled yet -> sits at exact slot position
        assertEquals(600, calculatePinnedToolbarOffsetPx(slotYInContentPx = slotY, scrollOffsetPx = 0))

        // Partially scrolled -> moves smoothly upward with content
        assertEquals(250, calculatePinnedToolbarOffsetPx(slotYInContentPx = slotY, scrollOffsetPx = 350))

        // Exactly at top -> 0
        assertEquals(0, calculatePinnedToolbarOffsetPx(slotYInContentPx = slotY, scrollOffsetPx = 600))

        // Scrolled deep into a 100-paragraph document -> stays pinned at 0 (directly beneath TopAppBar)
        assertEquals(0, calculatePinnedToolbarOffsetPx(slotYInContentPx = slotY, scrollOffsetPx = 4500))
    }

    @Test
    fun htmlToDocument_preservesParagraphsBeforeAndAfterListsInExactOrder() {
        val html = "<p>Intro paragraph with <b>bold</b></p>" +
            "<ul><li>Bullet one</li><li><i>Bullet two</i></li></ul>" +
            "<p>Middle paragraph with <a href=\"https://example.com\">link</a></p>" +
            "<ol><li>First step</li><li>Second step</li></ol>" +
            "<p>Outro paragraph</p>"

        val doc = RichEditorAdapter.htmlToDocument(html)
        assertEquals(7, doc.blocks.size)
        assertTrue(doc.blocks[0] is DocumentBlock.Paragraph)
        assertEquals("Intro paragraph with bold", (doc.blocks[0] as DocumentBlock.Paragraph).text)
        assertTrue((doc.blocks[0] as DocumentBlock.Paragraph).runs.any { it.isBold && it.text == "bold" })

        assertTrue(doc.blocks[1] is DocumentBlock.BulletListItem)
        assertEquals("Bullet one", (doc.blocks[1] as DocumentBlock.BulletListItem).text)

        assertTrue(doc.blocks[2] is DocumentBlock.BulletListItem)
        assertTrue((doc.blocks[2] as DocumentBlock.BulletListItem).runs.any { it.isItalic && it.text == "Bullet two" })

        assertTrue(doc.blocks[3] is DocumentBlock.Paragraph)
        assertTrue((doc.blocks[3] as DocumentBlock.Paragraph).runs.any { it.linkUrl == "https://example.com" && it.text == "link" })

        assertTrue(doc.blocks[4] is DocumentBlock.NumberedListItem)
        assertEquals(1, (doc.blocks[4] as DocumentBlock.NumberedListItem).number)
        assertTrue(doc.blocks[5] is DocumentBlock.NumberedListItem)
        assertEquals(2, (doc.blocks[5] as DocumentBlock.NumberedListItem).number)

        assertTrue(doc.blocks[6] is DocumentBlock.Paragraph)
        assertEquals("Outro paragraph", (doc.blocks[6] as DocumentBlock.Paragraph).text)
    }

    @Test
    fun longDocument_100ParagraphsWithMixedFormatting_roundTripsHtmlAndJson() {
        val blocks = (1..105).map { idx ->
            when {
                idx == 50 -> DocumentBlock.Paragraph(
                    text = "Paragraph $idx bold highlight",
                    runs = listOf(
                        TextRun("Paragraph $idx "),
                        TextRun("bold highlight", isBold = true)
                    )
                )
                idx == 95 -> DocumentBlock.Paragraph(
                    text = "Paragraph $idx italic note",
                    runs = listOf(
                        TextRun("Paragraph $idx "),
                        TextRun("italic note", isItalic = true)
                    )
                )
                idx == 100 -> DocumentBlock.BulletListItem(
                    text = "Checklist bullet $idx",
                    runs = listOf(TextRun("Checklist bullet $idx"))
                )
                idx == 101 -> DocumentBlock.NumberedListItem(
                    number = 1,
                    text = "Numbered item $idx",
                    runs = listOf(TextRun("Numbered item $idx"))
                )
                idx == 102 -> DocumentBlock.Paragraph(
                    text = "Reference site",
                    runs = listOf(TextRun("Reference site", linkUrl = "https://tskr.app"))
                )
                else -> DocumentBlock.Paragraph(
                    text = "Long document paragraph number $idx with enough content to scroll.",
                    runs = listOf(TextRun("Long document paragraph number $idx with enough content to scroll."))
                )
            }
        }
        val original = PlanDocument(blocks)
        val html = RichEditorAdapter.documentToHtml(original)
        val parsed = RichEditorAdapter.htmlToDocument(html)
        val serialized = PlanDocumentSerializer.serialize(parsed)
        val restored = PlanDocumentSerializer.deserialize(serialized)

        assertEquals(105, restored.blocks.size)
        val p50 = restored.blocks[49] as DocumentBlock.Paragraph
        assertTrue(p50.runs.any { it.isBold && it.text == "bold highlight" })
        val p95 = restored.blocks[94] as DocumentBlock.Paragraph
        assertTrue(p95.runs.any { it.isItalic && it.text == "italic note" })
        assertTrue(restored.blocks[99] is DocumentBlock.BulletListItem)
        assertTrue(restored.blocks[100] is DocumentBlock.NumberedListItem)
        val p102 = restored.blocks[101] as DocumentBlock.Paragraph
        assertTrue(p102.runs.any { it.linkUrl == "https://tskr.app" })
    }
}
