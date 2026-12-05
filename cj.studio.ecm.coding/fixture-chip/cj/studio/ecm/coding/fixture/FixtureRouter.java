package cj.studio.ecm.coding.fixture;

import cj.studio.ecm.annotation.CjService;
import cj.studio.ecm.llm.ModelProvider;
import cj.studio.ecm.llm.ModelRouter;

import java.util.Collections;
import java.util.function.Supplier;

@CjService(name = "ecmCodingModelRouter")
public class FixtureRouter implements Supplier<ModelRouter> {
    @Override
    public ModelRouter get() {
        ModelProvider provider = (model, instruction, input) -> {
            if (!"fixture-model".equals(model) || !instruction.endsWith("Use the new label")
                    || !"String label = \"old\";".equals(input)) {
                throw new AssertionError("Unexpected fixture request");
            }
            return "String label = \"new\";";
        };
        return new ModelRouter(Collections.singletonMap("fixture-provider", provider));
    }
}
