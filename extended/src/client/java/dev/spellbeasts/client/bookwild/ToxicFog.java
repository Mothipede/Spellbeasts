package dev.spellbeasts.client.bookwild;

import dev.spellbeasts.bookwild.CaveSpores;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Vector3fc;

/**
 * The dark green fog in the caves of the Rune Wilds, which shows that the air there is toxic. It rolls in on the way down, and
 * beside a flame it draws back, so that a pocket of clear air is left with the fog all around it.
 */
public final class ToxicFog {
    private static final Vector3fc COLOR = ARGB.vector3fFromRGB24(0x22381A);
    /** Blocks to where it starts and to where nothing can be seen any more, in the toxic air and beside a flame. */
    private static final float START = -4, END = 30, POCKET_START = 7, POCKET_END = 44;
    private static final float ROLLS_IN = 1 / 50F, DRAWS_BACK = 1 / 25F;

    /** How much fog there is, and how much of it has drawn back, both from 0 to 1. */
    private static float fog, pocket;

    private ToxicFog() {
    }

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            LocalPlayer player = client.player;
            CaveSpores.Air air = player == null ? CaveSpores.Air.CLEAN : CaveSpores.air(player);
            fog = player == null ? 0 : Mth.approach(fog, air == CaveSpores.Air.CLEAN ? 0 : 1, ROLLS_IN);
            pocket = Mth.approach(pocket, air == CaveSpores.Air.BESIDE_FLAME ? 1 : 0, DRAWS_BACK);
        });
    }

    public static Vector3fc color(Vector3fc color) {
        return fog == 0 ? color : ARGB.srgbLerp(fog, color, COLOR);
    }

    public static float start(float distance) {
        return fog == 0 ? distance : Mth.lerp(fog, distance, Mth.lerp(pocket, START, POCKET_START));
    }

    public static float end(float distance) {
        // From far away it comes closer fast at first, or nothing would be seen of it for most of the time.
        float near = 1 - (1 - fog) * (1 - fog) * (1 - fog);
        return fog == 0 ? distance : Mth.lerp(near, distance, Math.min(distance, Mth.lerp(pocket, END, POCKET_END)));
    }
}
