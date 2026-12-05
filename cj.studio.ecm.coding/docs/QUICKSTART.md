# Quickstart: run an offline coding proposal

Use a checkout containing the two modules, a full Java 8 JDK (not just a JRE), and
Gradle 6.9.4. Run this from the ECM repository root. If you have already installed
Gradle 6.9.4 locally, use it directly:

```bash
gradle --no-daemon --offline :cj.studio.ecm.llm:checkModelProtocols :cj.studio.ecm.coding:checkCodingFixture :cj.studio.ecm.coding:checkEcmAssembly
```

No API key, vendor account or model download is required. On a new checkout, resolve the Gradle
dependencies once from Maven Central before adding `--offline`. This downloads build dependencies,
not models.
The expected final messages include:

```text
Two ECM model protocol contracts passed (offline transport fixtures)
ECM LLM routing and coding proposal checks passed
ECM assembly coding proposal and stale-source guard passed
BUILD SUCCESSFUL
```

The checks cover four things:

1. Route a synthetic source file to the exact registered provider and model.
2. Check that the resulting replacement can compile, and that a deliberately invalid replacement fails.
3. Reject a proposal after the baseline changes and verify that provider failure does not cause fallback.
4. Load the [ECM fixture](ECM-ASSEMBLY.md) and invoke the coding service through real container injection.

The fixture generates no Git commit, makes no model API request, and never runs the compiled
candidate. For your own provider implementation, start with the [Java API](API.md).
For build problems, see [Troubleshooting](TROUBLESHOOTING.md).
