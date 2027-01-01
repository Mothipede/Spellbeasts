package dev.spellbeasts.client.colosseum;

import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A galaxy far away, behind somebody who arrives at the colosseum. It is a flat disc that we see from the side: two arms wind
 * around a warm heart, and nothing is left of it at the edge. It stands still, and stays far from the stars close to the black hole.
 */
final class Galaxy {
    /** It is drawn in squares, each a third of a degree. */
    private static final float PIXEL = 1 / 3F;
    /** How many squares it is long and wide. */
    private static final int LONG = 228, WIDE = 84;
    static final int SQUARES = LONG * WIDE;
    /** Where its heart is, in degrees: how far to the left of north, how high, and how much it tilts. */
    private static final float LEFT = 184, UP = 33, TILT = 24;
    /** How flat the disc looks from here. 1 would be a circle. */
    private static final float FLATNESS = 0.26F;
    private static final int SHADES = 24;
    private static final int WARM = 0xFFFFECCD, BLUE = 0xFF7084CD, PURPLE = 0xFF9668B2;

    /** @return how many squares it took, because the dark ones are left out */
    static int add(BufferBuilder builder, float far) {
        Matrix4f place = new Matrix4f().rotateY(LEFT * Mth.DEG_TO_RAD).rotateX(UP * Mth.DEG_TO_RAD).rotateZ(TILT * Mth.DEG_TO_RAD);
        int squares = 0;
        for (int x = 0; x < LONG; x++) {
            for (int y = 0; y < WIDE; y++) {
                int color = color((2 * x + 1F) / LONG - 1, (2 * y + 1F - WIDE) / LONG);
                if (ARGB.alpha(color) == 0) {
                    continue;
                }
                squares++;
                addCorner(builder, place, far, x, y, color);
                addCorner(builder, place, far, x + 1, y, color);
                addCorner(builder, place, far, x + 1, y + 1, color);
                addCorner(builder, place, far, x, y + 1, color);
            }
        }
        return squares;
    }

    /** @param x along the galaxy, from -1 to 1 */
    private static int color(float x, float y) {
        float deep = y / FLATNESS;
        float away = Mth.sqrt(x * x + deep * deep);
        float winding = 2 * (float) Math.atan2(deep, x) - 6.5F * (float) Math.log(away + 0.08F);
        float arm = 0.5F + 0.5F * Mth.cos(winding);
        float clouds = 0.6F * noise(x * 9, deep * 6, 1) + 0.4F * noise(x * 22, deep * 14, 2);
        float heart = 0.75F * fade(x, y / 0.55F, 0.075F) + 0.5F * fade(x, y / 0.4F, 0.17F);
        float disc = (float) Math.exp(-away) * (0.2F + 0.95F * arm * (0.35F + 1.1F * clouds));
        // Dark dust follows the arms, most of it on the side that is closer to us.
        float dust = step(0.35F, 0.75F, 0.5F + 0.5F * Mth.cos(winding + 2.2F)) * step(0.08F, 0.2F, away) * (1 - step(0.5F, 0.85F, away));
        disc *= 1 - (y < 0 ? 0.55F : 0.25F) * dust;
        float light = (disc + 0.8F * heart) * (1 - step(0.4F, 1, away));
        float shade = (float) Math.round(Math.min(light, 1) * SHADES) / SHADES;
        int cold = ARGB.srgbLerp(noise(x * 5, deep * 3, 3), BLUE, PURPLE);
        return ARGB.color(Math.round(Math.min(shade * 0.95F, 0.85F) * 255), ARGB.srgbLerp(Math.min(heart * 1.1F, 1), cold, WARM));
    }

    private static void addCorner(BufferBuilder builder, Matrix4f place, float far, int x, int y, int color) {
        float right = (x - LONG / 2F) * PIXEL * Mth.DEG_TO_RAD, up = (y - WIDE / 2F) * PIXEL * Mth.DEG_TO_RAD;
        Vector3f at = place.transformPosition(new Vector3f(Mth.sin(right) * Mth.cos(up), Mth.sin(up), -Mth.cos(right) * Mth.cos(up)).mul(far));
        builder.addVertex(at.x, at.y, at.z).setUv(0, 0).setColor(color);
    }

    private static float fade(float x, float y, float size) {
        return (float) Math.exp(-Mth.sqrt(x * x + y * y) / size);
    }

    /** 0 before the one, 1 after the other, and smooth between them. */
    private static float step(float from, float to, float value) {
        return (float) Mth.smoothstep(Math.clamp((value - from) / (to - from), 0.0F, 1.0F));
    }

    /** Soft clouds, from 0 to 1. */
    private static float noise(float x, float y, int seed) {
        int left = Mth.floor(x), low = Mth.floor(y);
        float dx = (float) Mth.smoothstep(x - left), dy = (float) Mth.smoothstep(y - low);
        return Mth.lerp(dy, Mth.lerp(dx, dice(left, low, seed), dice(left + 1, low, seed)), Mth.lerp(dx, dice(left, low + 1, seed), dice(left + 1, low + 1, seed)));
    }

    private static float dice(int x, int y, int seed) {
        return RandomSource.create(Mth.getSeed(x, seed, y)).nextFloat();
    }

    private Galaxy() {
    }
}
