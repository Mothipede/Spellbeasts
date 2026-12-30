package dev.spellbeasts.client.beast.mockmonkey;

import dev.spellbeasts.beast.mockmonkey.MockmonkeyModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Mockmonkey and the stones it throws. */
public final class MockmonkeyClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("mockmonkey", MockmonkeyShape::createLayer);
    static final ModelLayerLocation STONE_LAYER = Shown.layer("mockmonkey", "stone", MonkeyStoneRenderer::createLayer);

    public static void register() {
        Shown.entity(MockmonkeyModule.TYPE.entity(), MockmonkeyRenderer::new);
        Shown.entity(MockmonkeyModule.STONE, MonkeyStoneRenderer::new);
    }

    private MockmonkeyClientModule() {
    }
}
