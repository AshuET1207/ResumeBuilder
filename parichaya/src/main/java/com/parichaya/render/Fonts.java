package com.parichaya.render;

import java.util.List;
import java.util.Locale;

/**
 * The bundled font families. The .ttf files live in resources/web/fonts, so the browser
 * can load them from /fonts/... and the PDF code can read the very same files.
 */
public final class Fonts {

    public record Family(String name, String regularFile, String boldFile, boolean serif) {}

    public static final List<Family> BUNDLED = List.of(
        new Family("Inter", "Inter-Regular.ttf", "Inter-Bold.ttf", false),
        new Family("Lora", "Lora-Regular.ttf", "Lora-Bold.ttf", true),
        new Family("Roboto", "Roboto-Regular.ttf", "Roboto-Bold.ttf", false)
    );

    public static final String CLASSPATH_DIR = "web/fonts/";

    private Fonts() {}

    public static List<String> names() {
        return BUNDLED.stream().map(Family::name).toList();
    }

    /** Finds a bundled family by name (case-insensitive); unknown names give the default (Inter). */
    public static Family resolve(String name) {
        if (name != null) {
            for (Family f : BUNDLED) {
                if (f.name().equalsIgnoreCase(name.trim())) return f;
            }
        }
        return BUNDLED.get(0);
    }

    /** CSS font-family value with a sensible fallback. */
    public static String stack(Family f) {
        return "\"" + f.name() + "\", " + (f.serif() ? "Georgia, \"Times New Roman\", serif" : "Arial, Helvetica, sans-serif");
    }

    /** @font-face rules for the browser preview. The PDF code registers the files directly instead. */
    public static String fontFaces(Family f) {
        return face(f.name(), f.regularFile(), "normal") + face(f.name(), f.boldFile(), "bold");
    }

    private static String face(String family, String file, String weight) {
        return "@font-face { font-family: \"" + family + "\"; src: url(\"/fonts/" + file
            + "\") format(\"truetype\"); font-weight: " + weight.toLowerCase(Locale.ROOT) + "; }\n";
    }
}