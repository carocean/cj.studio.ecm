package cj.studio.ecm.llm;

import java.io.IOException;

/** A host-registered provider. Its implementation owns credentials and transport. */
public interface ModelProvider {
    String complete(String model, String instruction, String input) throws IOException;
}
