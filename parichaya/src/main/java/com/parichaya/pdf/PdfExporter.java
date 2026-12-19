package com.parichaya.pdf;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.parichaya.model.Resume;
import com.parichaya.render.Fonts;
import com.parichaya.render.ResumeRenderer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Resume in, PDF bytes out. The page is drawn as vector text with embedded fonts,
 * so the text can be selected and copied. Nothing is turned into an image.
 */
public final class PdfExporter {

    private PdfExporter() {}

    public static byte[] export(Resume resume) throws IOException {
        Resume r = resume.normalize();
        String html = ResumeRenderer.render(r, ResumeRenderer.Mode.PDF);
        return fromHtml(html, Fonts.resolve(r.settings.fontFamily));
    }

    static byte[] fromHtml(String html, Fonts.Family family) throws IOException {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            FontLoader.register(builder, family);
            // The renderer output is already well-formed XHTML and has no external resources.
            builder.withHtmlContent(html, null);
            builder.toStream(out);
            builder.run();
            return out.toByteArray();
        }
    }
}