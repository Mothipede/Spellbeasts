package dev.spellbeasts.boss.grandmothershell;

import dev.spellbeasts.boss.Legs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** The way onto her back as a player has to take it: up on the kerb, and from there with a jump over the gap. */
final class Climbing {
    /** From the middle of a plate to its kerb. */
    private static final double KERB = 3;

    private final Legs legs;
    private final ServerPlayer player;
    private final GrandmotherShell boss;
    private final double floor;
    private boolean isKerbReached;

    /** @param floor the height of the floor of the hall */
    Climbing(Legs legs, ServerPlayer player, GrandmotherShell boss, double floor) {
        this.legs = legs;
        this.player = player;
        this.boss = boss;
        this.floor = floor;
    }

    /** One tick of the climb. Call it while she kneels and while she is open. */
    void tick() {
        double height = player.getY() - floor;
        if (legs.isStanding()) {
            // In the air the player goes on to where the jump was meant to end.
            isKerbReached = height > 0.5;
        }
        if (isKerbReached && boss.isOpen()) {
            legs.walkTo(boss.position(), 0.5, height < 1.5);
        } else {
            legs.walkTo(nearestKerb(), 0, false);
        }
    }

    private Vec3 nearestKerb() {
        Vec3 away = player.position().subtract(boss.position()).multiply(1, 0, 1);
        double distance = Math.max(Math.abs(away.x), Math.abs(away.z));
        return boss.position().add(distance < 0.01 ? new Vec3(0, 0, KERB) : away.scale(KERB / distance));
    }
}
