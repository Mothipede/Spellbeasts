package dev.spellbeasts.beast;

import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * The owner of a lair sleeps through the morning. Meanwhile it notices only who comes really near, so whoever is quiet gets a
 * first blow.
 */
final class SleepGoal extends Goal {
    private static final int UNEASY_FOR = 10 * 20;

    /** How near a player has to come before it notices them, in blocks. */
    private static final double HEARS_SNEAKING = 4;
    private static final double HEARS_WALKING = 10;
    private static final double HEARS_RUNNING = 16;

    private final BeastEntity beast;
    private final ExtendedBeast self;
    /** The game time until which it stays awake. */
    private long uneasyUntil;

    SleepGoal(BeastEntity beast, ExtendedBeast self) {
        this.beast = beast;
        this.self = self;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Somebody was noticed or has hit it: it looks up, and stays awake for a while. */
    void disturb() {
        uneasyUntil = beast.level().getGameTime() + UNEASY_FOR;
        beast.setCalm(Calm.NONE);
    }

    @Override
    public boolean canUse() {
        return beast.getTarget() == null && !beast.isBorrowed() && !beast.isOpen() && beast.level().getGameTime() >= uneasyUntil
                && self.isTimeToSleep();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (beast.tickCount % 5 == 0 && ((ServerLevel) beast.level()).players().stream().anyMatch(this::notices)) {
            disturb();
        } else {
            beast.getNavigation().stop();
            beast.setCalm(Calm.ASLEEP);
        }
    }

    @Override
    public void stop() {
        beast.getNavigation().stop();
        beast.setCalm(Calm.NONE);
    }

    /** How near is near enough depends on how the player moves. */
    private boolean notices(ServerPlayer player) {
        double range = player.isShiftKeyDown() ? HEARS_SNEAKING : player.isSprinting() ? HEARS_RUNNING : HEARS_WALKING;
        return player.isAlive() && !player.isSpectator() && !player.isCreative() && beast.closerThan(player, range)
                && beast.getSensing().hasLineOfSight(player);
    }
}
