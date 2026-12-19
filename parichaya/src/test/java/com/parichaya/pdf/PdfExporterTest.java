package com.parichaya.pdf;

import com.parichaya.model.Resume;
import com.parichaya.model.SampleResume;
import com.parichaya.render.Fonts;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class PdfExporterTest {

    private static String text(byte[] pdf) throws IOException {
        try (PDDocument doc = PDDocument.load(pdf)) {
            return new PDFTextStripper().getText(doc);
        }
    }

    private static int pages(byte[] pdf) throws IOException {
        try (PDDocument doc = PDDocument.load(pdf)) {
            return doc.getNumberOfPages();
        }
    }

    @Test
    void producesAPdf() throws Exception {
        byte[] pdf = PdfExporter.export(SampleResume.basic());

        assertTrue(pdf.length > 1000);
        assertEquals("%PDF", new String(pdf, 0, 4, StandardCharsets.US_ASCII));
    }

    @Test
    void basicResumeFitsOnOnePage() throws Exception {
        assertEquals(1, pages(PdfExporter.export(SampleResume.basic())));
    }

    @Test
    void longResumeRunsOntoMorePages() throws Exception {
        assertTrue(pages(PdfExporter.export(SampleResume.longResume())) >= 2);
    }

    @Test
    void textCanBeExtracted() throws Exception {
        String t = text(PdfExporter.export(SampleResume.basic())).toLowerCase();

        assertTrue(t.contains("anil verma"));
        assertTrue(t.contains("senior software engineer"));
        assertTrue(t.contains("experience"));          // the heading is drawn in capitals by CSS
        assertTrue(t.contains("delivered feature 1"));
        assertTrue(t.contains("anil.verma@example.com"));
    }

    @Test
    void pagesContainNoImages() throws Exception {
        byte[] pdf = PdfExporter.export(SampleResume.longResume());
        try (PDDocument doc = PDDocument.load(pdf)) {
            for (PDPage page : doc.getPages()) {
                PDResources res = page.getResources();
                for (COSName name : res.getXObjectNames()) {
                    assertFalse(res.isImageXObject(name), "page contains an image: " + name.getName());
                }
            }
        }
    }

    @Test
    void accentedLettersSurvive() throws Exception {
        Resume r = SampleResume.basic();
        r.profile.fullName = "José Müller";

        assertTrue(text(PdfExporter.export(r)).contains("José Müller"));
    }

    @Test
    void awkwardTextDoesNotBreakExport() throws Exception {
        Resume r = SampleResume.basic();
        r.profile.fullName = "A\u0000B <&> \"q\" 'a' \uD800";
        r.sections.get(0).entries.get(0).description = "line 1\r\nline 2 <br> & more\n\nline 4";

        assertEquals(1, pages(PdfExporter.export(r)));
    }

    @Test
    void emptyResumeStillExports() throws Exception {
        assertTrue(pages(PdfExporter.export(new Resume())) >= 1);
    }

    @Test
    void everyFontChoiceExports() throws Exception {
        for (String name : Fonts.names()) {
            Resume r = SampleResume.basic();
            r.settings.fontFamily = name;
            assertTrue(pages(PdfExporter.export(r)) >= 1, name);
        }
    }

    @Test
    void fontsAreEmbeddedWhenTheFilesArePresent() throws Exception {
        Fonts.Family inter = Fonts.resolve("Inter");
        assumeTrue(FontLoader.isAvailable(inter), "Inter .ttf files are not in resources/web/fonts");

        byte[] pdf = PdfExporter.export(SampleResume.basic());
        try (PDDocument doc = PDDocument.load(pdf)) {
            int embedded = 0;
            for (PDPage page : doc.getPages()) {
                PDResources res = page.getResources();
                for (COSName name : res.getFontNames()) {
                    PDFont font = res.getFont(name);
                    assertTrue(font.isEmbedded(), "font not embedded: " + font.getName());
                    embedded++;
                }
            }
            assertTrue(embedded > 0);
        }
    }
}