package dev.spellbeasts.client.bookwild;

import dev.spellbeasts.bookwild.SnowPuffBlock;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;

/** The white fog right before the eyes of somebody who stepped on a Snow Puff. It is there at once, and then it settles. */
public final class SnowDust {
    private static final Vector3fc COLOR = ARGB.vector3fFromRGB24(0xF3EFEA);
    private static final float START = -1, END = 2.5F;
    /** Ticks in which it settles at the end. */
    private static final float SETTLES = 20;

    private static float dust;

    private SnowDust() {
    }

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client ->
            dust = client.player == null ? 0 : Math.min(1, SnowPuffBlock.dustLeft(client.player) / SETTLES));
    }

    public static Vector3fc color(Vector3fc color) {
        return dust == 0 ? color : ARGB.srgbLerp(dust, color, COLOR);
    }

    /** The glow of the evening colors the fog on its side of the sky, but nothing shines through the dust. */
    public static Vector4fc glow(Vector4fc color) {
        return dust == 0 ? color : new Vector4f(color.x(), color.y(), color.z(), color.w() * (1 - dust));
    }

    public static float start(float distance) {
        return dust == 0 ? distance : Mth.lerp(dust, distance, Math.min(distance, START));
    }

    public static float end(float distance) {
        // Goes slowly at first, or it would be gone at once: most of the way is far off.
        float near = 1 - (1 - dust) * (1 - dust) * (1 - dust);
        return dust == 0 ? distance : Mth.lerp(near, distance, Math.min(distance, END));
    }
}
