package com.parichaya.server;

import com.sun.net.httpserver.Filter;
import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.BindException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Loopback-only HTTP server. Never binds to a public network interface. */
public class AppServer {

    private static final Set<String> ALLOWED_HOSTS = Set.of("127.0.0.1", "localhost", "[::1]");

    private final int preferredPort;
    private HttpServer server;
    private ExecutorService executor;

    public AppServer(int preferredPort) {
        this.preferredPort = preferredPort;
    }

    public void start() throws IOException {
        InetAddress loopback = InetAddress.getByName("127.0.0.1");

        try {
            server = HttpServer.create(new InetSocketAddress(loopback, preferredPort), 0);
        } catch (BindException e) {
            // Preferred port is busy: let the OS pick a free one.
            server = HttpServer.create(new InetSocketAddress(loopback, 0), 0);
        }

        executor = Executors.newVirtualThreadPerTaskExecutor();
        server.setExecutor(executor);

        registerRoutes();
        server.start();
    }

    private void registerRoutes() {
        // GET /api/health
        addContext("/api/health", ex -> {
            if (!Http.requireMethod(ex, "GET")) return;
            Http.json(ex, 200, "{\"ok\":true}");
        });

        // JSON API
        addContext("/api/sample", ApiHandler::sample);
        addContext("/api/templates", ApiHandler::templates);
        addContext("/api/validate", ApiHandler::validate);
        addContext("/api/render", ApiHandler::render);
        addContext("/api/pdf", ApiHandler::pdf);

        // Everything else: frontend files from resources/web
        addContext("/", new StaticHandler("web"));
    }

    private void addContext(String path, com.sun.net.httpserver.HttpHandler handler) {
        HttpContext ctx = server.createContext(path, ex -> {
            try {
                handler.handle(ex);
            } catch (Exception e) {
                e.printStackTrace();
                try {
                    Http.error(ex, 500, "Internal server error");
                } catch (IOException ignored) {
                    ex.close();
                }
            }
        });
        ctx.getFilters().add(hostCheck());
    }

    /** Rejects requests whose Host header isn't loopback (guards against DNS rebinding). */
    private static Filter hostCheck() {
        return new Filter() {
            @Override
            public void doFilter(com.sun.net.httpserver.HttpExchange ex, Chain chain) throws IOException {
                String host = ex.getRequestHeaders().getFirst("Host");
                if (host == null || !ALLOWED_HOSTS.contains(stripPort(host))) {
                    Http.error(ex, 403, "Forbidden");
                    return;
                }
                chain.doFilter(ex);
            }

            @Override
            public String description() {
                return "Allows loopback Host headers only";
            }
        };
    }

    private static String stripPort(String host) {
        if (host.startsWith("[")) {
            int end = host.indexOf(']');
            return end > 0 ? host.substring(0, end + 1) : host;
        }
        int colon = host.lastIndexOf(':');
        return colon > 0 ? host.substring(0, colon) : host;
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public String url() {
        return "http://127.0.0.1:" + port() + "/";
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
        if (executor != null) {
            executor.shutdownNow();
        }
    }
}