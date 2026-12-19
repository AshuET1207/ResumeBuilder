package com.parichaya.render;

/** Escapes user text for HTML/XHTML and removes characters that XML cannot hold. */
public final class HtmlEscaper {

    private HtmlEscaper() {}

    public static String escape(String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            switch (cp) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&#39;");
                default -> {
                    if (isXmlChar(cp)) sb.appendCodePoint(cp);
                }
            }
        }
        return sb.toString();
    }

    /** Escapes and turns line breaks into &lt;br/&gt;. */
    public static String multiline(String s) {
        if (s == null || s.isEmpty()) return "";
        String[] lines = s.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) sb.append("<br/>");
            sb.append(escape(lines[i]));
        }
        return sb.toString();
    }

    /** The characters XML 1.0 allows. Lone surrogates and most control characters are not among them. */
    private static boolean isXmlChar(int cp) {
        return cp == 0x9 || cp == 0xA || cp == 0xD
            || (cp >= 0x20 && cp <= 0xD7FF)
            || (cp >= 0xE000 && cp <= 0xFFFD)
            || (cp >= 0x10000 && cp <= 0x10FFFF);
    }
}
