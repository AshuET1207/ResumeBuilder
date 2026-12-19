package com.parichaya.util;

import java.awt.Desktop;
import java.net.URI;

public final class Browser {

    private Browser() {
    }

    public static void open(String url) {
        try {
            if (!java.awt.GraphicsEnvironment.isHeadless()
                    && Desktop.isDesktopSupported()
                    && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(url));
                return;
            }
        } catch (Exception e) {
            System.out.println("Could not open a browser automatically. Open this address manually:");
            System.out.println("  " + url);
        }

    }
}