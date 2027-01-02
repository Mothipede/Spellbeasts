package dev.spellbeasts.client.beast.bloatleech;

import dev.spellbeasts.beast.bloatleech.BloatLeech;
import dev.spellbeasts.beast.bloatleech.BloatLeechModule;
import dev.spellbeasts.client.Shown;
import dev.spellbeasts.client.beast.BackRiderRenderer;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Shows the Coffin Leech. */
public final class BloatLeechClientModule {
    private static final ModelLayerLocation LAYER = Shown.layer("bloat_leech", BloatLeechShape::createLayer);
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(BloatLeechAnimations.ALL,
            new Gait(BloatLeechAnimations.WALK, 14, 0.5F));

    public static void register() {
        Shown.entity(BloatLeechModule.TYPE.entity(), Renderer::new);
    }

    private static final class Renderer extends BackRiderRenderer<BloatLeech, BeastRenderState> {
        private Renderer(EntityRendererProvider.Context context) {
            super(context, BloatLeechModule.TYPE, new BeastModel<>(context.bakeLayer(LAYER), ANIMATIONS, "head"), 0.5F);
        }

        @Override
        public BeastRenderState createRenderState() {
            return new BeastRenderState();
        }
    }

    private BloatLeechClientModule() {
    }
}
