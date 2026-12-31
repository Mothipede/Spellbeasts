package dev.spellbeasts.beast.thousandshard;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The way the back of a long body follows its front, like the wagons of a train. It is worked out on both sides from nothing but
 * where the front goes, so nothing has to be sent.
 */
public final class Trail {
    /** How far one joint bends, in degrees. */
    private static final float BENDS = 38;
    /** Further than this in one tick is no step. Then it lies straight again. */
    private static final double JUMP = 4;

    private final Vec3[] ends;
    private final float[] yaws;
    private final float[] before;

    Trail(int pieces) {
        ends = new Vec3[pieces];
        yaws = new float[pieces];
        before = new float[pieces];
    }

    /**
     * Pulls it along, once a tick.
     *
     * @param front  where the first piece hangs on
     * @param yaw    where whatever it hangs on looks
     * @param length of each piece, in blocks
     */
    void follow(Vec3 front, float yaw, double length) {
        boolean isNew = ends[0] == null || ends[0].distanceTo(front) > JUMP + length;
        Vec3 from = front;
        float ahead = yaw;
        for (int i = 0; i < ends.length; i++) {
            Vec3 way = isNew ? Vec3.directionFromRotation(0, yaw) : from.subtract(ends[i]);
            float wanted = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
            before[i] = yaws[i];
            yaws[i] = ahead + Math.clamp(Mth.wrapDegrees(wanted - ahead), -BENDS, BENDS);
            if (isNew) {
                before[i] = yaws[i];
            }
            from = from.subtract(Vec3.directionFromRotation(0, yaws[i]).scale(length));
            ends[i] = from;
            ahead = yaws[i];
        }
    }

    /** Where this piece ends. Null before the first tick. */
    Vec3 end(int piece) {
        return ends[piece];
    }

    /** Where this piece looks, in degrees. */
    public float yaw(int piece, float partialTicks) {
        return Mth.rotLerp(partialTicks, before[piece], yaws[piece]);
    }
}
