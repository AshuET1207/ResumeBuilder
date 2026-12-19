```
i need to build a resume builder that runs on local server and opens ui in browser, sever ui interaction is done by loopback api only, no internet needed, 
Requirements:

* A form with a live A4 preview. 
* 3 templates that look truly different. 
* Drag sections into a new order. 
* Export as PDF. 
* Save your data as a file and load it back.
* A long resume breaks cleanly across 2 pages
* The text in the PDF can be selected and copied.
* Loading the saved file restores everything.
* It works with Wi-Fi off.

first list the dependencies needed for this to build in java and html+css+js
```


# Dependencies

## Java (backend)

| Need | Dependency | Notes |
|---|---|---|
| Runtime | **JDK 17+** (21 recommended) | Use a JDK, not just a JRE, to build. |
| Build | **Maven** or **Gradle** | Use the Maven Shade plugin or Gradle `shadowJar` to produce one runnable jar. |
| Local HTTP server | **`com.sun.net.httpserver`** (built into the JDK) | Zero dependencies. Bind to `127.0.0.1` only, so it's loopback-only. |
| Open the browser | **`java.awt.Desktop.browse()`** (built into the JDK) | Falls back to printing the URL if headless. |
| JSON (API and save file) | **Gson** (single small jar) or **Jackson** | Either works; Gson is lighter. |
| HTML to PDF | **OpenHTMLToPDF** (`openhtmltopdf-core` and `openhtmltopdf-pdfbox`) | Gives real vector text, selectable and copyable, with embedded fonts and CSS `@page` and page-break support. |
| PDF engine | **Apache PDFBox**, plus `fontbox` and `xmpbox` | Pulled in transitively by OpenHTMLToPDF. Let it choose the compatible version. |
| HTML cleanup | **jsoup** (optional) | Converts HTML to the well-formed XHTML that OpenHTMLToPDF requires. |
| Logging | **slf4j-simple** (optional) | Silences or controls the logging noise. |
| Tests (optional) | **JUnit 5** | PDFBox's `PDFTextStripper` can verify the exported text is extractable and the page count is right. |

## HTML + CSS + JS (frontend)

No framework, no CDN, no npm. Everything is vanilla and served from the jar.

| Need | Dependency |
|---|---|
| Form, live preview, templates | Plain HTML, CSS and ES modules |
| Drag to reorder sections | Native **HTML5 Drag and Drop API**. SortableJS is an optional alternative, but it must be vendored locally (copied into the project), not loaded from a CDN. |
| Save and load data | Native `Blob`, `URL.createObjectURL`, `FileReader` and `fetch` to `127.0.0.1`, using a `.json` file |
| Fonts | **Bundled `.ttf` files** (for example Inter, Lora, Roboto, all OFL-licensed), loaded via local `@font-face`. The same files are registered with OpenHTMLToPDF so the preview and PDF match, and no Google Fonts are used. |
| Icons | Inline SVG only |

## Things to avoid, because they break your requirements
- **jsPDF + html2canvas and `html2pdf.js`** rasterize the page into an image, so the text isn't selectable.
- **CDN links** for fonts or libraries fail with Wi-Fi off.
- **Headless Chrome or wkhtmltopdf** need an external install.

## One design constraint to know about
OpenHTMLToPDF supports roughly CSS 2.1 plus a few extras. It does **not** support Flexbox or Grid. To make the live preview and the PDF look identical, and to get clean 2-page breaks, the three templates should use tables, floats, and plain block layout with `page-break-inside: avoid` on entries. The preview itself can use the exact same HTML and CSS that the server renders.

## Optional fallback
Browser print (`window.print()` with `@media print`) needs no dependency and also gives selectable text. It's less controlled, since it goes through the print dialog, so I'd keep it only as a backup.

Want me to go ahead and build it with this stack (JDK built-in server, Gson, OpenHTMLToPDF, vanilla JS), or would you prefer to swap anything first?


```
suggest a simple directory structure in different layers
```

Here's a layout for `com.parichaya`, split into layers so each piece has one job.

```
parichaya/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/parichaya/
    │   │   ├── Main.java                  # entry point: start server, open browser
    │   │   │
    │   │   ├── server/                    # HTTP layer (loopback only)
    │   │   │   ├── AppServer.java         # creates HttpServer on 127.0.0.1, registers routes
    │   │   │   ├── StaticHandler.java     # serves /web files from the jar
    │   │   │   ├── ApiHandler.java        # /api/render, /api/pdf, /api/templates
    │   │   │   └── Http.java              # small helpers: send JSON, read body, errors
    │   │   │
    │   │   ├── model/                     # data layer (plain objects, saved as JSON)
    │   │   │   ├── Resume.java            # profile, section order, template id, settings
    │   │   │   ├── Section.java           # id, type, title, entries
    │   │   │   └── Entry.java             # one job/school/project/skill group
    │   │   │
    │   │   ├── render/                    # HTML generation, shared by preview and PDF
    │   │   │   ├── ResumeRenderer.java    # Resume -> HTML string
    │   │   │   ├── TemplateRegistry.java  # id -> template (classic, modern, compact)
    │   │   │   └── HtmlEscaper.java       # escape all user text
    │   │   │
    │   │   ├── pdf/                       # PDF layer
    │   │   │   ├── PdfExporter.java       # HTML -> PDF bytes via OpenHTMLToPDF
    │   │   │   └── FontLoader.java        # registers bundled .ttf files
    │   │   │
    │   │   └── util/
    │   │       ├── Json.java              # shared Gson instance
    │   │       └── Browser.java           # Desktop.browse with headless fallback
    │   │
    │   └── resources/
    │       ├── web/                       # frontend, served at /
    │       │   ├── index.html
    │       │   ├── css/
    │       │   │   ├── app.css            # editor UI (form, toolbar, layout)
    │       │   │   └── preview.css        # A4 page frame and zoom
    │       │   └── js/
    │       │       ├── main.js            # boot, wires modules together
    │       │       ├── state.js           # single source of truth for resume data
    │       │       ├── form.js            # builds and reads the form
    │       │       ├── preview.js         # debounced call to /api/render
    │       │       ├── dragdrop.js        # section reordering
    │       │       ├── storage.js         # save/load .json file
    │       │       └── api.js             # fetch wrapper for the loopback API
    │       │
    │       ├── templates/                 # resume templates (shared by preview and PDF)
    │       │   ├── classic/template.css
    │       │   ├── modern/template.css
    │       │   └── compact/template.css
    │       │
    │       └── fonts/                     # bundled .ttf files (OFL)
    │           ├── Inter-Regular.ttf
    │           ├── Inter-Bold.ttf
    │           ├── Lora-Regular.ttf
    │           └── ...
    │
    └── test/java/com/parichaya/
        ├── pdf/PdfExporterTest.java       # text extractable, 2-page break
        ├── render/ResumeRendererTest.java
        └── model/SaveLoadTest.java        # round trip restores everything
```

**How the layers connect**

- **Frontend** holds state in `state.js`, sends it to `POST /api/render` for the live preview, and to `POST /api/pdf` for export.
- **`server`** only handles requests and responses. It calls into `render` and `pdf` and has no layout logic.
- **`render`** is the single place that turns a `Resume` into HTML. The preview and the PDF both use it, so they can't drift apart. Templates are only CSS files plus a small amount of structure in the renderer.
- **`pdf`** takes that HTML and produces the PDF. It knows nothing about HTTP.
- **`model`** is just data. The save file is simply this model serialized to JSON, which is why loading it restores everything.

**Why it's shaped this way**

- Keeping `render` separate means the preview and PDF match, and you can test each layer on its own.
- Templates and fonts live under `resources`, so the shade plugin packs them into the jar and everything works offline.
- Save and load happen in the browser (`Blob` and `FileReader`), so the server needs no file-handling endpoints.

Want me to start with the backend (`Main`, `server`, `model`) or the frontend?

```
now first plan different stages of backend development
```

Each stage ends with something you can run and check before moving on.

**Stage 1: Skeleton and server**
- **Build:** `Main`, `AppServer`, `Http` helpers, `Browser`.
- **Details:** Bind `HttpServer` to `127.0.0.1` on a free port (try 8080, fall back to port 0). Add `GET /api/health`, then open the browser at the chosen URL.
- **Done when:** `java -jar target/parichaya.jar` starts, the browser opens, and `/api/health` returns `{"ok":true}`. Confirm it's unreachable from another device by checking the bind address.

**Stage 2: Static file serving**
- **Build:** `StaticHandler`.
- **Details:** Serve `resources/web/` from the classpath with correct MIME types (html, css, js, ttf, svg). Map `/` to `index.html`. Block path traversal (`..`).
- **Done when:** A placeholder `index.html` loads from the jar, not just from the IDE.

**Stage 3: Data model and JSON**
- **Build:** `Resume`, `Section`, `Entry`, `Json`.
- **Details:** Include a `version` field in the model so future save files can still load. Section order is a list, so reordering is just list order. Use Gson with lenient defaults for missing fields.
- **Done when:** A unit test serializes a full resume and reads it back as an equal object.

**Stage 4: Rendering**
- **Build:** `HtmlEscaper`, `ResumeRenderer`, `TemplateRegistry`.
- **Details:** Convert `Resume` to a complete HTML document and escape all user text. Write the first template (classic) using only layout the PDF engine supports: block, tables, floats. No flexbox or grid. Add `POST /api/render` and `GET /api/templates`.
- **Done when:** Posting sample JSON returns HTML that looks right when opened in a browser.

**Stage 5: PDF export**
- **Build:** `FontLoader`, `PdfExporter`, `POST /api/pdf`.
- **Details:** Run the renderer's HTML through jsoup to get XHTML, register the bundled fonts, and render with OpenHTMLToPDF at A4. Return `application/pdf` with a download filename.
- **Done when:** The PDF opens, text is selectable, and the fonts match the browser preview.

**Stage 6: Page breaking**
- **Build:** CSS rules in the templates, plus a test.
- **Details:** Use `@page { size: A4; margin: ... }`, `page-break-inside: avoid` on entries, and `page-break-after: avoid` on section headings so a heading never sits alone at the bottom of a page. Test with a deliberately long resume.
- **Done when:** A long resume splits cleanly into 2 pages with no cut-off entries or orphaned headings.

**Stage 7: Remaining templates**
- **Build:** `modern` and `compact` templates.
- **Details:** Make them structurally different, not just recolored. For example: single column, a two-column sidebar built with a table, and a dense layout. Re-run the page-break tests on each.
- **Done when:** All three look clearly different and all pass the same page-break and text-extraction tests.

**Stage 8: Hardening and tests**
- **Build:** `PdfExporterTest`, `ResumeRendererTest`, `SaveLoadTest`.
- **Details:**
  - Use PDFBox `PDFTextStripper` to assert the text is extractable and the page count is correct.
  - Add a request size limit.
  - Return clear errors for bad JSON.
  - Handle empty sections and very long text.
  - Accept only requests whose `Host` header is `127.0.0.1` or `localhost`.
  - Handle clean shutdown.
- **Done when:** `mvn test` passes, and the app works with Wi-Fi off.

**Suggested order:** do 1 to 5 first to get the thin end-to-end path working, then 6 to 8. Building one template early (stage 4) lets you test PDF and page breaks before investing in the other two.

One decision affects stages 5 and 6: the save and load of the file happens in the browser, so the backend has no endpoints for it. The one exception is if you'd rather have the server write files to a folder on disk, in which case add `GET` and `POST /api/files` to stage 3.

Shall I start with Stage 1?