package dev.spellbeasts.client.colosseum;

import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The soft band of light that one sees from a dark place on Earth, in clouds and with dark dust in its middle. It is behind somebody who
 * arrives at the colosseum, stands still, fades out at both ends and stays far from the black hole.
 */
final class MilkyWay {
    /** It is drawn in big pixels, as thick as the circles around the black hole. In degrees. */
    private static final float PIXEL = 0.75F;
    /** How many squares it is long and wide. */
    private static final int LONG = 160, WIDE = 48;
    static final int SQUARES = LONG * WIDE;
    /** Where its middle is, in degrees: how far to the left of north, how high, and how much it tilts. */
    private static final float LEFT = 184, UP = 33, TILT = 24;
    private static final int SHADES = 12;
    private static final int PURPLE = 0xFF5E5A96, TEAL = 0xFF4A7C90, BRIGHT = 0xFFF0E6EE;

    /** @return how many squares it took, because the dark ones are left out */
    static int add(BufferBuilder builder, float far) {
        Matrix4f place = new Matrix4f().rotateY(LEFT * Mth.DEG_TO_RAD).rotateX(UP * Mth.DEG_TO_RAD).rotateZ(TILT * Mth.DEG_TO_RAD);
        int squares = 0;
        for (int x = 0; x < LONG; x++) {
            for (int y = 0; y < WIDE; y++) {
                int color = color((x + 0.5F) * PIXEL, (y + 0.5F - WIDE / 2F) * PIXEL);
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

    /** Both in degrees, {@code across} from the middle line. */
    private static int color(float along, float across) {
        float clouds = 0.45F * noise(along / 14, across / 8, 1) + 0.3F * noise(along / 7, across / 4.5F, 2) + 0.25F * noise(along / 3.5F, across / 2.6F, 3);
        // It wanders a little, and is thicker in some places than in others.
        float off = across + 4 * (noise(along / 30, 0, 4) - 0.5F);
        float wide = 6 + 3 * noise(along / 24, 0, 5);
        float light = (float) Math.exp(-off * off / (wide * wide)) * (0.3F + 0.85F * clouds);
        float dust = (float) Math.exp(-Mth.square((off - 0.5F + 4 * (noise(along / 14, 0, 6) - 0.5F)) / 1.9F));
        light *= 1 - 0.65F * dust * noise(along / 10, across / 5, 7);
        // Brightest in its middle, and nothing is left of it at both ends.
        light *= (float) Math.pow(Mth.sin(along / (LONG * PIXEL) * Mth.PI), 1.5);
        float shade = Math.round(Math.min(light, 1) * SHADES) / (float) SHADES;
        int tint = ARGB.srgbLerp(Math.round(noise(along / 18, across / 10, 8) * 3) / 3F, PURPLE, TEAL);
        return ARGB.color(Math.round(shade * 190), ARGB.srgbLerp(shade, tint, BRIGHT));
    }

    private static void addCorner(BufferBuilder builder, Matrix4f place, float far, int x, int y, int color) {
        float right = (x - LONG / 2F) * PIXEL * Mth.DEG_TO_RAD, up = (y - WIDE / 2F) * PIXEL * Mth.DEG_TO_RAD;
        Vector3f at = place.transformPosition(new Vector3f(Mth.sin(right) * Mth.cos(up), Mth.sin(up), -Mth.cos(right) * Mth.cos(up)).mul(far));
        builder.addVertex(at.x, at.y, at.z).setUv(0, 0).setColor(color);
    }

    /** Soft clouds, from 0 to 1. */
    private static float noise(float along, float across, int seed) {
        // Turned, or one would see that the clouds are laid out in rows.
        float x = 0.8F * along - 0.6F * across, y = 0.6F * along + 0.8F * across;
        int left = Mth.floor(x), low = Mth.floor(y);
        float dx = (float) Mth.smoothstep(x - left), dy = (float) Mth.smoothstep(y - low);
        return Mth.lerp(dy, Mth.lerp(dx, dice(left, low, seed), dice(left + 1, low, seed)), Mth.lerp(dx, dice(left, low + 1, seed), dice(left + 1, low + 1, seed)));
    }

    private static float dice(int x, int y, int seed) {
        return RandomSource.create(Mth.getSeed(x, seed, y)).nextFloat();
    }

    private MilkyWay() {
    }
}
