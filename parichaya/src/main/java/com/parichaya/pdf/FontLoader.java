package com.parichaya.pdf;

import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.parichaya.render.Fonts;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Registers the bundled .ttf files with the PDF engine so the text is embedded.
 * The files are read from the classpath, so they work from inside the jar.
 */
public final class FontLoader {

    private static final AtomicBoolean WARNED = new AtomicBoolean();

    private FontLoader() {}

    /** True if both the regular and bold files of this family are on the classpath. */
    public static boolean isAvailable(Fonts.Family family) {
        return exists(family.regularFile()) && exists(family.boldFile());
    }

    /** Names of bundled font files that are not on the classpath. */
    public static List<String> missingFiles() {
        List<String> missing = new ArrayList<>();
        for (Fonts.Family f : Fonts.BUNDLED) {
            if (!exists(f.regularFile())) missing.add(f.regularFile());
            if (!exists(f.boldFile())) missing.add(f.boldFile());
        }
        return missing;
    }

    /**
     * Registers one family (regular 400 and bold 700). A missing file is skipped, and the
     * CSS font stack then falls back to the engine's built-in fonts.
     */
    static void register(PdfRendererBuilder builder, Fonts.Family family) {
        boolean regular = add(builder, family, family.regularFile(), 400);
        boolean bold = add(builder, family, family.boldFile(), 700);

        if (!(regular && bold) && WARNED.compareAndSet(false, true)) {
            System.err.println("Warning: font files for \"" + family.name() + "\" are missing from "
                + Fonts.CLASSPATH_DIR + " - the PDF will use basic built-in fonts instead.");
        }
    }

    private static boolean add(PdfRendererBuilder builder, Fonts.Family family, String file, int weight) {
        String path = Fonts.CLASSPATH_DIR + file;
        if (!exists(file)) return false;
        // subset = true embeds only the glyphs that are used, which keeps the file small.
        builder.useFont(() -> open(path), family.name(), weight, BaseRendererBuilder.FontStyle.NORMAL, true);
        return true;
    }

    private static boolean exists(String file) {
        return FontLoader.class.getClassLoader().getResource(Fonts.CLASSPATH_DIR + file) != null;
    }

    private static InputStream open(String path) {
        InputStream in = FontLoader.class.getClassLoader().getResourceAsStream(path);
        if (in == null) throw new IllegalStateException("Font file disappeared: " + path);
        return in;
    }
}