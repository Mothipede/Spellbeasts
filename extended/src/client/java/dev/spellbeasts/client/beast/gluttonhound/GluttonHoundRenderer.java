package dev.spellbeasts.client.beast.gluttonhound;

import dev.spellbeasts.beast.gluttonhound.GluttonHound;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws the Glutton Hound. */
final class GluttonHoundRenderer extends BeastRenderer<GluttonHound, BeastRenderState> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(GluttonHoundAnimations.ALL,
            new Gait(GluttonHoundAnimations.WALK, 10, 0.6F),
            new Gait(GluttonHoundAnimations.RUN, 11, 0.36F));

    GluttonHoundRenderer(EntityRendererProvider.Context context) {
        super(context, GluttonHoundModule.TYPE,
                new Model(context.bakeLayer(GluttonHoundClientModule.LAYER)), 0.7F);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }

    /** Its hunger lights up the whole mouth when that opens wide. */
    @Override
    protected String glow(BeastRenderState state) {
        boolean isHungry = "gulp".equals(state.attack) || "inhale".equals(state.attack);
        return isHungry ? (state.isSecond ? "glutton_hound_b" : "glutton_hound") + "_hungry_glow" : skin(state) + "_glow";
    }

    /** Shows all of the chain while it whirls, and otherwise only the short end that hangs down. */
    private static final class Model extends BeastModel<BeastRenderState> {
        private final ModelPart shortEnd;
        private final ModelPart allOfIt;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "neck");
            shortEnd = root.createPartLookup().apply("chain");
            allOfIt = root.createPartLookup().apply("chain_whip");
        }

        @Override
        public void setupAnim(BeastRenderState state) {
            super.setupAnim(state);
            allOfIt.visible = "whirl".equals(state.attack) && state.deathTime == 0;
            shortEnd.visible = !allOfIt.visible;
        }
    }
}
