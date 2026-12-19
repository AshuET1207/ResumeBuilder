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

class ApiHandlerTest {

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

    private HttpResponse<String> send(String method, String path, String body) throws Exception {
        HttpRequest.BodyPublisher publisher = body == null
            ? HttpRequest.BodyPublishers.noBody()
            : HttpRequest.BodyPublishers.ofString(body);
        HttpRequest req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.port() + path))
            .header("Content-Type", "application/json")
            .method(method, publisher)
            .build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void sampleReturnsAResume() throws Exception {
        HttpResponse<String> r = send("GET", "/api/sample", null);

        assertEquals(200, r.statusCode());
        assertTrue(r.body().contains("\"sections\""));
        assertTrue(r.body().contains("\"fullName\""));
    }

    @Test
    void validateReturnsCleanedResume() throws Exception {
        HttpResponse<String> r = send("POST", "/api/validate", "{\"template\":\"MODERN\"}");

        assertEquals(200, r.statusCode());
        assertTrue(r.body().contains("\"template\":\"modern\""));
        assertTrue(r.body().contains("\"version\":1"));
    }

    @Test
    void validateRejectsBadJsonWithValidErrorJson() throws Exception {
        HttpResponse<String> r = send("POST", "/api/validate", "not \"json\"");

        assertEquals(400, r.statusCode());
        assertTrue(r.body().startsWith("{\"error\":"));
    }

    @Test
    void validateRejectsGet() throws Exception {
        assertEquals(405, send("GET", "/api/validate", null).statusCode());
    }

    @Test
    void sampleRejectsPost() throws Exception {
        assertEquals(405, send("POST", "/api/sample", "{}").statusCode());
    }

    @Test
    void renderReturnsHtml() throws Exception {
        HttpResponse<String> r = send("POST", "/api/render", "{\"profile\":{\"fullName\":\"Test Person\"}}");

        assertEquals(200, r.statusCode());
        assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("text/html"));
        assertTrue(r.body().contains("Test Person"));
    }

    @Test
    void renderRejectsBadJson() throws Exception {
        assertEquals(400, send("POST", "/api/render", "nope").statusCode());
    }

    @Test
    void renderRejectsGet() throws Exception {
        assertEquals(405, send("GET", "/api/render", null).statusCode());
    }

    @Test
    void templatesListsTemplatesAndFonts() throws Exception {
        HttpResponse<String> r = send("GET", "/api/templates", null);

        assertEquals(200, r.statusCode());
        assertTrue(r.body().contains("\"classic\""));
        assertTrue(r.body().contains("\"fonts\""));
        assertTrue(r.body().contains("\"Inter\""));
    }

    private HttpResponse<byte[]> sendForBytes(String method, String path, String body) throws Exception {
        HttpRequest.BodyPublisher publisher = body == null
            ? HttpRequest.BodyPublishers.noBody()
            : HttpRequest.BodyPublishers.ofString(body);
        HttpRequest req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.port() + path))
            .header("Content-Type", "application/json")
            .method(method, publisher)
            .build();
        return client.send(req, HttpResponse.BodyHandlers.ofByteArray());
    }

    @Test
    void pdfReturnsAPdfDownload() throws Exception {
        HttpResponse<byte[]> r = sendForBytes("POST", "/api/pdf", "{\"profile\":{\"fullName\":\"Test Person\"}}");

        assertEquals(200, r.statusCode());
        assertEquals("application/pdf", r.headers().firstValue("Content-Type").orElse(""));
        assertTrue(r.headers().firstValue("Content-Disposition").orElse("").contains("Test-Person-Resume.pdf"));
        assertEquals("%PDF", new String(r.body(), 0, 4, java.nio.charset.StandardCharsets.US_ASCII));
    }

    @Test
    void pdfRejectsBadJson() throws Exception {
        assertEquals(400, send("POST", "/api/pdf", "nope").statusCode());
    }

    @Test
    void pdfRejectsGet() throws Exception {
        assertEquals(405, send("GET", "/api/pdf", null).statusCode());
    }

    @Test
    void pdfFileNameIsSafeAscii() {
        com.parichaya.model.Resume r = new com.parichaya.model.Resume();
        r.profile.fullName = "  Anil  K. Verma / \"x\"\r\n";
        assertEquals("Anil-K-Verma-x-Resume.pdf", ApiHandler.pdfFileName(r));

        r.profile.fullName = "अनिल";
        assertEquals("resume.pdf", ApiHandler.pdfFileName(r));

        r.profile.fullName = "";
        assertEquals("resume.pdf", ApiHandler.pdfFileName(r));
    }
}