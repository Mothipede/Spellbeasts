package dev.spellbeasts.power;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import org.jspecify.annotations.Nullable;

/**
 * One use of the attack button. The game forgets how far it was charged before it deals the damage, so this is what the damage
 * asks. Server thread only.
 *
 * @param target whom the player attacks. Everyone else is only hit by the sweep
 * @param charge how far it was charged, 0 to 1
 */
public record Swing(Entity target, float charge) {
    private static @Nullable Swing now;

    /** Called around {@code Player.attack}. */
    public static void around(ServerPlayer player, Entity target, Runnable attack) {
        Swing before = now;
        // The dragon is hit at one of its parts, but hurt as a whole.
        now = new Swing(target instanceof EnderDragonPart part ? part.parentMob : target, player.getAttackStrengthScale(0.5F));
        try {
            attack.run();
        } finally {
            now = before;
        }
    }

    /** The attack that is landing right now, or null. */
    public static @Nullable Swing now() {
        return now;
    }

    /** How far the attack that is landing right now was charged. Anything but an attack counts in full. */
    public static float chargeNow() {
        return now == null ? 1 : now.charge;
    }
}
