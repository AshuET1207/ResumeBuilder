package com.parichaya.model;

import com.parichaya.util.Json;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * The whole resume. This exact structure, serialized as JSON, is also the save file,
 * so loading a saved file restores everything.
 */
public class Resume {

    /** Bump this when the file format changes in a way old code can't read. */
    public static final int CURRENT_VERSION = 1;

    public int version = CURRENT_VERSION;
    public String template = "classic";
    public Profile profile = new Profile();
    public Settings settings = new Settings();
    /** Display order is list order. */
    public List<Section> sections = new ArrayList<>();

    /** Parses JSON (a save file or an API request) and repairs missing or invalid parts. */
    public static Resume fromJson(String json) {
        return Json.fromJson(json, Resume.class).normalize();
    }

    public String toJson() {
        return Json.toJson(this);
    }

    /** Fills in defaults, fixes bad values and enforces limits. Throws IllegalArgumentException if unusable. */
    public Resume normalize() {
        if (version <= 0) version = CURRENT_VERSION;
        if (version > CURRENT_VERSION) {
            throw new IllegalArgumentException(
                "This file was made by a newer version of Parichaya (file format " + version + ")");
        }

        template = template == null ? "classic" : template.toLowerCase(Locale.ROOT);
        if (!template.matches("[a-z0-9_-]{1,32}")) template = "classic";

        if (profile == null) profile = new Profile();
        profile.normalize();

        if (settings == null) settings = new Settings();
        settings.normalize();

        if (sections == null) sections = new ArrayList<>();
        sections.removeIf(Objects::isNull);
        Clean.limit(sections.size(), Clean.MAX_SECTIONS, "sections");

        Set<String> usedIds = new HashSet<>();
        for (Section s : sections) s.normalize(usedIds);

        return this;
    }
}