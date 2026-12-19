package com.parichaya;

import com.parichaya.pdf.FontLoader;
import com.parichaya.server.AppServer;
import com.parichaya.util.Browser;

import java.io.IOException;
import java.util.List;

public class App {

    public static void main(String[] args) throws IOException {
        boolean openBrowser = true;
        int preferredPort = 8080;

        for (String arg : args) {
            if (arg.equals("--no-browser")) {
                openBrowser = false;
            } else if (arg.startsWith("--port=")) {
                preferredPort = Integer.parseInt(arg.substring("--port=".length()));
            }
        }

        AppServer server = new AppServer(preferredPort);
        server.start();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.stop();
            System.out.println("Parichaya stopped.");
        }, "shutdown"));

        List<String> missingFonts = FontLoader.missingFiles();
        if (!missingFonts.isEmpty()) {
            System.err.println("Warning: font files not found: " + String.join(", ", missingFonts));
            System.err.println("PDF export will use basic built-in fonts. See web/fonts/README.txt in the resources folder.");
        }

        System.out.println("Parichaya running at " + server.url());
        System.out.println("Press Ctrl+C to stop.");

        if (openBrowser) {
            Browser.open(server.url());
        }
    }
}