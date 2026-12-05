# Troubleshooting and compatibility

| Symptom | What to check |
| --- | --- |
| The fixture cannot find a compiler | Use a full JDK. Check that the Java used by Gradle matches `JAVA_HOME`, and run `gradle --version`. |
| The legacy build fails with a newer Gradle | Use Gradle 6.9.4 with Java 8 for the complete Gradle fixture. Newer Java and Gradle do not by themselves prove the legacy ECM build is compatible. |
| `Provider not registered` | Use the exact ID present when the router was constructed. Create a new router if registrations change. |
| `Selected provider failed` | Inspect only sanitized provider diagnostics in the host. Do not print the source, credentials, or full provider payload. The router will not try a different backend. |
| Verification returns `false` | Compare the current source with the exact original, including whitespace, then check whether the candidate is unchanged or rejected by the host's check. Regenerate from the current source if it changed. |
| You expected a file or commit to change | The current API stops at a reviewable proposal. It never edits a file or creates a commit. |

## Compatibility and verification

The offline fixture was run with Java 8 and Gradle 6.9.4. A separate JDK 17 run compiled
the two modules and fixture using `javac --release 8` and ran the same fixture.
That separate result is not a full Gradle or ECM container certification on Java 17.

The offline fixture needs no provider credential. The [HTTP adapters](PROVIDERS.md) have been
verified against local fixtures, not live accounts. The [ECM assembly check](ECM-ASSEMBLY.md) verifies named injection and a proposal on
Java 8. If the coding service cannot resolve its router, confirm that the assembly includes
and scans the named supplier, and that the runtime can load the coding and LLM classes.
