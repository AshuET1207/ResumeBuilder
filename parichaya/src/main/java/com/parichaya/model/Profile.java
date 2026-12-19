package com.parichaya.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The header block: name, headline and contact details. */
public class Profile {

    public String fullName = "";
    public String headline = "";
    public String email = "";
    public String phone = "";
    public String location = "";
    public List<String> links = new ArrayList<>();

    void normalize() {
        fullName = Clean.text(fullName, "name");
        headline = Clean.text(headline, "headline");
        email = Clean.text(email, "email");
        phone = Clean.text(phone, "phone");
        location = Clean.text(location, "location");
        if (links == null) links = new ArrayList<>();
        links.removeIf(Objects::isNull);
        Clean.limit(links.size(), Clean.MAX_LINKS, "links");
        links.replaceAll(l -> Clean.text(l, "link"));
    }
}