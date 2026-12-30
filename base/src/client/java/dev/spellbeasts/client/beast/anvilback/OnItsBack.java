package dev.spellbeasts.client.beast.anvilback;

import dev.spellbeasts.client.beast.BeastRenderState;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;

/** The open animation of the Anvilback begins and ends upside down. This fills in the way there and back. */
public final class OnItsBack {
    // Where the open animation holds the whole body, so that the ways meet it: pixels and degrees.
    private static final float UP = 10.8F;
    private static final float FORWARD = -6;
    private static final float TURN = 172 * Mth.DEG_TO_RAD;

    /**
     * Call it after all animations.
     *
     * @param whole  the part of that name
     * @param rolled how far it lies on its back, 0 to 1
     */
    public static void pose(ModelPart whole, BeastRenderState state, float rolled) {
        PartPose rest = whole.getInitialPose();
        if (state.isOpen && state.deathTime == 0) {
            whole.y = Mth.lerp(rolled, rest.y(), whole.y);
            whole.z = Mth.lerp(rolled, rest.z(), whole.z);
            whole.xRot *= rolled;
            whole.zRot *= rolled;
        } else if (rolled > 0) {
            whole.y = rest.y() - UP * rolled;
            whole.z = rest.z() + FORWARD * rolled;
            whole.zRot = TURN * rolled;
        }
    }

    private OnItsBack() {
    }
}
