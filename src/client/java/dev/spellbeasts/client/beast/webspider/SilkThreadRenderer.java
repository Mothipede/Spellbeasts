package dev.spellbeasts.client.beast.webspider;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.beast.webspider.SilkThread;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Draws the thread: from the spider's front legs to the knot, and on to whoever it holds. */
final class SilkThreadRenderer extends EntityRenderer<SilkThread, SilkThreadRenderer.State> {
    /** Smaller than a flying ball, because whoever hangs on the thread looks right at it. */
    private static final float KNOT_SIZE = 0.6F;

    private final Silk silk;

    SilkThreadRenderer(EntityRendererProvider.Context context) {
        super(context);
        silk = new Silk(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SilkThread thread, State state, float partialTicks) {
        super.extractRenderState(thread, state, partialTicks);
        state.knot = new Vec3(0, thread.getBbHeight() / 2, 0);
        Vec3 at = thread.getPosition(partialTicks);
        Entity spider = thread.getOwner();
        state.spider = spider == null ? state.knot : SilkThread.handOf(spider, partialTicks).subtract(at);
        Entity held = thread.held();
        state.victim = held == null ? state.knot : SilkThread.chestOf(held, partialTicks).subtract(at);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        silk.submitThread(state.spider, state.knot, pose, collector, state.lightCoords);
        silk.submitThread(state.knot, state.victim, pose, collector, state.lightCoords);
        pose.pushPose();
        pose.translate(0, (float) state.knot.y, 0);
        pose.scale(KNOT_SIZE, KNOT_SIZE, KNOT_SIZE);
        silk.submitKnot(pose, collector, state.lightCoords);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    /** The thread is visible even when its knot is off the screen. */
    @Override
    protected boolean affectedByCulling(SilkThread thread) {
        return false;
    }

    /** What to draw in one frame. All places are seen from the entity's own. */
    static final class State extends EntityRenderState {
        private Vec3 spider = Vec3.ZERO;
        private Vec3 knot = Vec3.ZERO;
        private Vec3 victim = Vec3.ZERO;
    }
}
