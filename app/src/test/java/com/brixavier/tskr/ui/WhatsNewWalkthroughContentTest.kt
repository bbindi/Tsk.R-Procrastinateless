package com.brixavier.tskr.ui

import com.brixavier.tskr.R
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class WhatsNewWalkthroughContentTest {
    @Test
    fun v3SlidesUseTheSixApprovedTitlesInOrder() {
        val resources = sequenceOf(
            File("src/main/res/values/strings.xml"),
            File("app/src/main/res/values/strings.xml")
        ).first { it.isFile }
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(resources).getElementsByTagName("string")
        val values = (0 until nodes.length).associate {
            val node = nodes.item(it) as Element
            node.getAttribute("name") to node.textContent.replace("\\'", "'")
        }
        val resourceNames = R.string::class.java.fields.associate { it.getInt(null) to it.name }
        fun text(id: Int) = values.getValue(resourceNames.getValue(id))

        assertEquals(
            listOf(
                "I'm Back. Again.",
                "Before You Forget…",
                "Not Everything Takes Five Minutes",
                "Activity Mode",
                "Plans With Actual Progress",
                "Look at You Making Progress"
            ),
            v3WalkthroughSlides.map { text(it.title) }
        )
        assertTrue(v3WalkthroughSlides.all { text(it.subtitle).isNotBlank() && text(it.body).isNotBlank() })
    }
}
