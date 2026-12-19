package com.parichaya.model;

/** Shared cleanup rules used by the model classes. */
final class Clean {

    static final int MAX_TEXT = 10_000;
    static final int MAX_SECTIONS = 30;
    static final int MAX_ENTRIES = 100;
    static final int MAX_BULLETS = 50;
    static final int MAX_LINKS = 10;

    private Clean() {}

    /** null becomes "", and overly long text is rejected. */
    static String text(String s, String field) {
        if (s == null) return "";
        if (s.length() > MAX_TEXT) {
            throw new IllegalArgumentException(field + " is too long (max " + MAX_TEXT + " characters)");
        }
        return s;
    }

    static void limit(int size, int max, String what) {
        if (size > max) {
            throw new IllegalArgumentException("Too many " + what + " (max " + max + ")");
        }
    }
}