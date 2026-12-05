package cj.studio.ecm.coding.fixture;

import cj.studio.ecm.annotation.CjService;
import cj.studio.ecm.annotation.CjServiceRef;
import cj.studio.ecm.coding.CodingAgent;
import cj.studio.ecm.coding.service.EcmCodingService;

import java.io.IOException;

@CjService(name = "fixtureEntry", isExoteric = true)
public class FixtureEntry {
    @CjServiceRef(refByName = "ecmCodingService")
    private EcmCodingService coding;

    public String check() throws IOException {
        String source = "String label = \"old\";";
        CodingAgent.Proposal proposal = coding.propose(
                "fixture-provider", "fixture-model", "Use the new label", source);
        if (!CodingAgent.verify(proposal, source, "String label = \"new\";"::equals)) {
            throw new AssertionError("ECM-managed coding service did not return the expected proposal");
        }
        if (CodingAgent.verify(proposal, "String label = \"changed\";", candidate -> {
            throw new AssertionError("Stale source reached the host check");
        })) {
            throw new AssertionError("Stale ECM proposal accepted");
        }
        return proposal.replacement();
    }
}
