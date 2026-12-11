# Same-assembly Java-to-JSS restart check (ECM 2.4.2)

Use JDK 8 with its built-in Nashorn, SnakeYAML 1.26 and a locally
built ECM Hello World chip with the case-correct `HelloJssService` selector
(for example from the separate ECM Examples v1.0.1 source release).

```sh
bash verification/nashorn-lifecycle/check.sh "$JAVA8_HOME" /path/to/snakeyaml-1.26.jar /path/to/hello-world-chip.jar
```

The check compiles this checkout's ECM and Ultimate Java sources, checks
failed chip loading, and then boots the exact same loaded assembly three
times. It calls the real Java service backed
by JSS on each cycle, verifies a fresh Java service instance, then stops and
finally unloads the chip. The local copy of the chip allows the ordinary
Nashorn runtime to unpack its module without changing the supplied JAR.
The former public baseline completes one cycle, then throws during the
second startup because the stopped scope's script container has been cleared.

### Failed assembly initialization (ECM 2.4.2)

If `Assembly.loadAssembly` cannot open a chip or create its assembly context,
it disposes the partially opened chip resource, restores the exact context
class loader that the caller had installed, and rethrows the original
failure. This applies to both the default and explicit parent overloads;
successful loading and normal shutdown semantics are unchanged.

The same command tests an incomplete chip JAR with default and explicit
parents and a nonexistent JAR on the same host thread, with a distinct
caller class loader installed. The former restart candidate fails the
first check: it leaves the rejected chip's class loader installed.

This is a serial, single-chip check. It does not establish hot replacement,
concurrent traffic, cross-chip dependency restarts, plugin-failure recovery,
another script engine, Java 17 Nashorn support, or a released artifact.
The failed-load check does not cover exceptions from an active chip's
start/stop hooks, garbage collection, or OS-level file descriptor counts.

### Unstarted assembly release (ECM 2.4.2)

A chip that is loaded but never started still selects its own thread context
class loader. After a successful `unload()` or `close()`, if the caller still
uses that exact loader, ECM switches to the first host loader above the ECM
loader chain, as in normal stop. If the caller has already selected another
context loader, ECM keeps it. A second unload does not alter either context.

The check runs these cases against the same packaged example before exercising
the active Java-to-JSS restart cycles. The preceding failed-load candidate
left the disposed chip loader active after an unstarted unload.
This check does not cover a failure inside shutdown, another thread's loader,
or reclaiming class loaders through garbage collection.

### Build the public example from source (ECM 2.4.2)

For a reproducible integration check, use a local checkout holding the
`cj.netos.examples` v1.0.1 tag, Gradle 6.9.4, JDK 8 and local dependency
JARs with the listed versioned names. No repository credentials or Maven
network access are used.

```sh
bash verification/nashorn-lifecycle/check-public-example.sh \
  "$JAVA8_HOME" /path/to/gradle-6.9.4/bin/gradle /path/to/cj.netos.examples \
  /path/to/cj.studio.ecm.corelib-2.4.1.jar /path/to/cj.ultimate-2.4.1.jar \
  /path/to/log4j-1.2.17.jar /path/to/snakeyaml-1.26.jar
```

The script reads the tagged source by pinned commit, runs its offline Gradle
release task, checks that exactly one runtime chip was staged, and compares
the staged bytes with the build output before invoking the lifecycle check.
The ECM and Ultimate input JARs are only compile dependencies for the
example. The lifecycle process runs ECM/Ultimate classes compiled from this
core checkout, not those input JARs. All build and unpacking outputs are
temporary; the check neither changes the example checkout nor publishes
anything. It does not establish artifact availability in a Maven registry.
