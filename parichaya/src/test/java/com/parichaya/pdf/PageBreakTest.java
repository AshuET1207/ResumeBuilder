package com.parichaya.pdf;

import com.parichaya.model.Entry;
import com.parichaya.model.Resume;
import com.parichaya.model.SampleResume;
import com.parichaya.model.Section;
import com.parichaya.render.TemplateRegistry;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks how a long resume is split into pages, for every template: nothing lost, no entry
 * cut in half, no heading left alone at the bottom of a page, no blank pages.
 */
class PageBreakTest {

    // One-word headings, so they stay on a single line even in the narrow label column of Modern.
    private static final String WORK = "Experience";
    private static final String SIDE = "Projects";
    private static final int ROLE_BULLETS = 4;
    private static final int TASK_BULLETS = 3;
    private static final String FILLER = "that reduced processing time and simplified on-call work for the whole team";

    private static final Pattern ENTRY = Pattern.compile("(Role|Task)-(\\d+)");
    private static final Pattern BULLET = Pattern.compile("Mark (Role|Task)-\\d+/\\d+");

    // ------------------------------------------------------------------ sample builders

    /** Entries carry markers (Role-3, Task-2, "Mark Role-3/1") so the test can find them in the PDF text. */
    private static Resume marked(String template, int roles, int tasks) {
        Resume r = new Resume();
        r.template = template;
        r.profile.fullName = "Page Break";
        r.profile.headline = "Test resume";
        r.sections.add(section("work", "experience", WORK, "Role", roles, ROLE_BULLETS));
        r.sections.add(section("side", "projects", SIDE, "Task", tasks, TASK_BULLETS));
        return r.normalize();
    }

    private static Section section(String id, String type, String title, String prefix, int count, int bullets) {
        Section s = new Section();
        s.id = id;
        s.type = type;
        s.title = title;
        for (int i = 1; i <= count; i++) {
            Entry e = new Entry();
            e.title = prefix + "-" + i;
            e.subtitle = "Company " + i;
            e.location = "Remote";
            e.startDate = "2020";
            e.endDate = "2022";
            for (int j = 1; j <= bullets; j++) {
                e.bullets.add("Mark " + prefix + "-" + i + "/" + j + " " + FILLER);
            }
            s.entries.add(e);
        }
        return s;
    }

    private static List<String> templateIds() {
        return TemplateRegistry.all().stream().map(TemplateRegistry.Template::id).toList();
    }

    // ------------------------------------------------------------------ PDF helpers

    private static List<String> pageTexts(Resume resume) throws IOException {
        byte[] pdf = PdfExporter.export(resume);
        try (PDDocument doc = PDDocument.load(pdf)) {
            PDFTextStripper stripper = new PDFTextStripper();
            List<String> pages = new ArrayList<>();
            for (int p = 1; p <= doc.getNumberOfPages(); p++) {
                stripper.setStartPage(p);
                stripper.setEndPage(p);
                pages.add(stripper.getText(doc));
            }
            return pages;
        }
    }

    private static boolean hasLine(List<String> lines, String text) {
        return lines.stream().anyMatch(l -> l.equalsIgnoreCase(text)); // headings are drawn in capitals
    }

    private static void assertCleanBreaks(List<String> pages, int roles, int tasks, String ctx) {
        // 1. No blank pages, and every entry sits on exactly one page.
        Map<String, Set<Integer>> pagesOfEntry = new TreeMap<>();
        for (int p = 0; p < pages.size(); p++) {
            assertFalse(pages.get(p).isBlank(), ctx + ": page " + (p + 1) + " is blank");
            Matcher m = ENTRY.matcher(pages.get(p));
            while (m.find()) {
                pagesOfEntry.computeIfAbsent(m.group(), k -> new TreeSet<>()).add(p + 1);
            }
        }
        assertEquals(roles + tasks, pagesOfEntry.size(), ctx + ": some entries are missing from the PDF");
        pagesOfEntry.forEach((entry, onPages) ->
            assertEquals(1, onPages.size(), ctx + ": " + entry + " is split across pages " + onPages));

        // 2. Every bullet appears exactly once: nothing lost or repeated at a page break.
        Matcher b = BULLET.matcher(String.join("\n", pages));
        int bullets = 0;
        while (b.find()) bullets++;
        assertEquals(roles * ROLE_BULLETS + tasks * TASK_BULLETS, bullets, ctx + ": bullets lost or duplicated");

        // 3. No heading alone at the bottom of a page, and each heading shares its page with its first entry.
        for (int p = 0; p < pages.size(); p++) {
            String text = pages.get(p);
            List<String> lines = text.lines().map(String::trim).filter(l -> !l.isEmpty()).toList();

            if (p < pages.size() - 1) {
                String last = lines.get(lines.size() - 1);
                assertFalse(last.equalsIgnoreCase(WORK) || last.equalsIgnoreCase(SIDE),
                    ctx + ": heading \"" + last + "\" is alone at the bottom of page " + (p + 1));
            }
            if (hasLine(lines, WORK)) {
                assertTrue(text.contains("Role-1"), ctx + ": " + WORK + " heading is apart from its first entry");
            }
            if (hasLine(lines, SIDE)) {
                assertTrue(text.contains("Task-1"), ctx + ": " + SIDE + " heading is apart from its first entry");
            }
        }
    }

    // ------------------------------------------------------------------ tests

    @Test
    void longSampleIsExactlyTwoPagesInEveryTemplate() throws Exception {
        for (String template : templateIds()) {
            Resume r = SampleResume.longResume();
            r.template = template;

            List<String> pages = pageTexts(r);

            assertEquals(2, pages.size(), template
                + ": if this is 1 or 3, change the job and project counts in SampleResume.longResume()");
            assertFalse(pages.get(1).isBlank(), template);
        }
    }

    @Test
    void basicSampleIsOnePageInEveryTemplate() throws Exception {
        for (String template : templateIds()) {
            Resume r = SampleResume.basic();
            r.template = template;
            assertEquals(1, pageTexts(r).size(), template);
        }
    }

    @Test
    void breaksAreCleanForEveryLength() throws Exception {
        for (String template : templateIds()) {
            int previous = 1;
            boolean reachedTwoPages = false;

            for (int roles = 1; roles <= 12; roles++) {
                String ctx = template + ", " + roles + " roles";
                List<String> pages = pageTexts(marked(template, roles, 3));
                assertCleanBreaks(pages, roles, 3, ctx);

                assertTrue(pages.size() >= previous, ctx + ": page count went down");
                assertTrue(pages.size() <= previous + 1, ctx + ": page count jumped by more than one");
                previous = pages.size();
                reachedTwoPages |= previous == 2;
            }
            assertTrue(reachedTwoPages, template + ": never produced a 2-page resume; increase the loop range");
        }
    }

    @Test
    void breaksAreCleanAtDifferentFontSizes() throws Exception {
        for (String template : templateIds()) {
            for (double size : new double[] {9, 10, 11, 12}) {
                for (int roles : new int[] {5, 7, 9}) {
                    Resume r = marked(template, roles, 4);
                    r.settings.fontSize = size;
                    assertCleanBreaks(pageTexts(r), roles, 4, template + ", " + roles + " roles at " + size + "pt");
                }
            }
        }
    }

    @Test
    void breaksAreCleanWhenTheSecondSectionStartsNearThePageEnd() throws Exception {
        // Many tasks, so the second heading lands at many different heights.
        for (String template : templateIds()) {
            for (int tasks = 1; tasks <= 8; tasks++) {
                assertCleanBreaks(pageTexts(marked(template, 6, tasks)), 6, tasks,
                    template + ", 6 roles, " + tasks + " tasks");
            }
        }
    }
}