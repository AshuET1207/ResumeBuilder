package com.parichaya.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** A titled block of the resume. Its position in Resume.sections is its display order. */
public class Section {

    public static final Set<String> TYPES =
        Set.of("summary", "experience", "education", "skills", "projects", "custom");

    public String id = "";
    public String type = "custom";
    public String title = "";
    public boolean visible = true;
    public List<Entry> entries = new ArrayList<>();

    void normalize(Set<String> usedIds) {
        if (id == null || !id.matches("[A-Za-z0-9_-]{1,64}") || usedIds.contains(id)) {
            id = newId(usedIds);
        }
        usedIds.add(id);

        type = type == null ? "custom" : type.toLowerCase(Locale.ROOT);
        if (!TYPES.contains(type)) type = "custom";

        title = Clean.text(title, "section title");

        if (entries == null) entries = new ArrayList<>();
        entries.removeIf(Objects::isNull);
        Clean.limit(entries.size(), Clean.MAX_ENTRIES, "entries in a section");
        for (Entry e : entries) e.normalize();
    }

    private static String newId(Set<String> used) {
        String candidate;
        do {
            candidate = "sec-" + UUID.randomUUID().toString().substring(0, 8);
        } while (used.contains(candidate));
        return candidate;
    }
}