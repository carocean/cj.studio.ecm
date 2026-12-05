package cj.studio.ecm.coding;

import cj.studio.ecm.llm.ModelRouter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Objects;

/** Proposes one replacement from explicitly supplied source; never edits or runs a command. */
public final class CodingAgent {
    private static final int MAX_SOURCE_CHARS = 65536;
    private final ModelRouter router;

    public CodingAgent(ModelRouter router) {
        this.router = Objects.requireNonNull(router, "router");
    }

    public Proposal propose(String provider, String model, String goal, String source) throws IOException {
        Objects.requireNonNull(goal, "goal");
        if (goal.trim().isEmpty() || goal.length() > 4096) {
            throw new IllegalArgumentException("Invalid change goal");
        }
        requireSource(source);
        String replacement = router.complete(provider, model,
                "Return only the complete replacement source for this one file. Goal: " + goal,
                source);
        requireSource(replacement);
        return new Proposal(digest(source), replacement);
    }

    @FunctionalInterface
    public interface Check {
        boolean accept(String candidate) throws IOException;
    }

    /** Host supplies the current source and its own check; a stale proposal cannot pass. */
    public static boolean verify(Proposal proposal, String currentSource, Check check) throws IOException {
        Objects.requireNonNull(proposal, "proposal");
        Objects.requireNonNull(check, "check");
        requireSource(currentSource);
        return proposal.matches(currentSource)
                && !currentSource.equals(proposal.replacement)
                && check.accept(proposal.replacement);
    }

    public static final class Proposal {
        private final byte[] baseline;
        private final String replacement;

        private Proposal(byte[] baseline, String replacement) {
            this.baseline = baseline;
            this.replacement = replacement;
        }

        public String replacement() {
            return replacement;
        }

        private boolean matches(String source) {
            return MessageDigest.isEqual(baseline, digest(source));
        }
    }

    private static void requireSource(String source) {
        Objects.requireNonNull(source, "source");
        if (source.trim().isEmpty() || source.length() > MAX_SOURCE_CHARS || source.indexOf(0) >= 0) {
            throw new IllegalArgumentException("Invalid source text");
        }
        if (!StandardCharsets.UTF_8.newEncoder().canEncode(source)) {
            throw new IllegalArgumentException("Source is not valid Unicode");
        }
    }

    private static byte[] digest(String source) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(source.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }
}
