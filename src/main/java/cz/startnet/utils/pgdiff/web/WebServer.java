package cz.startnet.utils.pgdiff.web;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import cz.startnet.utils.pgdiff.PgDiff;
import cz.startnet.utils.pgdiff.PgDiffArguments;
import cz.startnet.utils.pgdiff.PgDiffUtils;

/**
 * Embedded HTTP server providing a web UI for apgdiff. Start with: java -jar apgdiff.jar --web-server [--port 8080]
 */
public class WebServer {

    private final int port;

    public WebServer(final int port) {
        this.port = port;
    }

    public void start() throws IOException {
        final HttpServer server = HttpServer.create(new InetSocketAddress(this.port), 0);
        server.createContext("/", new UiHandler());
        server.createContext("/api/diff", new DiffHandler());
        server.setExecutor(null);
        server.start();
        System.err.println("apgdiff web server started at http://localhost:" + this.port + "/");
        System.err.println("Press Ctrl+C to stop.");
        try {
            Thread.currentThread().join();
        } catch (final InterruptedException ex) {
            server.stop(0);
        }
    }

    // -------------------------------------------------------------------------
    // Serve the single-page HTML UI loaded from the bundled resource
    // -------------------------------------------------------------------------
    private static class UiHandler implements HttpHandler {

        private static final byte[] HTML_BYTES = loadUi();

        private static byte[] loadUi() {
            try (InputStream is = WebServer.class.getResourceAsStream(
                    "/cz/startnet/utils/pgdiff/web/ui.html")) {
                if (is == null) {
                    throw new IllegalStateException("ui.html resource not found in JAR");
                }
                final ByteArrayOutputStream buf = new ByteArrayOutputStream();
                final byte[] chunk = new byte[4096];
                int read;
                while ((read = is.read(chunk)) != -1) {
                    buf.write(chunk, 0, read);
                }
                return buf.toByteArray();
            } catch (final IOException ex) {
                throw new IllegalStateException("Failed to load ui.html: " + ex.getMessage(), ex);
            }
        }

        @Override
        public void handle(final HttpExchange exchange) throws IOException {
            if (!"GET".equals(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            exchange.sendResponseHeaders(200, HTML_BYTES.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(HTML_BYTES);
            }
        }
    }

    // -------------------------------------------------------------------------
    // Handle POST /api/diff  { prod: "...", local: "...", options... }
    // -------------------------------------------------------------------------
    private static class DiffHandler implements HttpHandler {

        @Override
        public void handle(final HttpExchange exchange) throws IOException {
            exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "POST, OPTIONS");
            exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");

            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if (!"POST".equals(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }

            try {
                final String body = readBody(exchange.getRequestBody());
                final String prod = extractJsonString(body, "prod");
                final String local = extractJsonString(body, "local");

                if (prod == null || local == null) {
                    sendError(exchange, 400, "Missing 'prod' or 'local' fields in request body.");
                    return;
                }

                final boolean addTransaction = extractJsonBoolean(body, "addTransaction");
                final boolean addDefaults = extractJsonBoolean(body, "addDefaults");
                final boolean ignoreSchemaCreation = extractJsonBoolean(body, "ignoreSchemaCreation");
                final boolean ignoreFuncWs = extractJsonBoolean(body, "ignoreFunctionWhitespace");
                final boolean ignoreStartWith = extractJsonBoolean(body, "ignoreStartWith");
                final boolean dropIfExists = extractJsonBoolean(body, "dropIfExists");

                final PgDiffArguments args = new PgDiffArguments();
                args.setAddTransaction(addTransaction);
                args.setAddDefaults(addDefaults);
                args.setIgnoreSchemaCreation(ignoreSchemaCreation);
                args.setIgnoreFunctionWhitespace(ignoreFuncWs);
                args.setIgnoreStartWith(ignoreStartWith);

                final StringWriter sw = new StringWriter();
                final PrintWriter pw = new PrintWriter(sw);

                try {
                    if (dropIfExists) {
                        PgDiffUtils.setUseExists(true);
                    }
                    try (InputStream oldIs = toStream(prod); InputStream newIs = toStream(local)) {
                        PgDiff.createDiff(pw, args, oldIs, newIs);
                    }
                } finally {
                    PgDiffUtils.setUseExists(false);
                }
                pw.flush();

                final String diff = sw.toString();
                final byte[] responseBytes = diff.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
                exchange.sendResponseHeaders(200, responseBytes.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(responseBytes);
                }

            } catch (final Exception ex) {
                sendError(exchange, 500, "Error generating diff: " + ex.getMessage());
            }
        }

        private static InputStream toStream(final String text) {
            return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
        }

        private static String readBody(final InputStream is) throws IOException {
            final ByteArrayOutputStream buf = new ByteArrayOutputStream();
            final byte[] chunk = new byte[4096];
            int read;
            while ((read = is.read(chunk)) != -1) {
                buf.write(chunk, 0, read);
            }
            return buf.toString("UTF-8");
        }

        private static void sendError(final HttpExchange exchange, final int code, final String message) throws IOException {
            final byte[] body = message.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
            exchange.sendResponseHeaders(code, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        }

        /** Extract a JSON string value for a given key, handling common escape sequences. */
        static String extractJsonString(final String json, final String key) {
            final String searchKey = "\"" + key + "\"";
            int keyIndex = json.indexOf(searchKey);
            if (keyIndex == -1) {
                return null;
            }

            int colonIndex = json.indexOf(':', keyIndex + searchKey.length());
            if (colonIndex == -1) {
                return null;
            }

            int valueStart = colonIndex + 1;
            while (valueStart < json.length() && Character.isWhitespace(json.charAt(valueStart))) {
                valueStart++;
            }
            if (valueStart >= json.length() || json.charAt(valueStart) != '"') {
                return null;
            }

            final StringBuilder sb = new StringBuilder();
            int i = valueStart + 1;
            while (i < json.length()) {
                final char c = json.charAt(i);
                if (c == '"') {
                    break;
                }
                if (c == '\\') {
                    i++;
                    if (i < json.length()) {
                        final char esc = json.charAt(i);
                        switch (esc) {
                            case '"':  sb.append('"');  break;
                            case '\\': sb.append('\\'); break;
                            case '/':  sb.append('/');  break;
                            case 'n':  sb.append('\n'); break;
                            case 'r':  sb.append('\r'); break;
                            case 't':  sb.append('\t'); break;
                            case 'b':  sb.append('\b'); break;
                            case 'f':  sb.append('\f'); break;
                            case 'u':
                                if (i + 4 < json.length()) {
                                    final String hex = json.substring(i + 1, i + 5);
                                    try {
                                        sb.append((char) Integer.parseInt(hex, 16));
                                        i += 4;
                                    } catch (final NumberFormatException ex) {
                                        sb.append('\\').append('u');
                                    }
                                } else {
                                    sb.append('\\').append('u');
                                }
                                break;
                            default:
                                sb.append('\\').append(esc);
                                break;
                        }
                    }
                } else {
                    sb.append(c);
                }
                i++;
            }
            return sb.toString();
        }

        /** Extract a JSON boolean value for a given key. */
        static boolean extractJsonBoolean(final String json, final String key) {
            final String searchKey = "\"" + key + "\"";
            int keyIndex = json.indexOf(searchKey);
            if (keyIndex == -1) {
                return false;
            }

            int colonIndex = json.indexOf(':', keyIndex + searchKey.length());
            if (colonIndex == -1) {
                return false;
            }

            int valueStart = colonIndex + 1;
            while (valueStart < json.length() && Character.isWhitespace(json.charAt(valueStart))) {
                valueStart++;
            }
            return json.startsWith("true", valueStart);
        }
    }
}
