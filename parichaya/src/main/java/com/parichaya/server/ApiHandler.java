package com.parichaya.server;

import com.parichaya.model.Resume;
import com.parichaya.model.SampleResume;
import com.parichaya.pdf.PdfExporter;
import com.parichaya.render.Fonts;
import com.parichaya.render.ResumeRenderer;
import com.parichaya.render.TemplateRegistry;
import com.parichaya.util.Json;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** JSON API routes. */
public final class ApiHandler {

    static final int MAX_BODY = 2 * 1024 * 1024;

    /** What the editor needs to fill its template and font pickers. */
    public record Catalog(List<TemplateRegistry.Template> templates, List<String> fonts) {}

    private ApiHandler() {}

    /** GET /api/sample: a ready-made resume. */
    public static void sample(HttpExchange ex) throws IOException {
        if (!Http.requireMethod(ex, "GET")) return;
        Http.json(ex, 200, SampleResume.basic().toJson());
    }

    /** GET /api/templates: available templates and fonts. */
    public static void templates(HttpExchange ex) throws IOException {
        if (!Http.requireMethod(ex, "GET")) return;
        Http.json(ex, 200, Json.toJson(new Catalog(TemplateRegistry.all(), Fonts.names())));
    }

    /** POST /api/validate: returns the cleaned-up resume, or 400 if the data is unusable. */
    public static void validate(HttpExchange ex) throws IOException {
        if (!Http.requireMethod(ex, "POST")) return;
        Resume resume = readResume(ex);
        if (resume == null) return;
        Http.json(ex, 200, resume.toJson());
    }

    /** POST /api/render: resume JSON in, preview HTML out. */
    public static void render(HttpExchange ex) throws IOException {
        if (!Http.requireMethod(ex, "POST")) return;
        Resume resume = readResume(ex);
        if (resume == null) return;
        Http.html(ex, 200, ResumeRenderer.render(resume, ResumeRenderer.Mode.PREVIEW));
    }

    /** POST /api/pdf: resume JSON in, PDF file out. */
    public static void pdf(HttpExchange ex) throws IOException {
        if (!Http.requireMethod(ex, "POST")) return;
        Resume resume = readResume(ex);
        if (resume == null) return;

        byte[] pdf;
        try {
            pdf = PdfExporter.export(resume);
        } catch (Exception e) {
            e.printStackTrace();
            Http.error(ex, 500, "Could not create the PDF");
            return;
        }
        ex.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"" + pdfFileName(resume) + "\"");
        Http.send(ex, 200, "application/pdf", pdf);
    }

    /** An ASCII-only download name such as "Anil-Verma-Resume.pdf". */
    static String pdfFileName(Resume resume) {
        String base = resume.profile.fullName.replaceAll("[^A-Za-z0-9]+", "-").replaceAll("^-+|-+$", "");
        return (base.isEmpty() ? "resume" : base + "-Resume") + ".pdf";
    }

    /** Reads and cleans the resume in the request body. On failure it sends the error and returns null. */
    private static Resume readResume(HttpExchange ex) throws IOException {
        String body;
        try {
            body = new String(Http.readBody(ex, MAX_BODY), StandardCharsets.UTF_8);
        } catch (Http.BodyTooLargeException e) {
            Http.error(ex, 413, "Data is too large");
            return null;
        }
        try {
            return Resume.fromJson(body);
        } catch (IllegalArgumentException e) {
            Http.error(ex, 400, e.getMessage());
            return null;
        }
    }
}