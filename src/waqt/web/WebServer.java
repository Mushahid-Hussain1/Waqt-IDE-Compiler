package waqt.web;

import com.sun.net.httpserver.*;
import waqt.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * The web IDE server: java -jar Waqt.jar --web
 * Uses only the JDK's built-in HTTP server, serves the React app that is packed inside the jar
 * (folder "webui") and a small JSON API. No internet and no library is needed.
 */
public final class WebServer {
    private final HttpServer server; private final ExecutorService pool, compilePool; private final Path webDir; private final int port; private final boolean publicHost;
    private static final class TooLarge extends IOException { TooLarge() { super("request too large"); } }

    public WebServer(int wantedPort, Path webDir) throws IOException { this(wantedPort, webDir, "127.0.0.1"); }

    public WebServer(int wantedPort, Path webDir, String bindHost) throws IOException {
        this.webDir = webDir;
        InetAddress bindAddress = InetAddress.getByName(bindHost);
        publicHost = !bindAddress.isLoopbackAddress();
        HttpServer s = null; int p = wantedPort;
        if (publicHost && wantedPort > 0) {
            s = HttpServer.create(new InetSocketAddress(bindAddress, wantedPort), 0); p = wantedPort;
        } else if (wantedPort > 0) {
            InetAddress lo = InetAddress.getLoopbackAddress();
            for (int q = wantedPort; q < wantedPort + 30 && s == null; q++) { try { s = HttpServer.create(new InetSocketAddress(lo, q), 0); p = q; } catch (BindException e) { /* busy: try the next port */ } }
        }
        if (s == null) { s = HttpServer.create(new InetSocketAddress(bindAddress, 0), 0); p = s.getAddress().getPort(); }
        server = s; port = p;
        // big stacks: the parse tree of a long program is deep
        // two pools: request handlers wait for compiles, so compiles must never need a handler thread (that deadlocked under load)
        pool = Executors.newFixedThreadPool(16, r -> { Thread t = new Thread(null, r, "waqt-web", 8L << 20); t.setDaemon(true); return t; });
        compilePool = Executors.newFixedThreadPool(4, r -> { Thread t = new Thread(null, r, "waqt-compile", 64L << 20); t.setDaemon(true); return t; });
        server.setExecutor(pool);
        server.createContext("/api/", this::api);
        server.createContext("/", this::files);
    }

    public int port() { return port; }
    public void start() { server.start(); }
    public void stop() { server.stop(0); pool.shutdownNow(); compilePool.shutdownNow(); }

    /* ------------------------------ API ------------------------------ */
    private static Map<String, String> query(URI u) {
        Map<String, String> m = new HashMap<>(); String q = u.getRawQuery();
        if (q != null) for (String kv : q.split("&")) { int i = kv.indexOf('='); try { if (i < 0) m.put(URLDecoder.decode(kv, "UTF-8"), ""); else m.put(URLDecoder.decode(kv.substring(0, i), "UTF-8"), URLDecoder.decode(kv.substring(i + 1), "UTF-8")); } catch (Exception e) { /* ignore */ } }
        return m;
    }
    private static boolean on(Map<String, String> q, String k, boolean def) { String v = q.get(k); return v == null ? def : !(v.equals("0") || v.equals("false") || v.equals("off")); }
    private static int num(Map<String, String> q, String k, int def) { try { return Integer.parseInt(q.get(k)); } catch (Exception e) { return def; } }

    private boolean hostOk(HttpExchange ex) {
        String h = ex.getRequestHeaders().getFirst("Host"); if (h == null) return true;
        String host = h.toLowerCase(Locale.ROOT).trim();
        if (!publicHost) {
            host = host.contains(":") && !host.startsWith("[") ? host.substring(0, host.lastIndexOf(':')) : host;
            if (!(host.equals("127.0.0.1") || host.equals("localhost") || host.equals("[::1]"))) return false;
        }
        String o = ex.getRequestHeaders().getFirst("Origin");   // a page from another site must not be able to use this server
        if (o == null) return true;
        try {
            URI origin = new URI(o); String oh = origin.getHost();
            if (oh == null) return false;
            if (!publicHost) return oh.equals("127.0.0.1") || oh.equals("localhost") || oh.equals("[::1]");
            return host.startsWith("[") ? host.startsWith("[" + oh.toLowerCase(Locale.ROOT) + "]") : host.split(":", 2)[0].equals(oh.toLowerCase(Locale.ROOT));
        } catch (Exception e) { return false; }
    }

    private static String body(HttpExchange ex) throws IOException {
        InputStream in = ex.getRequestBody(); ByteArrayOutputStream bo = new ByteArrayOutputStream(); byte[] buf = new byte[8192]; int n, total = 0;
        while ((n = in.read(buf)) > 0) { total += n; if (total > 512 * 1024) throw new TooLarge(); bo.write(buf, 0, n); }
        return bo.toString(StandardCharsets.UTF_8);
    }

    private void send(HttpExchange ex, int code, String ctype, byte[] data) throws IOException {
        Headers h = ex.getResponseHeaders(); h.set("Content-Type", ctype); h.set("Cache-Control", "no-store"); h.set("X-Content-Type-Options", "nosniff");
        ex.sendResponseHeaders(code, data.length == 0 ? -1 : data.length);
        if (data.length > 0) try (OutputStream os = ex.getResponseBody()) { os.write(data); }
        ex.close();
    }
    private void json(HttpExchange ex, int code, Object o) throws IOException { send(ex, code, "application/json; charset=utf-8", Json.of(o).getBytes(StandardCharsets.UTF_8)); }

    private void api(HttpExchange ex) throws IOException {
        try {
            if (!hostOk(ex)) { json(ex, 403, Json.obj("error", "forbidden host")); return; }
            String path = ex.getRequestURI().getPath(); Map<String, String> q = query(ex.getRequestURI());
            String method = ex.getRequestMethod();
            if (method.equals("GET")) {
                switch (path) {
                    case "/api/ping": json(ex, 200, Json.obj("ok", true, "name", "Waqt", "time", System.currentTimeMillis())); return;
                    case "/api/meta": json(ex, 200, Api.meta()); return;
                    case "/api/examples": json(ex, 200, Api.examples()); return;
                    case "/api/tests": json(ex, 200, Api.tests()); return;
                    default: json(ex, 404, Json.obj("error", "unknown endpoint " + path)); return;
                }
            }
            if (!method.equals("POST")) { json(ex, 405, Json.obj("error", "method not allowed")); return; }
            String text;
            try { text = body(ex); }
            catch (TooLarge e) { json(ex, 200, Json.obj("limit", "The program is larger than 64 KB. The browser IDE accepts up to that size (the command-line version has no limit).", "ok", false, "problems", new ArrayList<>(), "warnings", new ArrayList<>())); return; }
            Object result;
            switch (path) {
                case "/api/compile": {
                    WaqtCompiler.Options o = new WaqtCompiler.Options();
                    o.recover = on(q, "recover", true); o.opt.fold = on(q, "fold", true); o.opt.propagate = on(q, "propagate", true); o.opt.dead = on(q, "dead", true); o.opt.duplicate = on(q, "duplicate", true);
                    int ws = num(q, "ws", VM.WIN_START), we = num(q, "we", VM.WIN_END);
                    if (ws < 0 || we > 1440 || ws >= we) { json(ex, 400, Json.obj("error", "the working day must satisfy 0 <= start < end <= 1440 minutes")); return; }
                    o.winStart = ws; o.winEnd = we;
                    final String src = text;
                    Future<Map<String, Object>> f = compilePool.submit(() -> Api.compile(src, o));
                    try { result = f.get(20, TimeUnit.SECONDS); }
                    catch (TimeoutException e) { f.cancel(true); result = Json.obj("limit", "The compiler needed more than 20 seconds for this program, so the IDE stopped waiting.", "ok", false, "problems", new ArrayList<>(), "warnings", new ArrayList<>()); }
                    catch (ExecutionException e) { Throwable c = e.getCause(); result = Json.obj("internalError", String.valueOf(c), "ok", false, "problems", new ArrayList<>(), "warnings", new ArrayList<>()); }
                    break;
                }
                case "/api/grammar/analyze": result = Api.grammarAnalyze(text, q.get("start")); break;
                case "/api/grammar/leftrec": result = Api.grammarTransform(text, q.get("start"), true); break;
                case "/api/grammar/factor": result = Api.grammarTransform(text, q.get("start"), false); break;
                case "/api/grammar/ambiguity": result = Api.grammarAmbiguity(text, q.get("start"), num(q, "len", 9)); break;
                case "/api/grammar/parse": result = Api.grammarParse(text, q.get("start"), q.getOrDefault("input", "")); break;
                default: json(ex, 404, Json.obj("error", "unknown endpoint " + path)); return;
            }
            json(ex, 200, result);
        } catch (OutOfMemoryError e) {
            json(ex, 200, Json.obj("limit", "The program is too large for the browser IDE (out of memory).", "ok", false, "problems", new ArrayList<>(), "warnings", new ArrayList<>()));
        } catch (Throwable e) {
            try { json(ex, 500, Json.obj("internalError", String.valueOf(e), "ok", false, "problems", new ArrayList<>(), "warnings", new ArrayList<>())); } catch (Throwable ignore) { /* connection gone */ }
        }
    }

    /* ------------------------------ static files ------------------------------ */
    private static final Map<String, String> MIME = new HashMap<>();
    static {
        MIME.put("html", "text/html; charset=utf-8"); MIME.put("js", "text/javascript; charset=utf-8"); MIME.put("mjs", "text/javascript; charset=utf-8"); MIME.put("css", "text/css; charset=utf-8");
        MIME.put("json", "application/json; charset=utf-8"); MIME.put("svg", "image/svg+xml"); MIME.put("png", "image/png"); MIME.put("ico", "image/x-icon"); MIME.put("woff2", "font/woff2");
        MIME.put("woff", "font/woff"); MIME.put("ttf", "font/ttf"); MIME.put("map", "application/json"); MIME.put("txt", "text/plain; charset=utf-8");
    }

    private void files(HttpExchange ex) throws IOException {
        try {
            if (!hostOk(ex)) { send(ex, 403, "text/plain", "forbidden".getBytes()); return; }
            if (!ex.getRequestMethod().equals("GET") && !ex.getRequestMethod().equals("HEAD")) { send(ex, 405, "text/plain", "method not allowed".getBytes()); return; }
            String path = ex.getRequestURI().getPath();
            if (path.equals("/") || path.isEmpty()) path = "/index.html";
            if (path.contains("..") || path.contains("\\") || path.contains("\0")) { send(ex, 400, "text/plain", "bad path".getBytes()); return; }
            byte[] data = read(path.substring(1));
            if (data == null && !path.contains(".")) { path = "/index.html"; data = read("index.html"); }   // single-page app fallback
            if (data == null) { send(ex, 404, "text/plain; charset=utf-8", "Not found".getBytes()); return; }
            String ext = path.contains(".") ? path.substring(path.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
            send(ex, 200, MIME.getOrDefault(ext, "application/octet-stream"), data);
        } catch (Throwable e) { try { send(ex, 500, "text/plain", String.valueOf(e).getBytes()); } catch (Throwable ignore) { } }
    }

    private byte[] read(String rel) throws IOException {
        if (webDir != null) {
            Path p = webDir.resolve(rel).normalize();
            if (!p.startsWith(webDir.normalize()) || !Files.isRegularFile(p)) return null;
            return Files.readAllBytes(p);
        }
        try (InputStream in = WebServer.class.getResourceAsStream("/webui/" + rel)) { return in == null ? null : in.readAllBytes(); }
    }

    /* ------------------------------ entry point ------------------------------ */
    public static boolean hasUi() { return WebServer.class.getResource("/webui/index.html") != null; }

    public static void main(String[] args) throws Exception {
        System.setProperty("sun.net.httpserver.maxReqTime", "15");   // a client that stalls in the middle of a request is dropped after 15 s
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8765")); boolean browser = true; Path dir = null; String bindHost = System.getenv().getOrDefault("WAQT_BIND_HOST", "127.0.0.1");
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--port":
                    try { port = Integer.parseInt(args[++i]); if (port < 0 || port > 65535) throw new NumberFormatException(); }
                    catch (RuntimeException e) { System.err.println("--port needs a number between 0 and 65535 (for example --port 8765)"); System.exit(2); }
                    break;
                case "--host": if (i + 1 >= args.length) { System.err.println("--host needs an address (for example 0.0.0.0)"); System.exit(2); } bindHost = args[++i]; break;
                case "--no-browser": browser = false; break;
                case "--web-dir": if (i + 1 >= args.length) { System.err.println("--web-dir needs a folder"); System.exit(2); } dir = Paths.get(args[++i]).toAbsolutePath(); break;
                case "--help": case "-h": System.out.println("java -jar Waqt.jar --web [--port N] [--host address] [--no-browser] [--web-dir folder]"); return;
                default: System.err.println("Unknown option: " + args[i] + "   (try: java -jar Waqt.jar --web [--port N] [--no-browser])"); System.exit(2);
            }
        }
        if (dir == null && !hasUi()) { System.err.println("The web IDE files are not inside this jar. Build them first (see web/README.md) or pass --web-dir <folder>."); System.exit(2); }
        WebServer ws = new WebServer(port, dir, bindHost);
        ws.start();
        String url = "http://127.0.0.1:" + ws.port() + "/";
        System.out.println("Waqt IDE is running at " + url);
        System.out.println("Keep this window open while you use the IDE. Press Ctrl+C to stop.");
        if (browser) open(url);
        Thread.currentThread().join();
    }

    static void open(String url) {
        try {
            if (java.awt.Desktop.isDesktopSupported() && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.BROWSE)) { java.awt.Desktop.getDesktop().browse(new URI(url)); return; }
        } catch (Throwable e) { /* fall through */ }
        try {
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            if (os.contains("win")) new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", url).start();
            else if (os.contains("mac")) new ProcessBuilder("open", url).start();
            else new ProcessBuilder("xdg-open", url).start();
        } catch (Throwable e) { System.out.println("Open this address in your browser: " + url); }
    }
}
