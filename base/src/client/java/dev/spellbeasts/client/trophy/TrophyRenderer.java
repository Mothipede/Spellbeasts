package dev.spellbeasts.client.trophy;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.trophy.Trophy;
import dev.spellbeasts.trophy.TrophyBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Draws the small beast on a trophy. The plinth is an ordinary block model. */
final class TrophyRenderer implements BlockEntityRenderer<TrophyBlockEntity, TrophyRenderer.State> {
    /** The top of the plinth. */
    static final float PLINTH = 4 / 16F;
    /** Blocks that the largest side of its box may take up. Tails and wings may stand out a little. */
    private static final float ROOM = 0.62F;

    /** Ticks after which the movements of the small places begin anew: many times their length. */
    private static final int AGES = 72 * 1000;

    private final GreatTrophy great;

    TrophyRenderer(BlockEntityRendererProvider.Context context) {
        great = new GreatTrophy(context.entityModelSet());
    }

    /** What stands on a great one reaches far over its block. */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    static final class State extends BlockEntityRenderState {
        private @Nullable EntityRenderState figure;
        /** Only for a great one: it draws its own plinth. */
        private @Nullable Trophy great;
        private float age;
        private float scale;
        private float yRot;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(TrophyBlockEntity trophy, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(trophy, state, partialTicks, camera, breaking);
        BeastEntity beast = trophy.figure();
        state.figure = beast == null ? null : look(beast, partialTicks, state.lightCoords);
        state.great = trophy.trophy() != null && trophy.trophy().isGreat() ? trophy.trophy() : null;
        state.age = trophy.getLevel() == null ? 0 : trophy.getLevel().getGameTime() % AGES + partialTicks;
        state.scale = beast == null ? 1 : state.great == null ? scale(beast) : GreatTrophy.scale(beast);
        state.yRot = trophy.yRot();
    }

    static EntityRenderState look(BeastEntity beast, float partialTicks, int light) {
        EntityRenderState look = Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(beast, partialTicks);
        look.lightCoords = light;
        look.nameTag = null;
        return look;
    }

    static float scale(BeastEntity beast) {
        return ROOM / Math.max(beast.getBbWidth(), beast.getBbHeight());
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.great != null) {
            great.draw(state.great, state.age, state.yRot, state.lightCoords, poses, collector);
        }
        if (state.figure != null) {
            draw(state.figure, state.great == null ? PLINTH : GreatTrophy.TOP, state.scale, state.yRot, poses, collector, camera);
        }
    }

    /** In a block whose corner is at 0. */
    static void draw(EntityRenderState figure, float height, float scale, float yRot, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        poses.pushPose();
        poses.translate(0.5F, height, 0.5F);
        poses.rotateDegrees(Axis.YP, -yRot);
        poses.scale(scale, scale, scale);
        Minecraft.getInstance().getEntityRenderDispatcher().submit(figure, camera, 0, 0, 0, poses, collector);
        poses.popPose();
    }
}
