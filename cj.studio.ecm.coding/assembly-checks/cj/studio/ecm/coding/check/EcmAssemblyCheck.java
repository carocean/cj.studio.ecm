package cj.studio.ecm.coding.check;

import cj.studio.ecm.Assembly;
import cj.studio.ecm.IAssembly;
import cj.studio.ecm.adapter.IActuator;
import cj.studio.ecm.adapter.IAdaptable;

public final class EcmAssemblyCheck {
    public static void main(String[] args) {
        IAssembly assembly = Assembly.loadAssembly(args[0], EcmAssemblyCheck.class.getClassLoader());
        try {
            assembly.start();
            try {
                IAdaptable entry = (IAdaptable) assembly.workbin().part("fixtureEntry");
                if (entry == null) {
                    throw new AssertionError("Fixture entry service was not exported");
                }
                Object result = entry.getAdapter(IActuator.class).exeCommand("check");
                if (!"String label = \"new\";".equals(result)) {
                    throw new AssertionError("Unexpected ECM assembly result");
                }
                System.out.println("ECM assembly coding proposal and stale-source guard passed");
            } finally {
                assembly.stop();
            }
        } finally {
            assembly.unload();
        }
    }
}
