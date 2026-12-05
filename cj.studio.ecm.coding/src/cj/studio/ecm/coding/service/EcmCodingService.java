package cj.studio.ecm.coding.service;

import cj.studio.ecm.annotation.CjService;
import cj.studio.ecm.annotation.CjServiceRef;
import cj.studio.ecm.coding.CodingAgent;
import cj.studio.ecm.llm.ModelRouter;

import java.io.IOException;
import java.util.function.Supplier;

/** Optional ECM entry point. The host assembly must supply the named router supplier. */
@CjService(name = "ecmCodingService")
public class EcmCodingService {
    @CjServiceRef(refByName = "ecmCodingModelRouter")
    private Supplier<ModelRouter> modelRouter;

    public CodingAgent.Proposal propose(String provider, String model, String goal, String source)
            throws IOException {
        if (modelRouter == null) {
            throw new IllegalStateException("The ECM assembly must supply ecmCodingModelRouter");
        }
        return new CodingAgent(modelRouter.get()).propose(provider, model, goal, source);
    }
}
