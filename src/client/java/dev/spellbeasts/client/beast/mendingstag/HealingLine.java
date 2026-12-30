package dev.spellbeasts.client.beast.mendingstag;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.spellbeasts.beast.mendingstag.MendingStagModule;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * A thin green tendril from a hind to her stag. Bright beads run along it towards the one being healed. Drawn like a
 * vanilla lead, so shader packs know what to do with it.
 */
final class HealingLine {
    private static final int STEPS = 32;
    private static final float HALF_WIDTH = 0.03F;
    /** Blocks between two beads, and how far they move in a tick. */
    private static final float BEAD_DISTANCE = 2.5F;
    private static final float BEAD_SPEED = 0.22F;
    private static final int BEAD_COLOR = 0xFFE4FFD0;
    private static final int LINE_COLOR = ARGB.scaleRGB(ARGB.opaque(MendingStagModule.GREEN), 0.7F);

    /**
     * @param startHeight where it leaves the hind, above her feet
     * @param end         where it arrives, seen from her feet
     */
    static void submit(PoseStack poseStack, SubmitNodeCollector collector, float startHeight, Vec3 end, float age) {
        float length = (float) end.length();
        collector.submitCustomGeometry(poseStack, RenderTypes.leash(), (pose, buffer) -> {
            // Two bands at right angles, there and back in one strip, so that it is as wide from every side.
            for (int i = 0; i <= STEPS; i++) {
                addPair(pose, buffer, startHeight, end, length, age, i, true);
            }
            for (int i = STEPS; i >= 0; i--) {
                addPair(pose, buffer, startHeight, end, length, age, i, false);
            }
        });
    }

    /** One step along the line: a point on each edge of the band. */
    private static void addPair(PoseStack.Pose pose, VertexConsumer buffer, float startHeight, Vec3 end, float length, float age,
                                int step, boolean upright) {
        float part = (float) step / STEPS;
        float x = (float) end.x * part;
        float z = (float) end.z * part;
        // It hangs a little, and sways.
        float sag = 4 * part * (1 - part);
        float y = Mth.lerp(part, startHeight, (float) end.y) - sag * (0.35F + 0.08F * Mth.sin(age * 0.12F));

        float bead = Mth.frac((part * length - age * BEAD_SPEED) / BEAD_DISTANCE);
        float glow = Math.max(0, 1 - Math.abs(bead - 0.5F) * 5);
        int color = ARGB.srgbLerp(glow, LINE_COLOR, BEAD_COLOR);
        float half = HALF_WIDTH * (1 + glow);

        float flat = (float) Math.max(end.horizontalDistance(), 0.01);
        float sideX = upright ? 0 : (float) -end.z / flat * half;
        float sideZ = upright ? 0 : (float) end.x / flat * half;
        float up = upright ? half : 0;
        buffer.addVertex(pose, x - sideX, y - up, z - sideZ).setColor(color).setLight(LightCoordsUtil.FULL_BRIGHT);
        buffer.addVertex(pose, x + sideX, y + up, z + sideZ).setColor(color).setLight(LightCoordsUtil.FULL_BRIGHT);
    }

    private HealingLine() {
    }
}
