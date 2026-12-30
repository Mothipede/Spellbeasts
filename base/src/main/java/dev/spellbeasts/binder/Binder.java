package dev.spellbeasts.binder;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.FighterSounds;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.RandomizableContainer;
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
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What all Binders share: whom they fight, how strong they are, and how they sound. Players know them as the Archivists. They
 * hunt beasts, but leave players alone until one of them is hit. Then all of the same camp are after whoever did it, up to a
 * certain distance from their home.
 *
 * <p>In Peaceful they stay, because one of them may have a player's beast, but the game lets nobody attack a player there.
 */
public abstract class Binder extends Fighter {
    private static final FighterSounds SOUNDS = new FighterSounds(BinderSounds.AMBIENT, BinderSounds.HURT, BinderSounds.DEATH);
    /** How close a beast may come before a Binder attacks, in blocks. */
    private static final double NOTICE_RANGE = 20;
    /** How far from his home he follows somebody. */
    private static final int FOLLOWS = 40;
    /** How far away the others hear that one of them was hit. */
    private static final int HEARS = 48;

    /** What they lock up. */
    private static final Set<ResourceKey<LootTable>> STORES = Set.of(BinderLoot.CAMP, BinderLoot.HOLD);
    /** How far from their stores their home can be. */
    private static final int STORES_WITHIN = 24;

    /** Whether he attacks every player he sees, for places that mean to keep everyone out. */
    private boolean isOnGuard;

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

            /** He gives up once he is too far from home. */
            @Override
            public boolean canContinueToUse() {
                return (!hasHome() || getHomePosition().closerThan(blockPosition(), FOLLOWS)) && super.canContinueToUse();
            }
        });
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true,
                (target, level) -> isOnGuard && target.closerThan(this, NOTICE_RANGE)).setUnseenMemoryTicks(REMEMBERS));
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

    /** Makes him attack every player he sees. */
    public final void standGuard() {
        isOnGuard = true;
    }

    /** Whoever hits one of them has all of them to deal with. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && source.getEntity() instanceof LivingEntity attacker && !(attacker instanceof Binder)) {
            for (Binder other : level.getEntitiesOfClass(Binder.class, getBoundingBox().inflate(HEARS), this::sharesHome)) {
                other.setLastHurtByMob(attacker);
            }
        }
        return hurt;
    }

    /** Whether this belongs to a camp or a hold with someone left to guard it. Nobody has opened it yet, or it has no loot table. */
    public static boolean areGuarding(RandomizableContainer chest) {
        ResourceKey<LootTable> loot = chest.getLootTable();
        BlockPos pos = chest.getBlockPos();
        return loot != null && STORES.contains(loot) && chest.getLevel() instanceof ServerLevel level
                && !level.getEntitiesOfClass(Binder.class, new AABB(pos).inflate(FOLLOWS + STORES_WITHIN),
                        binder -> binder.isAlive() && binder.hasHome() && binder.getHomePosition().closerThan(pos, STORES_WITHIN)).isEmpty();
    }

    private boolean sharesHome(Binder other) {
        return other != this && other.isAlive() && other.getHomePosition().equals(getHomePosition());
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
    protected void playStepSound(BlockPos pos, BlockState state) {
        super.playStepSound(pos, state);
        playSound(BinderSounds.STEP, 0.25F, 1);
    }

    // Saving

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("OnGuard", isOnGuard);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        isOnGuard = input.getBooleanOr("OnGuard", false);
    }

    @Override
    protected FighterSounds sounds() {
        return SOUNDS;
    }
}
