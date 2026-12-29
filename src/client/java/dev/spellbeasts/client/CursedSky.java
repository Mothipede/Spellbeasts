package dev.spellbeasts.client;

import dev.spellbeasts.beast.CursedNight;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.ARGB;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;

/**
 * Turns the horizon green-black while the player's night is cursed. It only changes the colours that the game draws its
 * sky with. Shader packs may paint their own sky, which is why there also are a bell and a text.
 */
public final class CursedSky {
    private static final int FADE_TICKS = 100;
    private static final Vector3fc SKY = ARGB.vector3fFromRGB24(0x04120A);
    private static final Vector3fc FOG = ARGB.vector3fFromRGB24(0x14331C);
    /** The glow where the sun went down. */
    private static final Vector4fc GLOW = new Vector4f(0.2F, 0.5F, 0.17F, 0.8F);

    /** From 0 to 1, so that the colour comes and goes slowly. */
    private static float strength;

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            LocalPlayer player = client.player;
            boolean cursed = player != null && player.hasAttached(CursedNight.CURSED);
            strength = Math.clamp(strength + (cursed ? 1F : -1F) / FADE_TICKS, 0F, 1F);
        });
    }

    public static Vector3fc sky(Vector3fc color) {
        return strength == 0 ? color : ARGB.srgbLerp(strength, color, SKY);
    }

    public static Vector3fc fog(Vector3fc color) {
        return strength == 0 ? color : ARGB.srgbLerp(strength, color, FOG);
    }

    public static Vector4fc glow(Vector4fc color) {
        return strength == 0 ? color : ARGB.srgbLerp(strength, color, GLOW);
    }

    private CursedSky() {
    }
}
