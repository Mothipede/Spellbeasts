package dev.spellbeasts.mixin;

import dev.spellbeasts.lair.DogNavigation;
import dev.spellbeasts.lair.LairFear;
import dev.spellbeasts.lair.LairFearGoal;
import dev.spellbeasts.lair.ScentGoal;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariant;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tame wolves warn their owner of lairs, and never go into one. */
@Mixin(Wolf.class)
abstract class WolfMixin extends TamableAnimal implements LairFear.Dog {
    /** Made when it is first asked for, because the game asks for the goals before a wolf has any fields. */
    @Unique
    private @Nullable LairFear spellbeasts$lairFear;

    private WolfMixin(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
    }

    @Shadow
    private WolfSoundVariant.WolfSoundSet getSoundSet() {
        throw new AssertionError();
    }

    @Override
    public LairFear spellbeasts$lairFear() {
        if (spellbeasts$lairFear == null) {
            spellbeasts$lairFear = new LairFear(this);
        }
        return spellbeasts$lairFear;
    }

    @Override
    public Optional<Holder<SoundEvent>> spellbeasts$growl() {
        return getSoundSet().growlSound();
    }

    /** Before it follows its owner, which is 6, and after everything about fighting. */
    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void spellbeasts$fearLairs(CallbackInfo info) {
        goalSelector.addGoal(5, new LairFearGoal(this));
        goalSelector.addGoal(5, new ScentGoal(this, this::spellbeasts$growl));
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void spellbeasts$stayOutside(CallbackInfo info) {
        if (isAlive() && level() instanceof ServerLevel level) {
            spellbeasts$lairFear().tick(level);
        }
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new DogNavigation(this, level);
    }

    @Override
    public void tryToTeleportToOwner() {
        if (spellbeasts$lairFear().mayComeToOwner()) {
            super.tryToTeleportToOwner();
        }
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return super.canAttack(target) && spellbeasts$lairFear().mayAttack(target);
    }
}
