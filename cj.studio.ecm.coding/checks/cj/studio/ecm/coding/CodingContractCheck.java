package cj.studio.ecm.coding;

import cj.studio.ecm.llm.ModelProvider;
import cj.studio.ecm.llm.ModelRouter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public final class CodingContractCheck {
    public static void main(String[] args) throws IOException {
        String before = "class A { int answer() { return 41; } }";
        String after = "class A { int answer() { return 42; } }";
        AtomicInteger calls = new AtomicInteger();
        AtomicInteger checks = new AtomicInteger();
        Map<String, ModelProvider> providers = new LinkedHashMap<>();
        providers.put("selected", (model, instruction, source) -> {
            require("fixture-model".equals(model), "requested model");
            require(instruction.contains("correct answer"), "request goal");
            require(before.equals(source), "explicit source");
            return after;
        });
        providers.put("unavailable", (model, instruction, source) -> {
            throw new IOException("fixture-private-detail");
        });
        providers.put("untouched", (model, instruction, source) -> {
            calls.incrementAndGet();
            return before;
        });
        ModelRouter router = new ModelRouter(providers);
        providers.clear();
        CodingAgent agent = new CodingAgent(router);
        CodingAgent.Proposal proposal = agent.propose("selected", "fixture-model", "correct answer", before);
        require(after.equals(proposal.replacement()), "candidate content");
        require(CodingAgent.verify(proposal, before, text -> {
            checks.incrementAndGet();
            return after.equals(text) && compileFixture(text);
        }), "accept expected edit");
        require(!CodingAgent.verify(proposal, before + " ", text -> {
            checks.incrementAndGet();
            return true;
        }), "reject stale baseline");
        require(checks.get() == 1, "stale proposal never runs checks");
        require(!CodingAgent.verify(proposal, before, text -> false), "failed check");
        Map<String, ModelProvider> broken = new LinkedHashMap<>();
        broken.put("broken", (model, instruction, source) -> "class A { this is not Java }");
        CodingAgent.Proposal invalid = new CodingAgent(new ModelRouter(broken))
                .propose("broken", "fixture-model", "correct answer", before);
        require(!CodingAgent.verify(invalid, before, CodingContractCheck::compileFixture),
                "compiler rejects invalid candidate");
        require(!CodingAgent.verify(agent.propose("untouched", "fixture-model", "correct answer", before),
                before, text -> { throw new AssertionError("no-op should not be tested"); }), "reject no-op");
        try {
            agent.propose("unavailable", "fixture-model", "correct answer", before);
            throw new AssertionError("unavailable provider did not fail");
        } catch (IOException expected) {
            require("Selected provider failed".equals(expected.getMessage()) && expected.getCause() == null,
                    "no provider detail escapes");
        }
        try {
            agent.propose("missing", "fixture-model", "correct answer", before);
            throw new AssertionError("unknown provider did not fail");
        } catch (IllegalArgumentException expected) {
            require(calls.get() == 1, "no implicit fallback");
        }
        System.out.println("ECM LLM routing and coding proposal checks passed");
    }

    private static boolean compileFixture(String candidate) throws IOException {
        // Only deterministic fixtures use this compiler. No compiled candidate is executed.
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        require(compiler != null, "JDK compiler available");
        Path folder = Files.createTempDirectory("ecm-coding-contract");
        Path file = folder.resolve("A.java");
        try {
            Files.write(file, candidate.getBytes(StandardCharsets.UTF_8));
            return compiler.run(null, new ByteArrayOutputStream(), new ByteArrayOutputStream(),
                    "-proc:none", "-d", folder.toString(), file.toString()) == 0;
        } finally {
            Files.deleteIfExists(folder.resolve("A.class"));
            Files.deleteIfExists(file);
            Files.deleteIfExists(folder);
        }
    }

    private static void require(boolean condition, String name) {
        if (!condition) {
            throw new AssertionError(name);
        }
    }
}
