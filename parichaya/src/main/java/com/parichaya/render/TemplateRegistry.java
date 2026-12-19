package com.parichaya.render;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Knows which templates exist, how each one is laid out, and loads its CSS from
 * resources/templates/{id}/template.css.
 */
public final class TemplateRegistry {

    /** What the editor shows in its template picker. */
    public record Template(String id, String name, String description) {}

    /** How the name and contact details are marked up. */
    public enum HeaderStyle {
        /** Name, headline and contact line stacked in a block (centered, banded, ... is up to the CSS). */
        STACKED,
        /** A two-cell table: name and headline on the left, contact details on the right. */
        SPLIT
    }

    /** How the sections are marked up. */
    public enum SectionStyle {
        /** Heading above its entries. */
        STACKED,
        /** A table with one row per entry; the heading sits in a narrow left column beside the first entry. */
        SIDE_LABEL
    }

    public record Layout(HeaderStyle header, SectionStyle sections) {}

    public static final String DEFAULT_ID = "classic";

    private static final List<Template> ALL = List.of(
        new Template("classic", "Classic",
            "Centered header, ruled section titles. Traditional and ATS-friendly."),
        new Template("modern", "Modern",
            "Color header band, section labels in a left column with a vertical rule."),
        new Template("compact", "Compact",
            "Dense, one-line entry headers and tinted heading bars. Fits more on a page.")
    );

    private static final Map<String, Layout> LAYOUTS = Map.of(
        "classic", new Layout(HeaderStyle.STACKED, SectionStyle.STACKED),
        "modern", new Layout(HeaderStyle.STACKED, SectionStyle.SIDE_LABEL),
        "compact", new Layout(HeaderStyle.SPLIT, SectionStyle.STACKED)
    );

    private static final Map<String, String> CSS_CACHE = new ConcurrentHashMap<>();

    private TemplateRegistry() {}

    public static List<Template> all() {
        return ALL;
    }

    /** Unknown ids fall back to the default template. */
    public static Template get(String id) {
        for (Template t : ALL) {
            if (t.id().equals(id)) return t;
        }
        return ALL.get(0);
    }

    public static Layout layout(Template t) {
        return LAYOUTS.get(t.id());
    }

    public static String css(Template t) {
        return CSS_CACHE.computeIfAbsent(t.id(), TemplateRegistry::load);
    }

    private static String load(String id) {
        String path = "templates/" + id + "/template.css";
        try (InputStream in = TemplateRegistry.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("Missing template file: " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read template file: " + path, e);
        }
    }
}