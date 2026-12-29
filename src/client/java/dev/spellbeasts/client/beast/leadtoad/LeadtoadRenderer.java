package dev.spellbeasts.client.beast.leadtoad;

import dev.spellbeasts.beast.leadtoad.Leadtoad;
import dev.spellbeasts.beast.leadtoad.LeadtoadModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;

/** Puts the Leadtoad's shape, animations and textures together, and draws its shadow far below it during a high hop. */
final class LeadtoadRenderer extends BeastRenderer<Leadtoad, BeastRenderState> {
    private static final float SHADOW_STRENGTH = 0.9F;
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            LeadtoadAnimations.IDLE,
            // It hops, so no foot slides over the ground. These numbers make one hop 2 blocks long.
            new Gait(LeadtoadAnimations.WALK, 16, 0.5F),
            null,
            LeadtoadAnimations.OPEN,
            LeadtoadAnimations.DEATH,
            Map.of("hop", LeadtoadAnimations.HOP, "high_hop", LeadtoadAnimations.HIGH_HOP,
                    "tongue", LeadtoadAnimations.TONGUE, "heavy", LeadtoadAnimations.HEAVY,
                    "quake", LeadtoadAnimations.QUAKE, "lash", LeadtoadAnimations.LASH),
            LeadtoadAnimations.EAT, null);

    LeadtoadRenderer(EntityRendererProvider.Context context) {
        super(context, LeadtoadModule.TYPE,
                new BeastModel<>(context.bakeLayer(LeadtoadClientModule.LAYER), ANIMATIONS, "head"), 0.4F);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }

    @Override
    protected void finalizeRenderState(Leadtoad toad, BeastRenderState state) {
        super.finalizeRenderState(toad, state);
        double height = toad.shadowHeight();
        if (!Double.isNaN(height)) {
            layShadow(toad, state, height);
        }
    }

    /** Puts a shadow as wide as the coming blow on the ground at about this height, one piece for each block. */
    private static void layShadow(Leadtoad toad, BeastRenderState state, double height) {
        float radius = Leadtoad.HIGH_HOP_RADIUS;
        state.shadowPieces.clear();
        state.shadowRadius = radius;
        for (int x = Mth.floor(state.x - radius); x <= Mth.floor(state.x + radius); x++) {
            for (int z = Mth.floor(state.z - radius); z <= Mth.floor(state.z + radius); z++) {
                double ground = Leadtoad.groundHeight(toad.level(), x + 0.5, height + 2, z + 0.5, 4);
                if (!Double.isNaN(ground)) {
                    state.shadowPieces.add(new EntityRenderState.ShadowPiece((float) (x - state.x), (float) (ground - state.y),
                            (float) (z - state.z), Shapes.block(), SHADOW_STRENGTH));
                }
            }
        }
    }

    /** With the shadow, which can be seen when the toad itself is high above the screen. */
    @Override
    protected AABB getBoundingBoxForCulling(Leadtoad toad, float partialTicks) {
        AABB box = super.getBoundingBoxForCulling(toad, partialTicks);
        double height = toad.shadowHeight();
        return Double.isNaN(height) ? box : box.inflate(Leadtoad.HIGH_HOP_RADIUS, 0, Leadtoad.HIGH_HOP_RADIUS).setMinY(height);
    }
}
