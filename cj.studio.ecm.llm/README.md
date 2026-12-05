# ECM Multi-LLM Adapter

**Version:** Unreleased. This guide describes the code in this checkout.
For a tagged release, use the documentation from the same repository tag.

Use one Java interface for models supplied by different backends. The caller chooses a registered
provider ID and the model name it understands. The adapter calls that provider only, so a failure
does not silently send the same source or prompts to another backend.

- Start with the [offline quickstart](../cj.studio.ecm.coding/docs/QUICKSTART.md).
- See the [provider registration and failure contract](../cj.studio.ecm.coding/docs/API.md).
- Review the [transport and data boundaries](../cj.studio.ecm.coding/docs/ARCHITECTURE.md).

This module includes adapters for OpenAI Chat Completions and Claude Messages. They use fixed
HTTPS destinations, separate authentication headers, bounded request and response bodies, and
reject incomplete or non-text results. The host supplies credentials and decides whether source
may leave the host. See [HTTP providers](../cj.studio.ecm.coding/docs/PROVIDERS.md) for configuration
and the difference between local protocol tests and live verification.
