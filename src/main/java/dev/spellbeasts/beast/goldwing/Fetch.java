package dev.spellbeasts.beast.goldwing;

import dev.spellbeasts.util.Later;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;

/** Makes items on the ground come to a player. */
final class Fetch {
    private static final double SPEED = 0.7;
    private static final int LONGEST_FLIGHT = 80;
    private static final int STEP = 2;

    /** Whether the item may be moved: nobody has just dropped it, the player didn't throw it away, and it isn't flying already. */
    static boolean isFree(ItemEntity item, ServerPlayer player) {
        return item.isAlive() && !item.hasPickUpDelay() && item.getOwner() != player
                && item.getDeltaMovement().lengthSqr() < SPEED * SPEED / 2;
    }

    /** Gives it one gentle push towards the player. */
    static void nudge(ItemEntity item, ServerPlayer player) {
        push(item, player, 0.3);
    }

    /** Lets it fly all the way to the player. */
    static void bring(ItemEntity item, ServerPlayer player) {
        fly(item, player, LONGEST_FLIGHT);
    }

    /** One push, and the next ones a little later, until it is there. */
    private static void fly(ItemEntity item, ServerPlayer player, int ticksLeft) {
        if (!item.isAlive() || !player.isAlive() || player.isRemoved() || item.level() != player.level() || item.distanceTo(player) < 1.2) {
            return;
        }
        if (ticksLeft <= 0) {
            // Something was in the way, so it takes the last bit at once.
            item.snapTo(player.position());
            return;
        }
        push(item, player, SPEED);
        if (ticksLeft % 4 == 0) {
            GoldwingPower.glitter((ServerLevel) item.level(), item.position(), 1, 0.05);
        }
        Later.run(STEP, () -> fly(item, player, ticksLeft - STEP));
    }

    /** A bit upwards as well, so that it gets over small steps. */
    private static void push(ItemEntity item, ServerPlayer player, double speed) {
        Vec3 way = player.position().add(0, 0.8, 0).subtract(item.position());
        item.setDeltaMovement(way.normalize().scale(Math.min(speed, way.length())).add(0, 0.08, 0));
        item.needsSync = true;
    }

    private Fetch() {
    }
}
