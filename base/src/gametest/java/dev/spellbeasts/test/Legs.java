package dev.spellbeasts.test;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/**
 * Walks, jumps and falls as a real player does. A test player does none of that by itself. How the last step ended is
 * remembered here, because the player forgets it in its next tick.
 */
public final class Legs {
    private static final double SPRINT = 0.28;
    // The game's own numbers for a player.
    private static final double JUMP = 0.42;
    private static final double GRAVITY = 0.08;
    private static final double DRAG = 0.98;
    /** A faster throw than this ends in a fall that hurts. Lower ones are left out. */
    private static final double HIGH_THROW = 0.75;

    private final ServerPlayer player;
    private double rise;
    private boolean isStanding;
    private boolean isBlocked;
    private Vec3 drift = Vec3.ZERO;

    public Legs(ServerPlayer player) {
        this.player = player;
    }

    /**
     * One tick at sprinting speed. Call it every tick, or the player hangs in the air.
     *
     * @param stopAt how far from the goal is near enough
     * @param jumps  whether to jump as soon as there is ground. In front of a step the player always does
     */
    public void walkTo(Vec3 goal, double stopAt, boolean jumps) {
        Vec3 way = goal.subtract(player.position()).multiply(1, 0, 1);
        double step = Math.clamp(way.length() - stopAt, 0, SPRINT);
        if (isStanding) {
            rise = jumps || isBlocked && step > 0 ? JUMP : -GRAVITY;
        }
        Vec3 before = player.position();
        // Not setPos, which would put the player into walls.
        player.move(MoverType.SELF, way.normalize().scale(step).add(0, rise, 0));
        // A client tells the server this, and creatures that aim ahead go by it.
        player.setKnownMovement(player.position().subtract(before));
        isStanding = player.verticalCollisionBelow;
        isBlocked = player.horizontalCollision;
        rise = (rise - GRAVITY) * DRAG;
        player.updateFallDistanceAndCheckFallDamageForClientControlledEntity(player.position().subtract(before), isStanding);
        // The player's own tick would add its fall to this one.
        player.setDeltaMovement(Vec3.ZERO);
    }

    /** Moves the player by the push of a blow or a gust, which a real client does by itself. Call it before {@link #walkTo}. */
    public void drift() {
        Vec3 push = player.getDeltaMovement().multiply(1, 0, 1);
        if (player.getDeltaMovement().y > HIGH_THROW) {
            rise = player.getDeltaMovement().y;
            isStanding = false;
        }
        player.setDeltaMovement(Vec3.ZERO);
        // It wears off as on any floor.
        drift = drift.scale(0.546).add(push);
        player.move(MoverType.SELF, drift);
    }

    public boolean isStanding() {
        return isStanding;
    }
}
