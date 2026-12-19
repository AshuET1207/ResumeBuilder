package com.parichaya.render;

import com.parichaya.model.Entry;
import com.parichaya.model.Profile;
import com.parichaya.model.Resume;
import com.parichaya.model.Section;
import com.parichaya.model.Settings;

import java.util.ArrayList;
import java.util.List;

import static com.parichaya.render.HtmlEscaper.escape;
import static com.parichaya.render.HtmlEscaper.multiline;

/**
 * Turns a Resume into one self-contained HTML document. The browser preview and the PDF
 * export both use this class, so they cannot drift apart.
 *
 * The output is well-formed XHTML and uses only CSS 2.1-style layout (no flexbox, grid,
 * var() or calc()), because the PDF engine does not support those.
 *
 * Templates differ in CSS and, where needed, in structure (see TemplateRegistry.Layout).
 */
public final class ResumeRenderer {

    public enum Mode {
        /** For the browser iframe: adds padding that stands in for the page margin, and @font-face rules. */
        PREVIEW,
        /** For the PDF engine: uses @page for size and margin, and fonts are registered in code. */
        PDF
    }

    private static final String PAGE_MARGIN = "15mm";

    /** How far toward white the {{accentTint}} color is mixed (0 = accent, 1 = white). */
    private static final double TINT = 0.88;

    /** Accent colors brighter than this get dark text on top of them instead of white. */
    private static final double DARK_TEXT_ABOVE_LUMINANCE = 0.28;

    /**
     * Page-break rules shared by every template. Browsers ignore them; the PDF engine obeys them.
     * An entry is never cut in half, and a heading always travels with the first entry under it.
     */
    private static final String BASE_CSS =
        ".keep, .entry, .entry-head, .skill-row, .summary { page-break-inside: avoid; }\n"
        + "tr.row, tr.row td { page-break-inside: avoid; }\n"
        + ".section-title { page-break-after: avoid; }\n"
        + "ul.bullets li { page-break-inside: avoid; }\n";

    private ResumeRenderer() {}

    public static String render(Resume input, Mode mode) {
        Resume r = input.normalize();
        Settings st = r.settings;
        TemplateRegistry.Template template = TemplateRegistry.get(r.template);
        TemplateRegistry.Layout layout = TemplateRegistry.layout(template);
        Fonts.Family font = Fonts.resolve(st.fontFamily);

        String css = TemplateRegistry.css(template)
            .replace("{{accentTint}}", tint(st.accentColor))
            .replace("{{accent}}", st.accentColor)
            .replace("{{onAccent}}", onAccent(st.accentColor))
            .replace("{{fontFamily}}", Fonts.stack(font))
            .replace("{{fontSize}}", String.valueOf(st.fontSize));

        StringBuilder sb = new StringBuilder(8192);
        sb.append("<!DOCTYPE html>\n");
        sb.append("<html xmlns=\"http://www.w3.org/1999/xhtml\" lang=\"en\">\n<head>\n");
        sb.append("<meta charset=\"utf-8\"/>\n");
        sb.append("<title>").append(escape(r.profile.fullName.isBlank() ? "Resume" : r.profile.fullName + " - Resume"))
            .append("</title>\n<style>\n");
        if (mode == Mode.PREVIEW) sb.append(Fonts.fontFaces(font));
        sb.append(modeCss(mode));
        sb.append(BASE_CSS);
        sb.append(css).append("\n</style>\n</head>\n");
        sb.append("<body class=\"tpl-").append(template.id()).append("\">\n<div class=\"resume\">\n");

        header(sb, r.profile, layout.header());
        for (Section s : r.sections) section(sb, s, layout.sections());

        sb.append("</div>\n</body>\n</html>\n");
        return sb.toString();
    }

    private static String modeCss(Mode mode) {
        if (mode == Mode.PDF) {
            return "@page { size: A4; margin: " + PAGE_MARGIN + "; }\nbody { margin: 0; padding: 0; }\n";
        }
        // A4 is 210 x 297 mm: 180 mm of content plus 15 mm padding on each side.
        return "html { background: #ffffff; }\nbody { margin: 0; padding: " + PAGE_MARGIN
            + "; width: 180mm; min-height: 267mm; }\n";
    }

    // ------------------------------------------------------------ accent helpers

    /** Text color that stays readable on top of the accent color. */
    static String onAccent(String hex) {
        return luminance(hex) > DARK_TEXT_ABOVE_LUMINANCE ? "#111111" : "#ffffff";
    }

    /** A very light version of the accent color, for subtle backgrounds. */
    static String tint(String hex) {
        StringBuilder sb = new StringBuilder("#");
        for (int i = 0; i < 3; i++) {
            int v = Integer.parseInt(hex.substring(1 + 2 * i, 3 + 2 * i), 16);
            int t = (int) Math.round(v + (255 - v) * TINT);
            sb.append(String.format("%02x", t));
        }
        return sb.toString();
    }

    /** Relative luminance as defined by WCAG, from a #rrggbb string. */
    private static double luminance(String hex) {
        double[] c = new double[3];
        for (int i = 0; i < 3; i++) {
            double v = Integer.parseInt(hex.substring(1 + 2 * i, 3 + 2 * i), 16) / 255.0;
            c[i] = v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
    }

    // ---------------------------------------------------------------- header

    private static void header(StringBuilder sb, Profile p, TemplateRegistry.HeaderStyle style) {
        List<String> contact = new ArrayList<>();
        for (String v : new String[] {p.email, p.phone, p.location}) {
            if (!v.isBlank()) contact.add(v);
        }
        for (String link : p.links) {
            if (!link.isBlank()) contact.add(link);
        }
        if (p.fullName.isBlank() && p.headline.isBlank() && contact.isEmpty()) return;

        if (style == TemplateRegistry.HeaderStyle.SPLIT) {
            splitHeader(sb, p, contact);
        } else {
            stackedHeader(sb, p, contact);
        }
    }

    private static void stackedHeader(StringBuilder sb, Profile p, List<String> contact) {
        sb.append("<div class=\"header\">\n");
        nameAndHeadline(sb, p);
        if (!contact.isEmpty()) {
            sb.append("<div class=\"contact\">");
            for (int i = 0; i < contact.size(); i++) {
                if (i > 0) sb.append("<span class=\"sep\"> &#183; </span>");
                sb.append("<span class=\"item\">").append(escape(contact.get(i))).append("</span>");
            }
            sb.append("</div>\n");
        }
        sb.append("</div>\n");
    }

    private static void splitHeader(StringBuilder sb, Profile p, List<String> contact) {
        sb.append("<table class=\"header\"><tr><td class=\"header-main\">\n");
        nameAndHeadline(sb, p);
        sb.append("</td><td class=\"header-contact\">");
        for (String c : contact) {
            sb.append("<div class=\"item\">").append(escape(c)).append("</div>");
        }
        sb.append("</td></tr></table>\n");
    }

    private static void nameAndHeadline(StringBuilder sb, Profile p) {
        if (!p.fullName.isBlank()) {
            sb.append("<h1 class=\"name\">").append(escape(p.fullName)).append("</h1>\n");
        }
        if (!p.headline.isBlank()) {
            sb.append("<div class=\"headline\">").append(escape(p.headline)).append("</div>\n");
        }
    }

    // --------------------------------------------------------------- sections

    private static void section(StringBuilder sb, Section s, TemplateRegistry.SectionStyle style) {
        if (!s.visible) return;
        List<Entry> entries = s.entries.stream().filter(e -> !isEmpty(e)).toList();
        if (entries.isEmpty()) return;

        sb.append("<div class=\"section section-").append(s.type)
            .append("\" id=\"").append(escape(s.id)).append("\">\n");

        List<String> blocks = new ArrayList<>();
        for (Entry e : entries) {
            StringBuilder block = new StringBuilder();
            switch (s.type) {
                case "summary" -> summary(block, e);
                case "skills" -> skillRow(block, e);
                default -> entry(block, e);
            }
            blocks.add(block.toString());
        }

        String title = s.title.isBlank() ? defaultTitle(s.type) : s.title;
        String heading = title.isBlank() ? "" : "<h2 class=\"section-title\">" + escape(title) + "</h2>\n";

        if (style == TemplateRegistry.SectionStyle.SIDE_LABEL) {
            // One row per entry. The heading shares the first row, so it can never be left alone
            // at the bottom of a page, and rows are never split by a page break.
            sb.append("<table class=\"rows\">\n");
            for (int i = 0; i < blocks.size(); i++) {
                sb.append("<tr class=\"row\"><td class=\"label\">").append(i == 0 ? heading : "")
                    .append("</td><td class=\"content\">").append(blocks.get(i)).append("</td></tr>\n");
            }
            sb.append("</table>\n");
        } else {
            int first = 0;
            if (!heading.isEmpty()) {
                // Heading and first entry share one "keep" group, so a heading is never
                // left alone at the bottom of a page.
                sb.append("<div class=\"keep\">").append(heading).append(blocks.get(0)).append("</div>\n");
                first = 1;
            }
            for (int i = first; i < blocks.size(); i++) sb.append(blocks.get(i));
        }
        sb.append("</div>\n");
    }

    private static String defaultTitle(String type) {
        return switch (type) {
            case "summary" -> "Summary";
            case "experience" -> "Experience";
            case "education" -> "Education";
            case "skills" -> "Skills";
            case "projects" -> "Projects";
            default -> "";
        };
    }

    private static void summary(StringBuilder sb, Entry e) {
        String text = e.description.isBlank() ? e.title : e.description;
        sb.append("<div class=\"summary\">").append(multiline(text)).append("</div>\n");
    }

    private static void skillRow(StringBuilder sb, Entry e) {
        String items = e.description;
        if (items.isBlank()) {
            items = String.join(", ", e.bullets.stream().filter(b -> !b.isBlank()).toList());
        }
        sb.append("<div class=\"skill-row\">");
        if (!e.title.isBlank()) {
            sb.append("<span class=\"skill-name\">").append(escape(e.title)).append(":</span> ");
        }
        sb.append("<span class=\"skill-items\">").append(escape(items)).append("</span></div>\n");
    }

    private static void entry(StringBuilder sb, Entry e) {
        sb.append("<div class=\"entry\">\n");

        String dates = dateRange(e);
        if (!e.title.isBlank() || !e.subtitle.isBlank() || !dates.isBlank() || !e.location.isBlank()) {
            sb.append("<table class=\"entry-head\"><tr><td class=\"entry-main\">");
            if (!e.title.isBlank()) {
                sb.append("<div class=\"entry-title\">").append(escape(e.title)).append("</div>");
            }
            if (!e.subtitle.isBlank()) {
                sb.append("<div class=\"entry-sub\">").append(escape(e.subtitle)).append("</div>");
            }
            sb.append("</td><td class=\"entry-meta\">");
            if (!dates.isBlank()) {
                sb.append("<div class=\"entry-dates\">").append(escape(dates)).append("</div>");
            }
            if (!e.location.isBlank()) {
                sb.append("<div class=\"entry-location\">").append(escape(e.location)).append("</div>");
            }
            sb.append("</td></tr></table>\n");
        }

        if (!e.url.isBlank()) {
            sb.append("<div class=\"entry-url\">").append(escape(e.url)).append("</div>\n");
        }
        if (!e.description.isBlank()) {
            sb.append("<div class=\"entry-desc\">").append(multiline(e.description)).append("</div>\n");
        }

        List<String> bullets = e.bullets.stream().filter(b -> !b.isBlank()).toList();
        if (!bullets.isEmpty()) {
            sb.append("<ul class=\"bullets\">");
            for (String b : bullets) sb.append("<li>").append(escape(b)).append("</li>");
            sb.append("</ul>\n");
        }
        sb.append("</div>\n");
    }

    private static String dateRange(Entry e) {
        boolean start = !e.startDate.isBlank();
        boolean end = !e.endDate.isBlank();
        if (start && end) return e.startDate + " \u2013 " + e.endDate;
        return start ? e.startDate : (end ? e.endDate : "");
    }

    private static boolean isEmpty(Entry e) {
        return e.title.isBlank() && e.subtitle.isBlank() && e.location.isBlank()
            && e.startDate.isBlank() && e.endDate.isBlank() && e.url.isBlank()
            && e.description.isBlank() && e.bullets.stream().allMatch(String::isBlank);
    }
}