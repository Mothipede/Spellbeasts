package dev.spellbeasts.boss;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * A player who never stands still and never looks at what the creature is about to do. An attack that only works on somebody
 * who waits for it hits nobody who moves like this.
 */
public final class Runner {
    /** The three ways in which people move in a fight. */
    public enum Way {
        /** Round and round the creature, a few blocks away from it. */
        CIRCLES,
        /** Straight away from it as far as the ground reaches, and then on across the whole ground in long straight lines. */
        RUNS_AWAY,
        /** Left and right in front of it, never for long. */
        STRAFES
    }

    private static final double CIRCLE = 5;
    /** How long it goes to one side, in ticks. Sometimes shorter than a wind-up and sometimes longer, so nothing can count on it. */
    private static final int SHORTEST_STRAFE = 8;
    private static final int LONGEST_STRAFE = 24;
    /** Far enough from one edge to the other, but never along the same line twice. In radians. */
    private static final float ACROSS = 2.5F;

    private final ServerPlayer player;
    private final Legs legs;
    private final Way way;
    private final Vec3 middle;
    private final double radius;
    /** Which way round, or to which side: 1 or -1. */
    private int side = 1;
    private int ticksToTurn;
    /** How long something has been in the way. */
    private int stuckFor;
    /** Where on the edge a straight run ends. Null before the first one. */
    private Vec3 goal;

    /**
     * @param middle of the ground it may use
     * @param radius of that ground
     */
    public Runner(ServerPlayer player, Way way, Vec3 middle, double radius) {
        this.player = player;
        legs = new Legs(player);
        this.way = way;
        this.middle = middle;
        this.radius = radius;
    }

    /** One tick of running. Call it every tick, with the creature that it fights. */
    public void tick(Entity foe) {
        Vec3 next = switch (way) {
            case CIRCLES -> roundIt(foe);
            case RUNS_AWAY -> straightOn(foe);
            case STRAFES -> sideways(foe);
        };
        Vec3 before = player.position();
        walkTo(next);
        stuckFor = player.position().subtract(before).horizontalDistance() < 0.05 ? stuckFor + 1 : 0;
        if (stuckFor > 4) {
            // A pillar. Nobody runs on against it.
            side = -side;
            goal = null;
            stuckFor = 0;
        }
        if (way == Way.STRAFES) {
            // Whoever strafes keeps an eye on it.
            player.lookAt(EntityAnchorArgument.Anchor.EYES, foe.getEyePosition());
        }
    }

    /** One tick towards this place, for a test that knows better than to run on. It looks where it goes. */
    public void walkTo(Vec3 place) {
        Vec3 before = player.position();
        Vec3 ahead = place.subtract(before);
        player.setYRot((float) Math.toDegrees(Mth.atan2(-ahead.x, ahead.z)));
        player.setYHeadRot(player.getYRot());
        legs.walkTo(place, 0, false);
        // A client tells the server this, and creatures that aim ahead go by it.
        player.setKnownMovement(player.position().subtract(before));
    }

    private Vec3 roundIt(Entity foe) {
        Vec3 out = awayFrom(foe);
        Vec3 next = foe.position().add(out.yRot(side * 0.4F).scale(CIRCLE));
        if (isOutside(next) && player.position().distanceTo(inside(next)) < 1) {
            // The edge is in the way, so back round the other side.
            side = -side;
        }
        return inside(next);
    }

    private Vec3 straightOn(Entity foe) {
        if (goal == null) {
            goal = edgeTowards(awayFrom(foe));
        } else if (player.position().subtract(goal).horizontalDistance() < 1) {
            side = -side;
            goal = edgeTowards(goal.subtract(middle).multiply(1, 0, 1).normalize().yRot(side * ACROSS));
        }
        return goal;
    }

    private Vec3 sideways(Entity foe) {
        if (--ticksToTurn <= 0) {
            side = -side;
            ticksToTurn = Mth.nextInt(player.getRandom(), SHORTEST_STRAFE, LONGEST_STRAFE);
        }
        Vec3 out = awayFrom(foe);
        // Mostly to the side, and a little nearer or farther, to stay about as far away as one stands in a fight.
        double nearer = Math.clamp(player.position().subtract(foe.position()).horizontalDistance() - CIRCLE, -1, 1);
        return inside(player.position().add(out.yRot(side * Mth.HALF_PI).scale(3)).subtract(out.scale(nearer)));
    }

    private Vec3 awayFrom(Entity foe) {
        Vec3 away = player.position().subtract(foe.position()).multiply(1, 0, 1);
        return away.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : away.normalize();
    }

    private Vec3 edgeTowards(Vec3 direction) {
        return middle.add(direction.scale(radius));
    }

    private boolean isOutside(Vec3 place) {
        return place.subtract(middle).horizontalDistance() > radius;
    }

    private Vec3 inside(Vec3 place) {
        return isOutside(place) ? edgeTowards(place.subtract(middle).multiply(1, 0, 1).normalize()) : place;
    }
}
