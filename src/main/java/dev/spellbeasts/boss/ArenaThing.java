package dev.spellbeasts.boss;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Something that a boss puts into its arena for one attack. An entity, so that every client draws it smoothly at the
 * right place. It does nothing by itself: the boss moves it and does the damage. When that attack ends, for whatever
 * reason, it goes away.
 */
public abstract class ArenaThing extends Entity {
    private @Nullable Boss boss;
    private @Nullable Attack attack;

    protected ArenaThing(EntityType<? extends ArenaThing> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Registers one kind of these, with a hitbox of this size. */
    public static <T extends ArenaThing> EntityType<T> register(String path, EntityType.EntityFactory<T> factory, float size) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id(path));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.of(factory, MobCategory.MISC)
                .sized(size, size).noSave().noSummon().noLootTable().fireImmune()
                // Every tick, so that it follows without jerks.
                .clientTrackingRange(4).updateInterval(1).build(key));
    }

    /** Ties it to the attack that is going on, and shows it. */
    public final void appear(Boss boss) {
        this.boss = boss;
        attack = boss.currentAttack();
        boss.level().addFreshEntity(this);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && (boss == null || !boss.isAlive() || boss.isRemoved() || boss.currentAttack() != attack)) {
            discard();
        }
    }

    /** The game would go by the tiny hitbox and hide it from a few blocks away. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double range = 64 * getViewScale();
        return distance < range * range;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    // Never saved: without its boss it means nothing.

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}