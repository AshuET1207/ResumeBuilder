package com.parichaya.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HtmlEscaperTest {

    @Test
    void escapesSpecialCharacters() {
        assertEquals("&lt;b&gt; &amp; &quot;x&quot; &#39;y&#39;", HtmlEscaper.escape("<b> & \"x\" 'y'"));
    }

    @Test
    void nullAndEmptyGiveEmpty() {
        assertEquals("", HtmlEscaper.escape(null));
        assertEquals("", HtmlEscaper.escape(""));
    }

    @Test
    void keepsUnicode() {
        assertEquals("अनिल 😀", HtmlEscaper.escape("अनिल 😀"));
    }

    @Test
    void dropsCharactersXmlCannotHold() {
        assertEquals("AB", HtmlEscaper.escape("A\u0000B"));
        assertEquals("AB", HtmlEscaper.escape("A\u000BB"));
        assertEquals("AB", HtmlEscaper.escape("A\uD800B")); // lone surrogate
    }

    @Test
    void multilineTurnsBreaksIntoBr() {
        assertEquals("a<br/>b<br/>c", HtmlEscaper.multiline("a\r\nb\nc"));
        assertEquals("&lt;i&gt;<br/>x", HtmlEscaper.multiline("<i>\nx"));
    }
}