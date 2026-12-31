package com.mioo.dao.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class ViewerSnippetTest {
    @Test fun keepsFloorChipContentAndLength() {
        assertEquals("甲 乙 & <x> \"' &gt;", plainTextSnippet(
            "<b>甲</b>\n&nbsp; 乙 &amp; &lt;x&gt; &quot;&#39; &amp;gt;"
        ))
        assertEquals("", plainTextSnippet("<br> \t"))
        assertEquals("字".repeat(48), plainTextSnippet("<p>" + "字".repeat(50) + "</p>"))
    }
}
