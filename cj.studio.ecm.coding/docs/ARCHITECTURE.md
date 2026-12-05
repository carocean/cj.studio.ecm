# Architecture and boundaries

## Request and proposal flow

```text
Host selects provider, model, goal and one source text
    -> CodingAgent
    -> ModelRouter
    -> selected ModelProvider
    <- candidate replacement
    <- proposal bound to the original source digest
Host supplies current source and a trusted check
    -> CodingAgent.verify
    <- accepted, rejected, or check failure
```

The two modules depend on a narrow interface. The coding module depends on the adapter;
the adapter has no knowledge of code editing, Git or ECM service discovery.
A different provider can be registered without changing the coding module.
A configured provider receives the instruction and source directly: registration alone
is not a promise that source stays local.

## Responsibilities

| Boundary | Responsibility |
| --- | --- |
| Host | Select allowed source, provider and model; supply an independent check; decide whether any subsequent write is allowed. |
| Model router | Take a snapshot of the registry, use an exact provider ID, and report a generic provider failure without propagating its payload. |
| Provider implementation | Use authenticated HTTPS, limit payload sizes and network wait times, and avoid recording sensitive request or response data. The bundled [HTTP providers](PROVIDERS.md) take a credential supplier from the host. |
| Coding module | Return an immutable proposal, reject stale or unchanged content, and call a host check for the proposed replacement only. |

## Safety and integration limits

A provider response is untrusted source text. An accepted check is not a proof that the
source is safe or correct. The module has no filesystem or shell executor. If a host adds
an apply step, check the baseline at write time too: this API does not lock or update a
file atomically. Keep compilation and testing in an isolated environment and do not give
the provider control over command arguments, credentials, Git permissions, or test policy.

The optional [ECM service](ECM-ASSEMBLY.md) resolves a router supplier owned by the
host assembly. It delegates to the same proposal API, without adding repository or command access.

Live provider verification and a disposable repository workflow for producing and reviewing
a unified diff are outside this version.
