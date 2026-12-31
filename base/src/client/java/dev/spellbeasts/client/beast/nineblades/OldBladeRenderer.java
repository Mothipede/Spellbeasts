package dev.spellbeasts.client.beast.nineblades;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.nineblades.OldBlade;
import dev.spellbeasts.client.ThingRenderer;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Draws a blade in the ground, or on its way through the room. */
public final class OldBladeRenderer extends ThingRenderer<OldBlade, OldBladeRenderer.State> {
    public static final Identifier TEXTURE = Spellbeasts.id("textures/entity/old_blade/old_blade.png");
    public static final Identifier GOLD = Spellbeasts.id("textures/entity/old_blade/old_blade_gold.png");
    private static final Identifier GOLD_GLOW = Spellbeasts.id("textures/entity/old_blade/old_blade_gold_glow.png");
    /** The middle of the blade, in blocks above its point. While it flies point first, that is at the height of the entity. */
    private static final float MIDDLE = 9 / 16F;

    OldBladeRenderer(EntityRendererProvider.Context context) {
        super(context, new Model<>(context.bakeLayer(NineBladesClientModule.BLADE_LAYER), OldBladeRenderer::movements));
        shadowRadius = 0.25F;
    }

    /** One blade in one frame. */
    static final class State extends EntityRenderState {
        private OldBlade.Pose pose = OldBlade.Pose.STUCK;
        private float yaw;
        private boolean isGolden;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(OldBlade blade, State state, float partialTicks) {
        super.extractRenderState(blade, state, partialTicks);
        state.pose = blade.pose();
        state.isGolden = blade.isGolden();
        state.yaw = blade.getYRot(partialTicks);
    }

    @Override
    protected void place(State state, PoseStack pose) {
        if (state.pose == OldBlade.Pose.FLYING) {
            pose.translate(0, -MIDDLE, 0);
        }
        pose.rotateDegrees(Axis.YP, 180 - state.yaw);
    }

    @Override
    protected Identifier skin(State state) {
        return state.isGolden ? GOLD : TEXTURE;
    }

    @Override
    protected @Nullable Identifier glow(State state) {
        return state.isGolden ? GOLD_GLOW : null;
    }

    /** One movement for each of its poses. */
    private static Consumer<State> movements(ModelPart root) {
        Map<OldBlade.Pose, KeyframeAnimation> poses = Map.of(
                OldBlade.Pose.SPINNING, OldBladeAnimations.SPIN.bake(root), OldBlade.Pose.STUCK, OldBladeAnimations.IDLE.bake(root),
                OldBlade.Pose.SHAKING, OldBladeAnimations.SHAKE.bake(root), OldBlade.Pose.FLYING, OldBladeAnimations.FLY.bake(root));
        return state -> poses.get(state.pose).apply(age(state), 1);
    }
}
