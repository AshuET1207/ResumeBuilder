package com.parichaya.render;

import com.parichaya.model.Entry;
import com.parichaya.model.Resume;
import com.parichaya.model.SampleResume;
import com.parichaya.model.Section;
import org.junit.jupiter.api.Test;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class ResumeRendererTest {

    private static String preview(Resume r) {
        return ResumeRenderer.render(r, ResumeRenderer.Mode.PREVIEW);
    }

    private static String pdf(Resume r) {
        return ResumeRenderer.render(r, ResumeRenderer.Mode.PDF);
    }

    private static void assertWellFormed(String html) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            f.newDocumentBuilder().parse(new InputSource(new StringReader(html)));
        } catch (Exception e) {
            fail("HTML is not well-formed XML: " + e.getMessage());
        }
    }

    @Test
    void containsProfileAndSections() {
        String html = preview(SampleResume.basic());

        assertTrue(html.contains("Anil Verma"));
        assertTrue(html.contains("Senior Software Engineer"));
        assertTrue(html.contains(">Experience<"));
        assertTrue(html.contains(">Skills<"));
    }

    @Test
    void sectionOrderFollowsListOrder() {
        Resume r = SampleResume.basic();
        String before = preview(r);
        assertTrue(before.indexOf(">Experience<") < before.indexOf(">Education<"));

        Collections.swap(r.sections, 1, 2); // experience <-> education
        String after = preview(r);
        assertTrue(after.indexOf(">Education<") < after.indexOf(">Experience<"));
    }

    @Test
    void userTextIsEscaped() {
        Resume r = SampleResume.basic();
        r.profile.fullName = "<script>alert(1)</script>";
        r.sections.get(1).entries.get(0).bullets.add("a & b <i>x</i>");

        String html = preview(r);

        assertFalse(html.contains("<script>"));
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
        assertTrue(html.contains("a &amp; b &lt;i&gt;x&lt;/i&gt;"));
    }

    @Test
    void hiddenAndEmptySectionsAreLeftOut() {
        Resume r = SampleResume.basic();
        r.sections.get(1).visible = false;                 // experience hidden
        r.sections.get(2).entries.clear();                 // education empty
        r.sections.get(3).entries.get(0).title = "";       // skills still has other rows

        String html = preview(r);

        assertFalse(html.contains(">Experience<"));
        assertFalse(html.contains(">Education<"));
        assertTrue(html.contains(">Skills<"));
    }

    @Test
    void blankEntriesAreSkipped() {
        Resume r = SampleResume.basic();
        Section s = r.sections.get(2);
        s.entries.clear();
        s.entries.add(new Entry());

        assertFalse(preview(r).contains(">Education<"));
    }

    @Test
    void settingsAreApplied() {
        Resume r = SampleResume.basic();
        r.settings.accentColor = "#aa3366";
        r.settings.fontSize = 11.5;
        r.settings.fontFamily = "Lora";

        String html = preview(r);

        assertTrue(html.contains("#aa3366"));
        assertTrue(html.contains("11.5pt"));
        assertTrue(html.contains("\"Lora\""));
        assertTrue(html.contains("Georgia"));
    }

    @Test
    void noPlaceholdersLeftBehind() {
        assertFalse(preview(SampleResume.basic()).contains("{{"));
    }

    @Test
    void unknownTemplateFallsBackToClassic() {
        Resume r = SampleResume.basic();
        r.template = "does-not-exist";

        assertTrue(preview(r).contains("class=\"tpl-classic\""));
    }

    @Test
    void unknownFontFallsBackToDefault() {
        Resume r = SampleResume.basic();
        r.settings.fontFamily = "Comic Sans";

        assertTrue(preview(r).contains("\"Inter\""));
        assertFalse(preview(r).contains("Comic"));
    }

    @Test
    void previewAndPdfModesDiffer() {
        Resume r = SampleResume.basic();
        String preview = preview(r);
        String pdf = pdf(r);

        assertTrue(preview.contains("@font-face"));
        assertFalse(preview.contains("@page"));
        assertTrue(pdf.contains("@page { size: A4; margin: 15mm; }"));
        assertFalse(pdf.contains("@font-face"));
    }

    @Test
    void outputIsWellFormedForEveryTemplateAndMode() {
        for (TemplateRegistry.Template t : TemplateRegistry.all()) {
            for (Resume r : new Resume[] {SampleResume.basic(), SampleResume.longResume(), new Resume()}) {
                r.template = t.id();
                assertWellFormed(preview(r));
                assertWellFormed(pdf(r));
            }
        }
    }

    @Test
    void awkwardTextStillGivesWellFormedOutput() {
        Resume r = SampleResume.basic();
        r.profile.fullName = "A\u0000B <&> \"q\" 'a' \uD800 अनिल 😀";
        r.sections.get(0).entries.get(0).description = "line 1\r\nline 2 <br> & more\n\nline 4";

        assertWellFormed(preview(r));
        assertWellFormed(pdf(r));
    }

    @Test
    void emptyResumeRendersAnEmptyPage() {
        String html = preview(new Resume());

        assertFalse(html.contains("class=\"header\""));
        assertFalse(html.contains("class=\"section"));
    }

    @Test
    void dateRangeUsesAnEnDash() {
        Resume r = SampleResume.basic();
        Entry e = r.sections.get(1).entries.get(0);
        e.startDate = "2020";
        e.endDate = "2022";

        assertTrue(preview(r).contains("2020 \u2013 2022"));
    }

    private static int count(String text, String needle) {
        return text.split(java.util.regex.Pattern.quote(needle), -1).length - 1;
    }

    @Test
    void everyTitledSectionHasOneKeepGroupWithItsHeading() {
        String html = preview(SampleResume.basic());

        assertEquals(5, count(html, "<div class=\"keep\">"));
        assertTrue(html.contains("<div class=\"keep\"><h2 class=\"section-title\">Experience</h2>"));
    }

    @Test
    void untitledCustomSectionHasNoKeepGroup() {
        Resume r = new Resume();
        Section s = new Section();
        s.type = "custom";
        Entry e = new Entry();
        e.description = "just text";
        s.entries.add(e);
        r.sections.add(s);

        String html = preview(r);

        assertTrue(html.contains("just text"));
        assertEquals(0, count(html, "<div class=\"keep\">"));
    }

    @Test
    void pageBreakRulesArePresent() {
        String html = pdf(SampleResume.basic());

        assertTrue(html.contains("page-break-inside: avoid"));
        assertTrue(html.contains("page-break-after: avoid"));
    }

    private static Resume with(String templateId) {
        Resume r = SampleResume.basic();
        r.template = templateId;
        return r;
    }

    @Test
    void registryListsThreeTemplatesWithCss() {
        assertEquals(java.util.List.of("classic", "modern", "compact"),
            TemplateRegistry.all().stream().map(TemplateRegistry.Template::id).toList());
        for (TemplateRegistry.Template t : TemplateRegistry.all()) {
            assertFalse(TemplateRegistry.css(t).isBlank(), t.id());
            assertNotNull(TemplateRegistry.layout(t), t.id());
        }
    }

    @Test
    void templatesHaveDifferentStructure() {
        String classic = preview(with("classic"));
        String modern = preview(with("modern"));
        String compact = preview(with("compact"));

        assertTrue(classic.contains("<div class=\"header\">"));
        assertFalse(classic.contains("class=\"rows\""));

        assertTrue(modern.contains("<table class=\"rows\">"));
        assertTrue(modern.contains("<div class=\"header\">"));
        assertFalse(modern.contains("class=\"keep\""));

        assertTrue(compact.contains("<table class=\"header\">"));
        assertTrue(compact.contains("class=\"header-contact\""));
        assertFalse(compact.contains("class=\"rows\""));

        assertEquals(3, java.util.Set.of(classic, modern, compact).size());
    }

    @Test
    void templatesHaveDifferentLook() {
        String classic = TemplateRegistry.css(TemplateRegistry.get("classic"));
        String modern = TemplateRegistry.css(TemplateRegistry.get("modern"));
        String compact = TemplateRegistry.css(TemplateRegistry.get("compact"));

        assertTrue(modern.contains("background-color: {{accent}}"));     // filled header band
        assertTrue(modern.contains("border-left: 1.5pt solid"));          // vertical rule beside content
        assertTrue(compact.contains("background-color: {{accentTint}}")); // tinted heading bars
        assertTrue(compact.contains("display: inline"));                  // one-line entry heads
        assertTrue(classic.contains("text-align: center"));               // centered header
        assertFalse(classic.contains("background-color"));
    }

    @Test
    void sideLabelLayoutPutsEachHeadingInTheFirstRowOnly() {
        Resume r = with("modern");
        String html = preview(r);

        int entries = r.sections.stream().mapToInt(s -> s.entries.size()).sum();
        assertEquals(entries, count(html, "<tr class=\"row\">"));
        assertEquals(1, count(html, "<h2 class=\"section-title\">Experience</h2>"));
        assertEquals(5, count(html, "<h2 class=\"section-title\">"));
    }

    @Test
    void sideLabelLayoutWithAnUntitledSectionHasEmptyLabel() {
        Resume r = new Resume();
        r.template = "modern";
        Section s = new Section();
        s.type = "custom";
        Entry e = new Entry();
        e.description = "just text";
        s.entries.add(e);
        r.sections.add(s);

        String html = preview(r);

        assertTrue(html.contains("<td class=\"label\"></td>"));
        assertFalse(html.contains("<h2"));
    }

    @Test
    void accentTextColorFollowsBrightness() {
        assertEquals("#ffffff", ResumeRenderer.onAccent("#2563eb"));
        assertEquals("#ffffff", ResumeRenderer.onAccent("#000000"));
        assertEquals("#111111", ResumeRenderer.onAccent("#ffffff"));
        assertEquals("#111111", ResumeRenderer.onAccent("#ffe066"));
    }

    @Test
    void accentTintIsALightColor() {
        assertEquals("#ffffff", ResumeRenderer.tint("#ffffff"));
        assertEquals("#e0e0e0", ResumeRenderer.tint("#000000"));
        assertTrue(ResumeRenderer.tint("#2563eb").matches("#[0-9a-f]{6}"));
    }

    @Test
    void modernBandUsesReadableTextOnLightAccents() {
        Resume r = with("modern");
        r.settings.accentColor = "#ffe066";

        String html = preview(r);

        assertTrue(html.contains("color: #111111;"));
        assertFalse(html.contains("{{"));
    }
}