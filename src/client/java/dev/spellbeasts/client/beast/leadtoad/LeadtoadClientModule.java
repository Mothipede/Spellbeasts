package dev.spellbeasts.client.beast.leadtoad;

import dev.spellbeasts.beast.leadtoad.LeadtoadModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Leadtoad. */
public final class LeadtoadClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("leadtoad", LeadtoadShape::createLayer);

    public static void register() {
        Shown.entity(LeadtoadModule.TYPE.entity(), LeadtoadRenderer::new);
    }

    private LeadtoadClientModule() {
    }
}
