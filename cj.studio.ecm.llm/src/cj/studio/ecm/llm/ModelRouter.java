package cj.studio.ecm.llm;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Single explicitly selected provider; failures never forward input to another provider. */
public final class ModelRouter {
    private final Map<String, ModelProvider> providers;

    public ModelRouter(Map<String, ModelProvider> providers) {
        Map<String, ModelProvider> copy = new LinkedHashMap<>();
        Objects.requireNonNull(providers, "providers").forEach((id, provider) ->
                copy.put(requireText(id, "provider id"), Objects.requireNonNull(provider, "provider")));
        this.providers = Collections.unmodifiableMap(copy);
    }

    public String complete(String provider, String model, String instruction, String input)
            throws IOException {
        ModelProvider target = providers.get(requireText(provider, "provider id"));
        if (target == null) {
            throw new IllegalArgumentException("Provider not registered");
        }
        requireText(model, "model");
        requireText(instruction, "instruction");
        Objects.requireNonNull(input, "input");
        final String result;
        try {
            result = target.complete(model, instruction, input);
        } catch (IOException | RuntimeException failure) {
            // Provider exceptions may contain credentials or source. Do not expose their payload.
            throw new IOException("Selected provider failed");
        }
        if (result == null) {
            throw new IOException("Selected provider returned no response");
        }
        return result;
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field);
        if (value.trim().isEmpty()) {
            throw new IllegalArgumentException(field + " is blank");
        }
        return value;
    }
}
