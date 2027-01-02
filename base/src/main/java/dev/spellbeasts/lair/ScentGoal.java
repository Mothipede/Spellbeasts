package dev.spellbeasts.lair;

import dev.spellbeasts.config.SpellbeastsConfig;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import org.jspecify.annotations.Nullable;

/** A dog on a walk with its owner smells a beast. It stops, stares at the way into the lair and growls. */
public final class ScentGoal extends Goal {
    private static final int SMELLS_WITHIN = 48;
    private static final int OWNER_WITHIN = 16;
    /** In ticks. */
    private static final int STARES = 40;
    private static final int RESTS = 300;

    private final TamableAnimal dog;
    private final Supplier<Optional<Holder<SoundEvent>>> growl;
    private @Nullable BlockPos entrance;
    private int nextAt;
    private int until;

    public ScentGoal(TamableAnimal dog, Supplier<Optional<Holder<SoundEvent>>> growl) {
        this.dog = dog;
        this.growl = growl;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (dog.tickCount < nextAt || !dog.isTame() || dog.isOrderedToSit() || dog.getTarget() != null || !SpellbeastsConfig.get().dogsSmellLairs
                || !(dog.level() instanceof ServerLevel level) || dog.getOwner() == null || !dog.getOwner().closerThan(dog, OWNER_WITHIN)) {
            return false;
        }
        // Looking for lairs isn't free, so it waits a while either way.
        nextAt = dog.tickCount + RESTS;
        BlockPos here = dog.blockPosition();
        entrance = LairKeeper.near(level, here, SMELLS_WITHIN).stream()
                .filter(lair -> !Lairs.isBeaten(level, lair) && !Lairs.hasReached(lair, here))
                .map(Lairs::entrance).min(Comparator.comparingDouble(here::distSqr)).orElse(null);
        return entrance != null;
    }

    @Override
    public boolean canContinueToUse() {
        return dog.tickCount < until && dog.getTarget() == null;
    }

    @Override
    public void start() {
        until = dog.tickCount + STARES;
        dog.getNavigation().stop();
        growl.get().ifPresent(sound -> dog.playSound(sound.value(), 1, dog.getVoicePitch()));
    }

    @Override
    public void tick() {
        // Along the ground, or it would stare at its paws where the lair is deep below.
        dog.getLookControl().setLookAt(entrance.getX() + 0.5, dog.getEyeY(), entrance.getZ() + 0.5);
    }
}
