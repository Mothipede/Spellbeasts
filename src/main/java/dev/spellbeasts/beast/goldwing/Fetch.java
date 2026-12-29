package dev.spellbeasts.beast.goldwing;

import dev.spellbeasts.util.Later;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Makes items on the ground come to a player. */
final class Fetch {
    private static final double SPEED = 0.7;
    private static final int LONGEST_FLIGHT = 80;
    private static final int STEP = 2;
    private static final int RESERVED = 30 * 20;
    private static final String LOST_BY = "spellbeasts.lost_by.";

    /** Whether the item may be moved: the player has room for it, it is meant for nobody else, and it isn't flying already. */
    static boolean isFree(ItemEntity item, ServerPlayer player) {
        Inventory inventory = player.getInventory();
        return item.isAlive() && !item.hasPickUpDelay() && !isReserved(item, player)
                && item.getDeltaMovement().lengthSqr() < SPEED * SPEED / 2
                && (inventory.getFreeSlot() >= 0 || inventory.getSlotWithRemainingSpace(item.getItem()) >= 0);
    }

    /**
     * What the player threw away stays there. What another player threw, or lost by dying, stays for half a minute: long
     * enough for a gift to be picked up, and for the dead to come back.
     */
    private static boolean isReserved(ItemEntity item, ServerPlayer player) {
        if (item.getOwner() == player) {
            return true;
        }
        return item.getAge() < RESERVED && (item.getOwner() instanceof Player || item.entityTags().stream()
                .anyMatch(tag -> tag.startsWith(LOST_BY) && !tag.equals(LOST_BY + player.getUUID())));
    }

    /** Remembers whose things these are when a player has just died. The game itself doesn't. */
    static void reserveDrops(LivingEntity dead) {
        if (dead instanceof ServerPlayer player) {
            player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(1), item -> item.tickCount == 0)
                    .forEach(item -> item.addTag(LOST_BY + player.getUUID()));
        }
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
