package cj.studio.ecm.llm;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/** Non-streaming, text-only providers. Production factories always use fixed vendor HTTPS endpoints. */
public final class HttpModelProvider implements ModelProvider {
    enum Protocol {
        OPENAI("https://api.openai.com/v1/chat/completions"),
        CLAUDE("https://api.anthropic.com/v1/messages");

        final URI endpoint;
        Protocol(String endpoint) { this.endpoint = URI.create(endpoint); }
    }

    @FunctionalInterface
    interface Transport {
        String post(URI endpoint, Map<String, String> headers, byte[] body) throws IOException;
    }

    private static final int MAX_REQUEST_BYTES = 512 * 1024;
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private final Protocol protocol;
    private final Supplier<String> key;
    private final int maxTokens;
    private final Transport transport;

    public static HttpModelProvider openAiChat(Supplier<String> key, int maxTokens) {
        return new HttpModelProvider(Protocol.OPENAI, key, maxTokens, new JdkModelTransport());
    }

    public static HttpModelProvider claudeMessages(Supplier<String> key, int maxTokens) {
        return new HttpModelProvider(Protocol.CLAUDE, key, maxTokens, new JdkModelTransport());
    }

    HttpModelProvider(Protocol protocol, Supplier<String> key, int maxTokens, Transport transport) {
        if (maxTokens < 1) { throw new IllegalArgumentException("Token limit must be positive"); }
        this.protocol = Objects.requireNonNull(protocol, "protocol");
        this.key = Objects.requireNonNull(key, "credential supplier");
        this.maxTokens = maxTokens;
        this.transport = Objects.requireNonNull(transport, "transport");
    }

    @Override
    public String complete(String model, String instruction, String input) throws IOException {
        try {
            JsonObject request = request(model, instruction, input);
            byte[] body = JSON.toJson(request).getBytes(StandardCharsets.UTF_8);
            if (body.length > MAX_REQUEST_BYTES) { throw new IOException("Request too large"); }
            return parse(transport.post(protocol.endpoint, headers(), body));
        } catch (RuntimeException failure) {
            throw new IOException("Invalid model request or response");
        }
    }

    private Map<String, String> headers() throws IOException {
        String credential = key.get();
        if (credential == null || credential.isEmpty()
                || !credential.chars().allMatch(ch -> ch >= 33 && ch <= 126)) {
            throw new IOException("Missing or invalid provider credential");
        }
        Map<String, String> result = new LinkedHashMap<>();
        if (protocol == Protocol.OPENAI) {
            result.put("Authorization", "Bearer " + credential);
        } else {
            result.put("x-api-key", credential);
            result.put("anthropic-version", "2023-06-01");
        }
        return result;
    }

    private JsonObject request(String model, String instruction, String input) {
        requireText(model);
        requireText(instruction);
        Objects.requireNonNull(input, "input");
        if (model.length() > 512 || instruction.length() > 65536 || input.length() > 131072) {
            throw new IllegalArgumentException("Request fields too large");
        }
        JsonObject request = new JsonObject();
        request.addProperty("model", model);
        request.addProperty("stream", false);
        JsonArray messages = new JsonArray();
        if (protocol == Protocol.OPENAI) {
            request.addProperty("max_completion_tokens", maxTokens);
            request.addProperty("store", false);
            messages.add(message("system", instruction));
        } else {
            request.addProperty("max_tokens", maxTokens);
            request.addProperty("system", instruction);
        }
        messages.add(message("user", input));
        request.add("messages", messages);
        return request;
    }

    private String parse(String body) throws IOException {
        try {
            JsonObject json = JSON.fromJson(body, JsonObject.class);
            final String text;
            if (protocol == Protocol.OPENAI) {
                JsonArray choices = json.getAsJsonArray("choices");
                if (choices.size() != 1) { throw invalid(); }
                JsonObject first = choices.get(0).getAsJsonObject();
                JsonObject message = first.getAsJsonObject("message");
                if (!"stop".equals(string(first, "finish_reason"))
                        || !"assistant".equals(string(message, "role"))
                        || present(message, "refusal")
                        || present(message, "tool_calls")
                        || present(message, "function_call")) { throw invalid(); }
                text = string(message, "content");
            } else {
                if (!"end_turn".equals(string(json, "stop_reason"))
                        || !"assistant".equals(string(json, "role"))) { throw invalid(); }
                StringBuilder joined = new StringBuilder();
                for (JsonElement element : json.getAsJsonArray("content")) {
                    JsonObject block = element.getAsJsonObject();
                    if (!"text".equals(string(block, "type"))) { throw invalid(); }
                    joined.append(string(block, "text"));
                }
                text = joined.toString();
            }
            if (text.trim().isEmpty()) { throw invalid(); }
            return text;
        } catch (JsonParseException | IllegalStateException | NullPointerException | ClassCastException failure) {
            throw invalid();
        }
    }

    private static boolean present(JsonObject owner, String name) {
        return owner.has(name) && !owner.get(name).isJsonNull();
    }

    private static String string(JsonObject owner, String name) throws IOException {
        JsonElement value = owner.get(name);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw invalid();
        }
        return value.getAsString();
    }

    private static void requireText(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Required request text is blank");
        }
    }

    private static IOException invalid() {
        return new IOException("Provider returned an incomplete or unsupported response");
    }

    private static JsonObject message(String role, String text) {
        JsonObject result = new JsonObject();
        result.addProperty("role", role);
        result.addProperty("content", text);
        return result;
    }
}
