package dev.spellbeasts.test;

import dev.spellbeasts.beast.GroundMark;
import dev.spellbeasts.boss.Show;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What a skilled player sees of the big attacks of bosses: waves and chains to jump over, and marks, blades and whirlwinds to get
 * away from. They only see what has shown for a moment.
 */
final class FloorReader {
    private static final double SPRINT = 0.28;
    /** How far ahead they think, in ticks. */
    private static final int THINKS_AHEAD = 16;
    /** A jump begins this many ticks before the wave is there. */
    private static final int JUMPS_BEFORE = 4;
    private static final int WAYS = 12;

    private final ServerPlayer player;
    private final List<Show> shows;
    private final List<GroundMark> marks;

    FloorReader(ServerPlayer player, int late) {
        this.player = player;
        AABB around = player.getBoundingBox().inflate(40, 8, 40);
        shows = player.level().getEntitiesOfClass(Show.class, around, show -> show.tickCount >= Math.min(late, show.life() / 3));
        marks = player.level().getEntitiesOfClass(GroundMark.class, around, mark -> mark.tickCount >= late);
    }

    boolean isTimeToJump() {
        return shows.stream().anyMatch(show -> {
            Vec3 to = player.position().subtract(show.position()).multiply(1, 0, 1);
            if (to.length() > show.size() + 0.6) {
                return false;
            }
            if (show.kind() == Show.Kind.WAVE) {
                double arrives = to.length() / show.size() * show.life() - show.tickCount;
                return arrives >= -1 && arrives <= JUMPS_BEFORE && isWithin(to, show.getYRot(), show.wide());
            }
            if (show.kind() == Show.Kind.CHAIN) {
                float now = show.chainYaw(show.tickCount);
                float soon = show.chainYaw(show.tickCount + JUMPS_BEFORE);
                return isWithin(to, (now + soon) / 2, Math.abs(soon - now) / 2 + 8);
            }
            return false;
        });
    }

    /** This goal, or if the way there leads into something, a place where it doesn't. */
    Vec3 safeWay(Vec3 goal) {
        Vec3 way = goal.subtract(player.position()).multiply(1, 0, 1);
        double usual = danger(way.length() < 0.3 ? Vec3.ZERO : way.normalize());
        if (usual == 0) {
            return goal;
        }
        Vec3 best = goal;
        double least = usual;
        for (int i = 0; i < WAYS; i++) {
            Vec3 other = Vec3.directionFromRotation(0, 360F / WAYS * i);
            double danger = danger(other);
            if (danger < least) {
                least = danger;
                best = player.position().add(other.scale(4));
            }
        }
        return best;
    }

    /** How often, and how soon, whoever runs this way is hit. */
    private double danger(Vec3 way) {
        double sum = 0;
        for (GroundMark mark : marks) {
            int left = (int) Math.ceil(mark.left(mark.tickCount));
            Vec3 then = player.position().add(way.scale(SPRINT * Math.max(0, left)));
            double inside = mark.radius() + 0.5 - then.subtract(mark.position()).horizontalDistance();
            sum += left <= THINKS_AHEAD * 2 && inside > 0 ? 1 + inside : 0;
        }
        for (Show show : shows) {
            if (show.kind() != Show.Kind.SLASH && show.kind() != Show.Kind.TWISTER && show.kind() != Show.Kind.ECHO) {
                continue;
            }
            for (int tick = 1; tick <= THINKS_AHEAD && show.tickCount + tick <= show.life(); tick++) {
                Vec3 blade = show.position().add(show.way().scale(show.size() * (show.tickCount + tick) / show.life()));
                if (player.position().add(way.scale(SPRINT * tick)).subtract(blade).horizontalDistance() < show.wide() + 0.5) {
                    sum += 1;
                    break;
                }
            }
        }
        return sum;
    }

    private static boolean isWithin(Vec3 to, float yaw, float degrees) {
        float there = (float) Math.toDegrees(Mth.atan2(-to.x, to.z));
        return degrees >= 180 || Math.abs(Mth.wrapDegrees(there - yaw)) <= degrees;
    }
}
