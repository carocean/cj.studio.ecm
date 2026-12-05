package cj.studio.ecm.llm;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;

public final class ModelProtocolCheck {
    private static final String AI = "{\"choices\":[{\"finish_reason\":\"stop\","
            + "\"message\":{\"role\":\"assistant\",\"content\":\"candidate\"}}]}";
    private static final String CLAUDE = "{\"role\":\"assistant\",\"stop_reason\":\"end_turn\","
            + "\"content\":[{\"type\":\"text\",\"text\":\"can\"},{\"type\":\"text\",\"text\":\"didate\"}]}";
    private static final String INPUT = "Source: \"quotation\"\nline";

    public static void main(String[] args) throws IOException {
        proveProtocol(HttpModelProvider.Protocol.OPENAI);
        proveProtocol(HttpModelProvider.Protocol.CLAUDE);
        reject(HttpModelProvider.Protocol.OPENAI, AI.replace("\"stop\"", "\"length\""));
        reject(HttpModelProvider.Protocol.OPENAI, AI.replace("\"content\"", "\"refusal\""));
        reject(HttpModelProvider.Protocol.CLAUDE, CLAUDE.replace("\"end_turn\"", "\"max_tokens\""));
        reject(HttpModelProvider.Protocol.CLAUDE, CLAUDE.replace("\"type\":\"text\"", "\"type\":\"tool_use\""));
        reject(HttpModelProvider.Protocol.CLAUDE, "{unquoted:true}");
        AtomicInteger attempted = new AtomicInteger();
        HttpModelProvider invalidKey = new HttpModelProvider(HttpModelProvider.Protocol.CLAUDE,
                () -> "bad\r\nkey", 64, (url, headers, body) -> { attempted.incrementAndGet(); return CLAUDE; });
        fails(() -> invalidKey.complete("fixture", "test", INPUT));
        require(attempted.get() == 0, "invalid key must never reach transport");
        System.out.println("Two ECM model protocol contracts passed (offline transport fixtures)");
        if (args.length == 1 && "--loopback".equals(args[0])) {
            proveLocalHttp();
            System.out.println("ECM loopback HTTP POST, no redirects and response size checks passed");
        }
    }

    private static void proveProtocol(HttpModelProvider.Protocol protocol) throws IOException {
        boolean ai = protocol == HttpModelProvider.Protocol.OPENAI;
        URI expected = URI.create(ai ? "https://api.openai.com/v1/chat/completions"
                                     : "https://api.anthropic.com/v1/messages");
        HttpModelProvider provider = new HttpModelProvider(protocol, () -> "fixture-key", 64,
                (endpoint, headers, bytes) -> {
                    require(endpoint.equals(expected), "fixed endpoint");
                    require(ai ? "Bearer fixture-key".equals(headers.get("Authorization"))
                                 && !headers.containsKey("x-api-key")
                               : "fixture-key".equals(headers.get("x-api-key"))
                                 && "2023-06-01".equals(headers.get("anthropic-version"))
                                 && !headers.containsKey("Authorization"), "auth header format");
                    JsonObject body = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8))
                            .getAsJsonObject();
                    require("fixture".equals(body.get("model").getAsString()), "explicit model");
                    require(!body.get("stream").getAsBoolean(), "non-streaming");
                    require(ai ? body.has("store") && !body.get("store").getAsBoolean()
                               : !body.has("store"), "OpenAI stored completion disabled");
                    String limit = ai ? "max_completion_tokens" : "max_tokens";
                    require(body.get(limit).getAsInt() == 64, "token cap");
                    int index = ai ? 1 : 0;
                    require(body.getAsJsonArray("messages").size() == index + 1, "message count");
                    JsonObject user = body.getAsJsonArray("messages").get(index).getAsJsonObject();
                    require("user".equals(user.get("role").getAsString())
                            && INPUT.equals(user.get("content").getAsString()), "source round trip");
                    String system = ai
                            ? body.getAsJsonArray("messages").get(0).getAsJsonObject().get("content").getAsString()
                            : body.get("system").getAsString();
                    require("keep it simple".equals(system), "instruction separation");
                    return ai ? AI : CLAUDE;
                });
        require("candidate".equals(provider.complete("fixture", "keep it simple", INPUT)), "text extraction");
    }

    private static void reject(HttpModelProvider.Protocol protocol, String response) throws IOException {
        HttpModelProvider provider = new HttpModelProvider(protocol, () -> "fixture-key", 64,
                (endpoint, headers, body) -> response);
        fails(() -> provider.complete("fixture", "test", INPUT));
    }

    private static void proveLocalHttp() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicInteger sink = new AtomicInteger();
        AtomicInteger authorizedPost = new AtomicInteger();
        server.createContext("/post", exchange -> {
            int first = exchange.getRequestBody().read();
            if ("POST".equals(exchange.getRequestMethod()) && first == '{'
                    && "Bearer test-only".equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
                authorizedPost.incrementAndGet();
            }
            byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.createContext("/redirect", exchange -> {
            exchange.getResponseHeaders().add("Location", "/sink");
            exchange.sendResponseHeaders(307, -1);
            exchange.close();
        });
        server.createContext("/sink", exchange -> {
            sink.incrementAndGet();
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.createContext("/large", exchange -> {
            exchange.sendResponseHeaders(200, 1024 * 1024 + 1);
            exchange.close();
        });
        server.start();
        try {
            String root = "http://127.0.0.1:" + server.getAddress().getPort();
            JdkModelTransport transport = new JdkModelTransport(1000, 1000);
            byte[] payload = "{}".getBytes(StandardCharsets.UTF_8);
            java.util.Map<String, String> auth = Collections.singletonMap("Authorization", "Bearer test-only");
            require("{}".equals(transport.post(URI.create(root + "/post"), auth, payload))
                    && authorizedPost.get() == 1, "actual HTTP POST and auth");
            fails(() -> transport.post(URI.create(root + "/redirect"), auth, payload));
            require(sink.get() == 0, "redirect target was never reached");
            fails(() -> transport.post(URI.create(root + "/large"), auth, payload));
        } finally {
            server.stop(0);
        }
    }

    @FunctionalInterface interface WithIo { void run() throws IOException; }
    private static void fails(WithIo action) throws IOException {
        try { action.run(); } catch (IOException expected) { return; }
        throw new AssertionError("Expected controlled failure");
    }

    private static void require(boolean condition, String label) {
        if (!condition) { throw new AssertionError(label); }
    }
}
