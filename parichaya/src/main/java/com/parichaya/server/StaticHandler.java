package com.parichaya.server;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;
import java.util.Map;

/** Serves files from the classpath folder (e.g. "web") so they work from inside the jar. */
public class StaticHandler implements HttpHandler {

    private static final Map<String, String> TYPES = Map.ofEntries(
        Map.entry("html", "text/html; charset=utf-8"),
        Map.entry("css", "text/css; charset=utf-8"),
        Map.entry("js", "text/javascript; charset=utf-8"),
        Map.entry("mjs", "text/javascript; charset=utf-8"),
        Map.entry("json", "application/json; charset=utf-8"),
        Map.entry("txt", "text/plain; charset=utf-8"),
        Map.entry("svg", "image/svg+xml"),
        Map.entry("png", "image/png"),
        Map.entry("jpg", "image/jpeg"),
        Map.entry("jpeg", "image/jpeg"),
        Map.entry("ico", "image/x-icon"),
        Map.entry("woff2", "font/woff2"),
        Map.entry("woff", "font/woff"),
        Map.entry("ttf", "font/ttf")
    );

    private final String root;

    public StaticHandler(String root) {
        this.root = root;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();
        boolean head = method.equalsIgnoreCase("HEAD");
        if (!head && !method.equalsIgnoreCase("GET")) {
            ex.getResponseHeaders().set("Allow", "GET, HEAD");
            Http.error(ex, 405, "Method not allowed");
            return;
        }

        String path = ex.getRequestURI().getPath();
        if (path != null && path.startsWith("/api/")) {
            Http.error(ex, 404, "Unknown API route");
            return;
        }

        String resource = resolve(path);
        byte[] data = resource == null ? null : load(resource);
        if (data == null) {
            Http.error(ex, 404, "Not found");
            return;
        }

        ex.getResponseHeaders().set("Content-Type", mimeType(resource));
        ex.getResponseHeaders().set("Cache-Control", "no-cache");
        ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");

        if (head) {
            ex.getResponseHeaders().set("Content-Length", String.valueOf(data.length));
            ex.sendResponseHeaders(200, -1);
            ex.close();
            return;
        }
        ex.sendResponseHeaders(200, data.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(data);
        }
    }

    /** Maps a URL path to a classpath resource name, or null if the path is not allowed. */
    private String resolve(String path) {
        if (path == null || !path.startsWith("/")) return null;
        if (path.endsWith("/")) path = path + "index.html";

        // Block traversal and odd characters (path is already URL-decoded here).
        if (path.contains("..") || path.contains("\\") || path.contains("\0") || path.contains("//")) {
            return null;
        }

        String name = path.substring(1);
        String last = name.substring(name.lastIndexOf('/') + 1);
        // Only files with an extension; this also keeps directory listings out.
        if (!last.contains(".") || last.startsWith(".")) return null;

        return root + "/" + name;
    }

    private byte[] load(String resource) throws IOException {
        try (InputStream in = StaticHandler.class.getClassLoader().getResourceAsStream(resource)) {
            return in == null ? null : in.readAllBytes();
        }
    }

    private String mimeType(String resource) {
        int dot = resource.lastIndexOf('.');
        String ext = dot < 0 ? "" : resource.substring(dot + 1).toLowerCase(Locale.ROOT);
        return TYPES.getOrDefault(ext, "application/octet-stream");
    }
}