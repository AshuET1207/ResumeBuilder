package com.parichaya.model;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class SaveLoadTest {

    @Test
    void roundTripPreservesEverything() {
        Resume original = SampleResume.longResume();
        original.template = "modern";
        original.settings.accentColor = "#aa3366";
        original.settings.fontFamily = "Lora";
        original.settings.fontSize = 11.5;
        original.sections.get(1).visible = false;

        String json = original.toJson();
        Resume loaded = Resume.fromJson(json);

        assertEquals(json, loaded.toJson());
        assertEquals("modern", loaded.template);
        assertEquals("#aa3366", loaded.settings.accentColor);
        assertEquals("Lora", loaded.settings.fontFamily);
        assertEquals(11.5, loaded.settings.fontSize);
        assertFalse(loaded.sections.get(1).visible);
        assertEquals(original.sections.size(), loaded.sections.size());
    }

    @Test
    void unicodeSurvives() {
        Resume original = SampleResume.basic();
        original.profile.fullName = "अनिल कुमार 😀 <b>&\"quotes\"</b>";

        Resume loaded = Resume.fromJson(original.toJson());

        assertEquals(original.profile.fullName, loaded.profile.fullName);
    }

    @Test
    void sectionOrderSurvives() {
        Resume original = SampleResume.basic();
        Collections.swap(original.sections, 0, 2);
        List<String> expected = ids(original);

        Resume loaded = Resume.fromJson(original.toJson());

        assertEquals(expected, ids(loaded));
    }

    @Test
    void emptyObjectGetsDefaults() {
        Resume r = Resume.fromJson("{}");

        assertEquals(Resume.CURRENT_VERSION, r.version);
        assertEquals("classic", r.template);
        assertNotNull(r.profile);
        assertEquals(Settings.DEFAULT_ACCENT, r.settings.accentColor);
        assertTrue(r.sections.isEmpty());
    }

    @Test
    void nullsAreRepaired() {
        Resume r = Resume.fromJson("{\"profile\":null,\"settings\":null,\"sections\":[null,"
            + "{\"id\":null,\"type\":\"weird\",\"title\":null,\"entries\":[null,{\"bullets\":[null,\"a\"]}]}]}");

        assertNotNull(r.profile);
        assertNotNull(r.settings);
        assertEquals(1, r.sections.size());

        Section s = r.sections.get(0);
        assertFalse(s.id.isBlank());
        assertEquals("custom", s.type);
        assertEquals("", s.title);
        assertTrue(s.visible);
        assertEquals(1, s.entries.size());
        assertEquals(List.of("a"), s.entries.get(0).bullets);
    }

    @Test
    void duplicateSectionIdsAreMadeUnique() {
        Resume r = Resume.fromJson("{\"sections\":[{\"id\":\"a\"},{\"id\":\"a\"},{\"id\":\"bad id!\"}]}");

        assertEquals(3, ids(r).stream().distinct().count());
    }

    @Test
    void unknownFieldsAreIgnored() {
        Resume r = Resume.fromJson("{\"template\":\"compact\",\"futureThing\":{\"x\":1}}");

        assertEquals("compact", r.template);
    }

    @Test
    void unsafeStyleValuesFallBackToDefaults() {
        Resume r = Resume.fromJson("{\"settings\":{\"accentColor\":\"red;}body{display:none\","
            + "\"fontFamily\":\"a;b\",\"fontSize\":99}}");

        assertEquals(Settings.DEFAULT_ACCENT, r.settings.accentColor);
        assertEquals(Settings.DEFAULT_FONT, r.settings.fontFamily);
        assertEquals(Settings.MAX_FONT_SIZE, r.settings.fontSize);
    }

    @Test
    void fontSizeIsClampedAtTheLowEnd() {
        assertEquals(Settings.MIN_FONT_SIZE, Resume.fromJson("{\"settings\":{\"fontSize\":2}}").settings.fontSize);
    }

    @Test
    void newerFileVersionIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> Resume.fromJson("{\"version\":999}"));
    }

    @Test
    void invalidJsonIsRejected() {
        for (String bad : new String[] {"not json", "", "   ", "[]", "{} extra", "{\"sections\":5}"}) {
            assertThrows(IllegalArgumentException.class, () -> Resume.fromJson(bad), "input: " + bad);
        }
    }

    @Test
    void tooManySectionsAreRejected() {
        String sections = IntStream.range(0, Clean.MAX_SECTIONS + 1)
            .mapToObj(i -> "{}").collect(Collectors.joining(","));

        assertThrows(IllegalArgumentException.class, () -> Resume.fromJson("{\"sections\":[" + sections + "]}"));
    }

    @Test
    void overlongTextIsRejected() {
        String json = "{\"profile\":{\"headline\":\"" + "x".repeat(Clean.MAX_TEXT + 1) + "\"}}";

        assertThrows(IllegalArgumentException.class, () -> Resume.fromJson(json));
    }

    private static List<String> ids(Resume r) {
        return r.sections.stream().map(s -> s.id).collect(Collectors.toList());
    }
}