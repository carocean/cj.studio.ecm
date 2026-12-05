# HTTP providers

**Version:** Unreleased. Use this guide with the source in the same checkout.

The built-in adapters support a small, non-streaming text subset of both APIs:

| Factory | Endpoint | Authentication | Accepted completion |
| --- | --- | --- | --- |
| `HttpModelProvider.openAiChat(key, maxTokens)` | OpenAI Chat Completions | `Authorization: Bearer …` from the host supplier | One assistant text response with finish reason `stop`, no tool call or refusal |
| `HttpModelProvider.claudeMessages(key, maxTokens)` | Claude Messages | `x-api-key` from the host supplier and version `2023-06-01` | Assistant text blocks with stop reason `end_turn` |

Choose a model ID compatible with the protocol and its text-only settings, and register the adapter
with [ModelRouter](API.md). These factories do not read credentials until a request is made:

```java
ModelProvider openai = HttpModelProvider.openAiChat(() -> System.getenv("OPENAI_API_KEY"), 1024);
ModelProvider claude = HttpModelProvider.claudeMessages(() -> System.getenv("ANTHROPIC_API_KEY"), 1024);
```

Supply credentials through the host's secret manager and keep them out of code, logs, and tracked
configuration. The paid or externally hosted operation begins only when the host calls the registered
provider. Send only data the host is authorized to send to that specific provider. Registration does
not opt into fallback, and the router never retries a failed request at the other provider. The
OpenAI request sets `store: false`; this is not a guarantee about the provider’s data retention.

Production endpoints are fixed HTTPS URLs. Responses are capped at 1 MiB and requests at 512 KiB.
The default connect timeout is five seconds and the read timeout is fifteen seconds per blocking read;
these are not an overall deadline. Redirects, refusals, cutoff responses and unsupported response
types are not treated as usable coding proposals. The host is responsible for any larger session
budget, rate limiting, and approved usage of provider accounts.

The [quickstart](QUICKSTART.md) runs offline protocol fixtures. An additional loopback test covers
the JDK HTTP transport, including a redirect that must not be followed and an oversized response.
To run the loopback test from the repository root:

```bash
gradle --no-daemon :cj.studio.ecm.llm:checkModelProtocols --args=--loopback
```

Neither test authorizes or verifies access to a paid provider.

References: [OpenAI Chat Completions](https://developers.openai.com/api/reference/resources/chat/subresources/completions/methods/create)
and [Claude Messages](https://platform.claude.com/docs/en/api/messages/create).
