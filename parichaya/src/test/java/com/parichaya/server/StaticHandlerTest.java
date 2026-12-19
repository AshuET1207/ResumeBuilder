package com.parichaya.server;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StaticHandlerTest {

    private static AppServer server;
    private static final HttpClient client = HttpClient.newHttpClient();

    @BeforeAll
    static void start() throws IOException {
        server = new AppServer(0);
        server.start();
    }

    @AfterAll
    static void stop() {
        server.stop();
    }

    private HttpResponse<String> send(String method, String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.port() + path))
            .method(method, HttpRequest.BodyPublishers.noBody())
            .build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private String contentType(HttpResponse<?> r) {
        return r.headers().firstValue("Content-Type").orElse("");
    }

    @Test
    void rootServesIndexHtml() throws Exception {
        HttpResponse<String> r = send("GET", "/");
        assertEquals(200, r.statusCode());
        assertTrue(contentType(r).startsWith("text/html"));
        assertTrue(r.body().contains("Parichaya"));
    }

    @Test
    void cssAndJsHaveCorrectTypes() throws Exception {
        assertTrue(contentType(send("GET", "/css/app.css")).startsWith("text/css"));
        assertTrue(contentType(send("GET", "/js/main.js")).startsWith("text/javascript"));
    }

    @Test
    void missingFileIs404() throws Exception {
        assertEquals(404, send("GET", "/nope.html").statusCode());
    }

    @Test
    void directoryIs404() throws Exception {
        assertEquals(404, send("GET", "/css").statusCode());
    }

    @Test
    void traversalIsBlocked() throws Exception {
        assertEquals(404, send("GET", "/%2e%2e/pom.xml").statusCode());
        assertEquals(404, send("GET", "/css/%2e%2e/%2e%2e/pom.xml").statusCode());
    }

    @Test
    void unknownApiRouteIsJson404() throws Exception {
        HttpResponse<String> r = send("GET", "/api/unknown");
        assertEquals(404, r.statusCode());
        assertTrue(contentType(r).startsWith("application/json"));
    }

    @Test
    void postToStaticIs405() throws Exception {
        assertEquals(405, send("POST", "/").statusCode());
    }

    @Test
    void headReturnsNoBody() throws Exception {
        HttpResponse<String> r = send("HEAD", "/");
        assertEquals(200, r.statusCode());
        assertEquals("", r.body());
    }

    @Test
    void healthStillWorks() throws Exception {
        HttpResponse<String> r = send("GET", "/api/health");
        assertEquals(200, r.statusCode());
        assertEquals("{\"ok\":true}", r.body());
    }
}