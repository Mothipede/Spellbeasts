package dev.spellbeasts.client.beast.spit;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.spit.Spit;
import dev.spellbeasts.client.ThingRenderer;
import java.util.Locale;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;

/** Draws one drop. It wobbles as it flies. */
final class SpitRenderer extends ThingRenderer<Spit, SpitRenderer.State> {
    /** How high above the ground its middle lies in the model, in blocks. */
    private static final float MIDDLE = 3 / 16F;

    SpitRenderer(EntityRendererProvider.Context context) {
        super(context, new Model<>(context.bakeLayer(SpitClientModule.LAYER), root -> {
            KeyframeAnimation wobble = SpitAnimations.IDLE.bake(root);
            return state -> wobble.apply(age(state), 1);
        }));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Spit spit, State state, float partialTicks) {
        super.extractRenderState(spit, state, partialTicks);
        state.yRot = spit.getYRot(partialTicks);
        state.kind = spit.kind().name().toLowerCase(Locale.ROOT);
    }

    @Override
    protected void place(State state, PoseStack pose) {
        pose.rotateDegrees(Axis.YP, 180 - state.yRot);
        pose.translate(0, -MIDDLE, 0);
    }

    @Override
    protected Identifier skin(State state) {
        return picture(state, "");
    }

    @Override
    protected Identifier glow(State state) {
        return picture(state, "_glow");
    }

    private static Identifier picture(State state, String ending) {
        return Spellbeasts.id("textures/entity/spit/spit_" + state.kind + ending + ".png");
    }

    /** What the renderer needs to know about a drop in one frame. */
    static final class State extends EntityRenderState {
        private float yRot;
        private String kind = "venom";
    }
}
