package dev.spellbeasts.boss;


/** An arena within a round wall. */
public abstract class RoundArenaPlan extends ArenaPlan {
    private static final int PILLARS = 12;

    protected RoundArenaPlan(int radius, int height) {
        super(radius, height);
    }

    @Override
    protected final boolean covers(double x, double z) {
        return x * x + z * z <= (radius + 0.5) * (radius + 0.5);
    }

    /** Whether this place is within the walls or in the ring of blocks that they are made of. */
    protected final boolean coversWall(int x, int z) {
        return covers(Math.max(Math.abs(x) - 1, 0), Math.max(Math.abs(z) - 1, 0));
    }

    /** Whether one of twelve pillars stands at this place in the wall. */
    protected static boolean isPillar(int x, int z) {
        double turn = Math.atan2(z, x) / Math.TAU * PILLARS;
        return Math.abs(turn - Math.round(turn)) < 0.14;
    }
}
