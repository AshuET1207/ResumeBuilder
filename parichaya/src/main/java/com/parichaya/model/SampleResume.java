package com.parichaya.model;

import java.util.ArrayList;
import java.util.List;

/** Ready-made resumes for the "load sample" button, renderer work and page-break tests. */
public final class SampleResume {

    private SampleResume() {}

    /** A normal one-page resume. */
    public static Resume basic() {
        Resume r = base();
        r.sections.add(summary());
        r.sections.add(experience(2, 3));
        r.sections.add(education());
        r.sections.add(skills());
        r.sections.add(projects(1));
        return r.normalize();
    }

    /** About one and a half pages, so it must break onto a second page. Tune the numbers if the page-break tests say so. */
    public static Resume longResume() {
        Resume r = base();
        r.sections.add(summary());
        r.sections.add(experience(6, 5));
        r.sections.add(education());
        r.sections.add(skills());
        r.sections.add(projects(3));
        return r.normalize();
    }

    private static Resume base() {
        Resume r = new Resume();
        r.template = "classic";
        r.profile.fullName = "Anil Verma";
        r.profile.headline = "Senior Software Engineer";
        r.profile.email = "anil.verma@example.com";
        r.profile.phone = "+91 98765 43210";
        r.profile.location = "Lucknow, India";
        r.profile.links = new ArrayList<>(List.of("github.com/anilverma", "linkedin.com/in/anilverma"));
        return r;
    }

    private static Section section(String id, String type, String title) {
        Section s = new Section();
        s.id = id;
        s.type = type;
        s.title = title;
        return s;
    }

    private static Section summary() {
        Section s = section("summary", "summary", "Summary");
        Entry e = new Entry();
        e.description = "Engineer with 9 years of experience building reliable backend systems "
            + "and developer tools. Comfortable owning a project from design to production.";
        s.entries.add(e);
        return s;
    }

    private static Section experience(int jobs, int bulletsPerJob) {
        Section s = section("experience", "experience", "Experience");
        for (int i = 0; i < jobs; i++) {
            Entry e = new Entry();
            e.title = "Software Engineer " + (jobs - i);
            e.subtitle = "Company " + (char) ('A' + i);
            e.location = "Remote";
            e.startDate = "Jan " + (2024 - 2 * (i + 1));
            e.endDate = i == 0 ? "Present" : "Dec " + (2024 - 2 * i);
            for (int b = 1; b <= bulletsPerJob; b++) {
                e.bullets.add("Shipped feature " + b + ": cut processing time by " + (10 * b) + "% for all users.");
            }
            s.entries.add(e);
        }
        return s;
    }

    private static Section education() {
        Section s = section("education", "education", "Education");
        Entry e = new Entry();
        e.title = "B.Tech, Computer Science";
        e.subtitle = "State Technical University";
        e.startDate = "2011";
        e.endDate = "2015";
        s.entries.add(e);
        return s;
    }

    private static Section skills() {
        Section s = section("skills", "skills", "Skills");
        String[][] groups = {
            {"Languages", "Java, Kotlin, Python, SQL"},
            {"Tools", "Maven, Git, Docker, Linux"},
            {"Practices", "Code review, testing, mentoring"}
        };
        for (String[] g : groups) {
            Entry e = new Entry();
            e.title = g[0];
            e.description = g[1];
            s.entries.add(e);
        }
        return s;
    }

    private static Section projects(int count) {
        Section s = section("projects", "projects", "Projects");
        for (int i = 1; i <= count; i++) {
            Entry e = new Entry();
            e.title = "Project " + i;
            e.url = "github.com/anilverma/project-" + i;
            e.description = "A small open source tool that solves one problem well.";
            e.bullets.add("Used by teams in several organizations.");
            s.entries.add(e);
        }
        return s;
    }
}