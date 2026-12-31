package dev.spellbeasts.beast.thousandshard;

import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.util.Fleeting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A crystal in the ground. A large one stays there until somebody smashes it, the centipede bites into it or makes it ring. A
 * small one shoots up along a line of the slam and is gone at once.
 */
public final class StandingShard extends Fleeting {
    /** Which of the three skins of the centipede it comes from, in the order of the pictures. */
    private static final EntityDataAccessor<Integer> DATA_SKIN = SynchedEntityData.defineId(StandingShard.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SMALL = SynchedEntityData.defineId(StandingShard.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_RINGING = SynchedEntityData.defineId(StandingShard.class, EntityDataSerializers.BOOLEAN);
    /** Ticks for which a large one can be seen in the air before it lands. */
    public static final int FALLS = 6;
    private static final int STANDS = 20 * 20;
    private static final int SMALL_STANDS = 14;

    private @Nullable Fighter owner;
    /** Blows it still takes. */
    private int holds = 2;

    StandingShard(EntityType<? extends StandingShard> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    static StandingShard grow(Thousandshard owner, Vec3 at, boolean isSmall) {
        StandingShard shard = new StandingShard(ThousandshardModule.SHARD, owner.level());
        shard.owner = owner;
        shard.entityData.set(DATA_SKIN, owner.isRare() ? 2 : owner.showsSecondSkin() ? 1 : 0);
        shard.entityData.set(DATA_SMALL, isSmall);
        shard.snapTo(at, owner.getRandom().nextFloat() * 360, 0);
        owner.level().addFreshEntity(shard);
        return shard;
    }

    public int skin() {
        return entityData.get(DATA_SKIN);
    }

    public boolean isSmall() {
        return entityData.get(DATA_SMALL);
    }

    /** It is about to burst. */
    public boolean isRinging() {
        return entityData.get(DATA_RINGING);
    }

    void ring() {
        entityData.set(DATA_RINGING, true);
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level) {
            if (owner == null || owner.isRemoved() || !owner.isAlive() || tickCount > STANDS) {
                shatter(level);
            } else if (isSmall() && tickCount > SMALL_STANDS) {
                discard();
            }
        }
    }

    void shatter(ServerLevel level) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultBlockState()), getX(), getY() + 0.8, getZ(), 40, 0.3, 0.5, 0.3, 0.1);
        playSound(ThousandshardModule.SHATTER, 1.5F, 1);
        discard();
    }

    @Override
    public boolean isPickable() {
        return !isRemoved() && !isSmall();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (isSmall() || isRemoved() || !(source.getEntity() instanceof Player)) {
            return false;
        }
        if (--holds <= 0) {
            shatter(level);
        } else {
            playSound(ThousandshardModule.CHIME, 1, 1.4F);
        }
        return true;
    }

    /** The game would go by the small hitbox and hide it from the other side of the room. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return isSeenAcrossArena(distance);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_SKIN, 0);
        builder.define(DATA_SMALL, false);
        builder.define(DATA_RINGING, false);
    }
}
