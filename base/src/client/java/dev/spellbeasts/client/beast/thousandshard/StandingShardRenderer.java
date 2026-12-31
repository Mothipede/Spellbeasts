package dev.spellbeasts.client.beast.thousandshard;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.thousandshard.StandingShard;
import dev.spellbeasts.client.ThingRenderer;
import java.util.function.Consumer;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;

/** Draws a crystal that stands in the ground. */
final class StandingShardRenderer extends ThingRenderer<StandingShard, StandingShardRenderer.State> {
    private static final String[] SKINS = {"standing_shard", "standing_shard_b", "standing_shard_rare"};
    /** How fast it falls and how long it is, in blocks. */
    private static final float PER_TICK = 1.6F;
    private static final float LONG = 1.6F;
    private static final long GROWN = 1000;
    private static final float SMALL = 0.45F;

    StandingShardRenderer(EntityRendererProvider.Context context) {
        super(context, new Model<>(context.bakeLayer(ThousandshardClientModule.SHARD_LAYER), StandingShardRenderer::movements));
        shadowRadius = 0.4F;
    }

    /** One crystal in one frame. */
    static final class State extends EntityRenderState {
        private int skin;
        private boolean isSmall;
        private boolean isRinging;
        private float yaw;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(StandingShard shard, State state, float partialTicks) {
        super.extractRenderState(shard, state, partialTicks);
        state.skin = shard.skin();
        state.isSmall = shard.isSmall();
        state.isRinging = shard.isRinging();
        state.yaw = shard.getYRot();
    }

    @Override
    protected void place(State state, PoseStack pose) {
        pose.rotateDegrees(Axis.YP, state.yaw);
        float falls = StandingShard.FALLS - state.ageInTicks;
        if (state.isSmall) {
            pose.scale(SMALL, SMALL, SMALL);
        } else if (falls > 0) {
            // Down out of the air, with its point first.
            pose.translate(0, falls * PER_TICK + LONG, 0);
            pose.rotateDegrees(Axis.XP, 180);
        }
    }

    private static Identifier picture(String name) {
        return Spellbeasts.id("textures/entity/standing_shard/" + name + ".png");
    }

    @Override
    protected Identifier skin(State state) {
        return picture(SKINS[state.skin]);
    }

    @Override
    protected Identifier glow(State state) {
        return picture(SKINS[state.skin] + "_glow");
    }

    private static Consumer<State> movements(ModelPart root) {
        KeyframeAnimation grow = StandingShardAnimations.GROW.bake(root);
        KeyframeAnimation ring = StandingShardAnimations.IDLE.bake(root);
        return state -> {
            grow.apply(state.isSmall ? age(state) : GROWN, 1);
            if (state.isRinging) {
                ring.apply(age(state), 1);
            }
        };
    }
}
