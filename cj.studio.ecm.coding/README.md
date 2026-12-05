# ECM Coding Agent and Multi-LLM Adapter

**Version:** Unreleased. This guide describes the code in this checkout.
For a tagged release, use the documentation from the same repository tag.

Give a coding workflow a consistent model interface without giving the model access to the repository.
The host selects a provider and supplies the text of one file. The coding module returns a proposal
bound to that exact source version. The host decides whether its own checks accept the proposal.
This is useful for experimenting with a coding workflow before deciding how to connect a repository
or a live model.

| Module | What it does today | What it does not do |
| --- | --- | --- |
| [Multi-LLM Adapter](../cj.studio.ecm.llm/README.md) | Routes explicitly to a registered provider; includes text-only clients for two HTTP protocols. | No automatic fallback, credential storage, rate limiting or live service validation. |
| ECM Coding Agent | Proposes a complete replacement for one supplied source file and checks it against the original version. | Does not read or write a repository, run model-generated commands, apply a patch, or push Git changes. |

This is a Java 8-compatible foundation for ECM (Electronic Chip Model), not a production coding agent.
Verification uses deterministic providers and an actual JDK compiler on synthetic Java sources.
The two wire formats are tested with local fixtures. A real Java 8 ECM container also
loads the optional coding service and injects a fixture provider. No live vendor account
has been tested.

## Documentation

- [Quickstart](docs/QUICKSTART.md): run the offline fixture and understand its result.
- [ECM assembly](docs/ECM-ASSEMBLY.md): wire the host router into a real chip and run the integration check.
- [HTTP providers](docs/PROVIDERS.md): configure OpenAI Chat Completions or Claude Messages with an explicit model and token limit.
- [Architecture and boundaries](docs/ARCHITECTURE.md): see who owns model selection, checking and any future apply step.
- [Java API and examples](docs/API.md): wire a provider and review a source proposal.
- [Troubleshooting and compatibility](docs/TROUBLESHOOTING.md): resolve setup issues and distinguish what is and is not tested.
