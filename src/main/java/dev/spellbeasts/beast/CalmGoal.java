package dev.spellbeasts.beast;

import dev.spellbeasts.util.ModSounds;
import java.util.EnumSet;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * What a wild beast does in peace: it goes to its {@link Bait} and eats it, and sleeps through the morning. Meanwhile it
 * notices only who comes really near, so whoever is quiet gets a first blow.
 */
final class CalmGoal extends Goal {
    private static final int MEAL = 100;
    private static final int BITE = 10;
    /** So long it looks for a way to its bait. Then it has no more interest, as if it had eaten. */
    private static final int LONGEST_WALK = 60 * 20;
    private static final int FED_FOR = 5 * 60 * 20;
    private static final int UNEASY_FOR = 10 * 20;
    private static final int BREATH = 60;

    /** How near a player has to come before it notices them, in blocks. */
    private static final double HEARS_SNEAKING = 4;
    private static final double HEARS_WALKING = 10;
    private static final double HEARS_RUNNING = 16;

    private final BeastEntity beast;
    private @Nullable ItemEntity bait;
    private int walked;
    private int eaten;
    /** Game times until which it wants no more bait, and until which it stays awake. */
    private long fedUntil;
    private long uneasyUntil;

    CalmGoal(BeastEntity beast) {
        this.beast = beast;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Its bait lies here. It comes if it is hungry and at peace. */
    void smell(ItemEntity food) {
        if (bait() == null && isAtPeace() && beast.level().getGameTime() >= fedUntil) {
            bait = food;
            walked = 0;
            eaten = 0;
        }
    }

    /** The bait it is after, or null. */
    @Nullable ItemEntity bait() {
        if (bait != null && bait.isRemoved()) {
            bait = null;
        }
        return bait;
    }

    /** Somebody was noticed or has hit it: it looks up, and stays awake for a while. */
    void disturb() {
        bait = null;
        uneasyUntil = beast.level().getGameTime() + UNEASY_FOR;
        beast.setCalm(Calm.NONE);
    }

    private boolean isAtPeace() {
        return beast.getTarget() == null && !beast.isBorrowed() && !beast.isOpen() && beast.level().getGameTime() >= uneasyUntil;
    }

    @Override
    public boolean canUse() {
        return isAtPeace() && (bait() != null || beast.isTimeToSleep() && beast.onGround());
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        ServerLevel level = (ServerLevel) beast.level();
        ItemEntity food = bait();
        if (beast.tickCount % 5 == 0 && noticesSomeone(level)) {
            disturb();
        } else if (food != null && beast.getBoundingBox().inflate(1).intersects(food.getBoundingBox())) {
            eat(level, food);
        } else if (food != null) {
            goTo(food);
        } else if (beast.isTimeToSleep()) {
            sleep();
        }
    }

    @Override
    public void stop() {
        beast.getNavigation().stop();
        beast.setCalm(Calm.NONE);
    }

    private void goTo(ItemEntity food) {
        beast.setCalm(Calm.NONE);
        if (walked % 10 == 0) {
            beast.getNavigation().moveTo(food, 1);
        }
        if (++walked > LONGEST_WALK) {
            loseInterest();
        }
    }

    /** Takes one from the stack when it has finished. */
    private void eat(ServerLevel level, ItemEntity food) {
        beast.getNavigation().stop();
        beast.getLookControl().setLookAt(food);
        beast.setCalm(Calm.EATING);
        if (++eaten % BITE == 0) {
            beast.playSound(SoundEvents.GENERIC_EAT.value(), 0.6F, beast.getVoicePitch() * 0.8F);
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, food.getItem().getItem()),
                    food.getX(), food.getY(0.8), food.getZ(), 4, 0.1, 0.05, 0.1, 0.05);
        }
        if (eaten >= MEAL) {
            // A new stack, because clients aren't told when the old one changes.
            ItemStack left = food.getItem().copyWithCount(food.getItem().getCount() - 1);
            if (left.isEmpty()) {
                food.discard();
            } else {
                food.setItem(left);
            }
            loseInterest();
        }
    }

    private void loseInterest() {
        bait = null;
        fedUntil = beast.level().getGameTime() + FED_FOR;
    }

    private void sleep() {
        beast.getNavigation().stop();
        beast.setCalm(Calm.ASLEEP);
        if (beast.tickCount % BREATH == 0) {
            beast.playSound(ModSounds.BEAST_SLEEP, 1, beast.getVoicePitch());
        }
    }

    /** Whether it sees or hears a player near. In Peaceful it has nothing to fear. */
    private boolean noticesSomeone(ServerLevel level) {
        return level.getDifficulty() != Difficulty.PEACEFUL && level.players().stream().anyMatch(this::notices);
    }

    private boolean notices(ServerPlayer player) {
        double range = player.isShiftKeyDown() ? HEARS_SNEAKING : player.isSprinting() ? HEARS_RUNNING : HEARS_WALKING;
        return player.isAlive() && !player.isSpectator() && !player.isCreative() && beast.closerThan(player, range)
                && beast.getSensing().hasLineOfSight(player);
    }
}
