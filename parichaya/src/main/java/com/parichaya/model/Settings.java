package com.parichaya.model;

import java.util.Locale;

/** Look and feel options. These values end up in CSS, so they are strictly validated. */
public class Settings {

    public static final String DEFAULT_ACCENT = "#2563eb";
    public static final String DEFAULT_FONT = "Inter";
    public static final double DEFAULT_FONT_SIZE = 10.0;
    public static final double MIN_FONT_SIZE = 8.0;
    public static final double MAX_FONT_SIZE = 14.0;

    public String accentColor = DEFAULT_ACCENT;
    public String fontFamily = DEFAULT_FONT;
    /** Body text size in points. */
    public double fontSize = DEFAULT_FONT_SIZE;

    void normalize() {
        if (accentColor == null || !accentColor.matches("#[0-9a-fA-F]{6}")) {
            accentColor = DEFAULT_ACCENT;
        } else {
            accentColor = accentColor.toLowerCase(Locale.ROOT);
        }

        if (fontFamily == null || !fontFamily.matches("[A-Za-z0-9 \\-]{1,40}")) {
            fontFamily = DEFAULT_FONT;
        }

        if (Double.isNaN(fontSize) || Double.isInfinite(fontSize)) {
            fontSize = DEFAULT_FONT_SIZE;
        }
        fontSize = Math.max(MIN_FONT_SIZE, Math.min(MAX_FONT_SIZE, fontSize));
    }
}