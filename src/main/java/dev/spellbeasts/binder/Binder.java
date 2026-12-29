package dev.spellbeasts.binder;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Fighter;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What all Binders share: whom they fight, how strong they are, and how they sound. They hunt players and beasts alike.
 *
 * <p>In Peaceful they stay, because one of them may have a player's beast, but the game lets nobody attack a player there.
 */
public abstract class Binder extends Fighter {
    /** How close someone may come before a Binder attacks, in blocks. */
    private static final double NOTICE_RANGE = 20;

    protected Binder(EntityType<? extends Binder> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 0.7));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.5));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, Binder.class) {
            /** The game only lets a mob answer attacks from inside its home. That would make archers further away safe. */
            @Override
            protected boolean canAttack(@Nullable LivingEntity target, TargetingConditions conditions) {
                return target != null && conditions.test(getServerLevel(mob), mob, target);
            }
        });
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true,
                (target, level) -> target.closerThan(this, NOTICE_RANGE)));
        // The game never picks a caged beast: those can't be hurt, and so don't count as enemies.
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, BeastEntity.class, true,
                (target, level) -> target.closerThan(this, NOTICE_RANGE)));
    }

    /** I to III in the normal world, III to V elsewhere. */
    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                                  EntitySpawnReason reason, @Nullable SpawnGroupData group) {
        if (hasNoLevel()) {
            int wild = BeastEntity.wildLevel(level, blockPosition());
            setBeastLevel(level.getLevel().dimension() == Level.OVERWORLD ? Math.min(wild, 3) : Math.clamp(wild, 3, 5));
        }
        return super.finalizeSpawn(level, difficulty, reason, group);
    }

    @Override
    protected boolean canStrike(LivingEntity victim) {
        return !(victim instanceof Binder);
    }

    /** The direction from this point to his target: along the aim, and as steep as it has to be. */
    protected final Vec3 towardsTarget(Vec3 from) {
        LivingEntity target = getTarget();
        if (target == null) {
            return aim();
        }
        double distance = Math.max(1, target.position().subtract(from).horizontalDistance());
        return aim().add(0, (target.getY(0.6) - from.y) / distance, 0).normalize();
    }

    /** Keeps running away from someone. Call it every tick. */
    protected final void runFrom(LivingEntity enemy) {
        if (tickCount % 10 == 0 || getNavigation().isDone()) {
            Vec3 away = DefaultRandomPos.getPosAway(this, 12, 5, enemy.position());
            if (away != null) {
                getNavigation().moveTo(away.x, away.y, away.z, 1);
            }
        }
    }

    /** Hurts someone with something he has thrown. */
    final void strikeWithShot(DamageSource source, LivingEntity victim, Attack attack) {
        if (level() instanceof ServerLevel level && canStrike(victim) && victim.hurtServer(level, source, damageOf(attack))) {
            onStrike(victim, attack);
        }
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return BinderSounds.AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return BinderSounds.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return BinderSounds.DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        super.playStepSound(pos, state);
        playSound(BinderSounds.STEP, 0.25F, 1);
    }
}
