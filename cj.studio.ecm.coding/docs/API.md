# Java API and example

## Register and select a provider

| API | Contract |
| --- | --- |
| `ModelProvider.complete(model, instruction, input)` | Return a text response or signal failure. Authentication and transport belong to the implementation. |
| `new ModelRouter(providers)` | Snapshot the host's map of provider IDs to implementations. Subsequent changes to the map do not change the router. |
| `ModelRouter.complete(provider, model, instruction, input)` | Call only that provider. Reject an unregistered ID; never try a second provider implicitly. |
| `CodingAgent.propose(provider, model, goal, source)` | Return one candidate replacement bound to the original UTF-8 source digest. Requires valid, nonblank source and bounds source and goals. |
| `CodingAgent.verify(proposal, currentSource, check)` | Return false for a stale baseline, unchanged candidate, or failed check. Propagate an I/O failure from the supplied check. Does not write anything. |

Provider exception details are not propagated by the router. A provider implementation can still
log on its own, so avoid recording request contents and credentials there. For operational
guidance and error categories, see [Troubleshooting](TROUBLESHOOTING.md).

## Run a deterministic example

This complete example uses a local lambda, not a live vendor API. The verification callback
checks for the exact expected result. The [offline fixture](QUICKSTART.md) separately
demonstrates checking a synthetic candidate with the JDK compiler.

```java
import cj.studio.ecm.coding.CodingAgent;
import cj.studio.ecm.llm.ModelProvider;
import cj.studio.ecm.llm.ModelRouter;
import java.util.Collections;

public final class Example {
    public static void main(String[] args) throws Exception {
        String before = "class A { int answer() { return 41; } }";
        String after = "class A { int answer() { return 42; } }";

        ModelProvider local = (model, instruction, input) -> after;
        ModelRouter router = new ModelRouter(Collections.singletonMap("local", local));
        CodingAgent agent = new CodingAgent(router);

        CodingAgent.Proposal proposal =
                agent.propose("local", "fixture", "Correct the answer", before);
        boolean passes = CodingAgent.verify(proposal, before, after::equals);

        if (!passes) {
            throw new IllegalStateException("Candidate did not pass the host check");
        }
        System.out.println(proposal.replacement());
    }
}
```

The host can display the replacement or create its own diff for review. The example
deliberately does not apply it to a file.
