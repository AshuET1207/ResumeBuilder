package com.parichaya.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * One item inside a section: a job, a degree, a project, or a skill group.
 * Every field is optional. Dates are free text such as "Jan 2022" or "Present".
 */
public class Entry {

    public String title = "";
    public String subtitle = "";
    public String location = "";
    public String startDate = "";
    public String endDate = "";
    public String url = "";
    public String description = "";
    public List<String> bullets = new ArrayList<>();

    void normalize() {
        title = Clean.text(title, "entry title");
        subtitle = Clean.text(subtitle, "entry subtitle");
        location = Clean.text(location, "entry location");
        startDate = Clean.text(startDate, "start date");
        endDate = Clean.text(endDate, "end date");
        url = Clean.text(url, "entry link");
        description = Clean.text(description, "entry description");
        if (bullets == null) bullets = new ArrayList<>();
        bullets.removeIf(Objects::isNull);
        Clean.limit(bullets.size(), Clean.MAX_BULLETS, "bullet points");
        bullets.replaceAll(b -> Clean.text(b, "bullet point"));
    }
}