package dev.spellbeasts.client;

import dev.spellbeasts.beast.CursedNight;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;

/**
 * Makes it night in the Rune Wilds while the night is cursed, where it is late afternoon otherwise: the sun goes down, the stars come
 * out, and the sky turns green-black. It only changes the values that the game draws its sky and its light with. Shader packs may
 * paint their own sky, which is why there also is a bell.
 */
public final class CursedSky {
    private static final int FADE_TICKS = 160;
    private static final Vector3fc SKY = ARGB.vector3fFromRGB24(0x04120A);
    private static final Vector3fc FOG = ARGB.vector3fFromRGB24(0x0B2112);
    /** The glow where the sun went down. */
    private static final Vector4fc GLOW = new Vector4f(0.1F, 0.32F, 0.11F, 0.6F);
    private static final Vector4fc CLOUDS = new Vector4f(0.08F, 0.2F, 0.11F, 0.7F);
    private static final Vector3fc LIGHT = ARGB.vector3fFromRGB24(0x7FB58A);
    private static final Vector3fc SHADE = ARGB.vector3fFromRGB24(0x1E2A20);
    /** How much of the light of the sky is left. */
    private static final float DARK = 0.22F;
    /** Degrees that the sun goes down and the moon comes up. */
    private static final float TURN = 88;
    private static final float STARS = 0.5F;

    /** From 0 to 1, so that it comes and goes slowly. */
    private static float strength;

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            LocalPlayer player = client.player;
            boolean cursed = player != null && player.hasAttached(CursedNight.CURSED);
            strength = Mth.approach(strength, cursed ? 1 : 0, 1F / FADE_TICKS);
        });
    }

    public static Vector3fc sky(Vector3fc color) {
        return fade(color, SKY);
    }

    public static Vector3fc fog(Vector3fc color) {
        return fade(color, FOG);
    }

    public static Vector3fc light(Vector3fc color) {
        return fade(color, LIGHT);
    }

    public static Vector3fc shade(Vector3fc color) {
        return fade(color, SHADE);
    }

    public static Vector4fc glow(Vector4fc color) {
        return strength == 0 ? color : ARGB.srgbLerp(strength, color, GLOW);
    }

    public static Vector4fc clouds(Vector4fc color) {
        return strength == 0 ? color : ARGB.srgbLerp(strength, color, CLOUDS);
    }

    public static float brightness(float factor) {
        return Mth.lerp(strength, factor, factor * DARK);
    }

    public static float stars(float brightness) {
        return Mth.lerp(strength, brightness, STARS);
    }

    /** Slowly at first and at last. */
    public static float turned(float angle) {
        return angle + TURN * strength * strength * (3 - 2 * strength);
    }

    private static Vector3fc fade(Vector3fc from, Vector3fc to) {
        return strength == 0 ? from : ARGB.srgbLerp(strength, from, to);
    }

    private CursedSky() {
    }
}
