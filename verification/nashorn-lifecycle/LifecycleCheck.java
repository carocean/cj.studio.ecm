import cj.studio.ecm.*;
import cj.studio.ecm.adapter.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarOutputStream;

public class LifecycleCheck {
    public static void main(String[] args) throws Exception {
        verifyFailedLoad();
        verifyUnstartedRelease(args[0]);

        IAssembly assembly = Assembly.loadAssembly(args[0]);
        Object previous = null;
        for (int cycle = 1; cycle <= 3; cycle++) {
            assembly.start();
            Object service = assembly.workbin().part("helloService");
            if (service == null || service == previous)
                throw new AssertionError("expected fresh Java service at cycle " + cycle);
            IActuator actuator = ((IAdaptable) service).getAdapter(IActuator.class);
            String name = "Cycle" + cycle;
            Object greeting = actuator.exeCommand("hello", name);
            if (!(greeting instanceof String) || !((String) greeting).contains("Hello " + name + "!"))
                throw new AssertionError("unexpected Java-to-JSS result: " + greeting);
            previous = service;
            assembly.stop();
            if (assembly.state() != AssemblyState.inactived)
                throw new AssertionError("assembly did not stop");
            System.out.println("PASS packaged Java-to-JSS cycle " + cycle);
        }
        assembly.unload();
        if (assembly.state() != AssemblyState.unloaded) throw new AssertionError("assembly did not unload");
        System.out.println("PASS unload");
    }

    private static void verifyUnstartedRelease(String archive) {
        Thread thread = Thread.currentThread();
        ClassLoader initial = threadLoader();
        ClassLoader host = new ClassLoader(initial) {};
        ClassLoader other = new ClassLoader(initial) {};
        try {
            thread.setContextClassLoader(host);
            IAssembly assembly = Assembly.loadAssembly(archive);
            if (threadLoader() == host) throw new AssertionError("load did not select the chip loader");
            assembly.unload();
            if (threadLoader() != host) throw new AssertionError("unstarted unload left chip loader on caller");
            if (assembly.state() != AssemblyState.unloaded) throw new AssertionError("unstarted chip stayed loaded");
            assembly.unload();
            if (threadLoader() != host) throw new AssertionError("duplicate unload changed caller loader");

            Assembly second = Assembly.loadAssembly(archive);
            thread.setContextClassLoader(other);
            second.close();
            if (threadLoader() != other) throw new AssertionError("close overwrote independently selected caller loader");
            if (second.state() != AssemblyState.unloaded) throw new AssertionError("close did not unload the chip");

            thread.setContextClassLoader(host);
            Assembly third = Assembly.loadAssembly(archive);
            third.close();
            if (threadLoader() != host) throw new AssertionError("unstarted close left chip loader on caller");
            System.out.println("PASS unstarted unload/close releases only its own context loader");
        } finally {
            thread.setContextClassLoader(initial);
        }
    }

    private static void verifyFailedLoad() throws Exception {
        Thread thread = Thread.currentThread();
        ClassLoader initial = thread.getContextClassLoader();
        ClassLoader caller = new ClassLoader(initial) {};
        ClassLoader alternateParent = new ClassLoader(initial) {};
        Path malformed = Files.createTempFile("chip-without-context", ".jar");
        try {
            try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(malformed))) {
                // Valid JAR container, but no ECM configuration (no outside dependencies).
            }
            thread.setContextClassLoader(caller);
            assertLoadFailure(malformed.toString(), null, caller);
            assertLoadFailure(malformed.toString(), alternateParent, caller);
            assertLoadFailure(malformed.resolveSibling("not-present.jar").toString(), null, caller);
            System.out.println("PASS failed load restores caller for malformed/missing archive");
        } finally {
            thread.setContextClassLoader(initial);
            Files.deleteIfExists(malformed);
        }
    }

    private static void assertLoadFailure(String path, ClassLoader parent, ClassLoader caller) {
        try {
            if (parent == null) Assembly.loadAssembly(path);
            else Assembly.loadAssembly(path, parent);
            throw new AssertionError("incomplete chip unexpectedly loaded");
        } catch (RuntimeException expected) {
            if (threadLoader() != caller) throw new AssertionError("failed load replaced caller class loader",
                    expected);
        }
    }

    private static ClassLoader threadLoader() {
        return Thread.currentThread().getContextClassLoader();
    }
}
