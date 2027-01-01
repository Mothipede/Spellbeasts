package dev.spellbeasts.beast.spit;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.util.Fleeting;
import dev.spellbeasts.util.WarningParticles;
import java.util.function.BiConsumer;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A drop that a beast spits. It flies straight, at the same height, and bursts on the first creature or block in its way. */
public final class Spit extends Fleeting {
    /** What it is a drop of. The names are those of the pictures. */
    public enum Kind {
        VENOM(Blocks.SLIME_BLOCK, 0xB6D321), BLOOD(Blocks.REDSTONE_BLOCK, 0x9E1219);

        /** What it bursts into. */
        private final Block splash;
        private final ParticleOptions drip;

        Kind(Block splash, int colour) {
            this.splash = splash;
            drip = new DustParticleOptions(colour, 0.7F);
        }
    }

    static final float SIZE = 0.35F;
    /** So much wider than it looks, on each side. */
    private static final double MARGIN = 0.15;

    private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(Spit.class, EntityDataSerializers.INT);

    /** Null on the client. */
    private @Nullable BeastEntity owner;
    private @Nullable BiConsumer<LivingEntity, DamageSource> onHit;
    private int ticksLeft;

    public Spit(EntityType<? extends Spit> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /**
     * Sends one off.
     *
     * @param way   one block long
     * @param speed in blocks a tick
     * @param reach in blocks
     * @param onHit what happens to whoever it meets, and in whose name
     */
    public static void send(ServerLevel level, BeastEntity owner, Kind kind, Vec3 from, Vec3 way, double speed, double reach,
                            BiConsumer<LivingEntity, DamageSource> onHit) {
        Spit spit = new Spit(SpitModule.SPIT, level);
        spit.owner = owner;
        spit.onHit = onHit;
        spit.ticksLeft = Mth.ceil(reach / speed);
        spit.entityData.set(DATA_KIND, kind.ordinal());
        spit.snapTo(from.x, from.y, from.z, (float) Math.toDegrees(Mth.atan2(-way.x, way.z)), 0);
        spit.setDeltaMovement(way.scale(speed));
        level.addFreshEntity(spit);
    }

    /** Works on both sides. */
    public Kind kind() {
        return Kind.values()[entityData.get(DATA_KIND)];
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 from = position();
        Vec3 to = from.add(getDeltaMovement());
        if (!(level() instanceof ServerLevel level)) {
            setPos(to);
            // Fine drops that hang in the air behind it.
            Vec3 back = getDeltaMovement().scale(-random.nextDouble());
            WarningParticles.add(level(), kind().drip, getX() + back.x + random.nextGaussian() * 0.06, getY() + back.y + random.nextGaussian() * 0.06,
                    getZ() + back.z + random.nextGaussian() * 0.06, 0, -0.03, 0);
            return;
        }
        if (--ticksLeft < 0 || owner == null || onHit == null || !owner.isAlive()) {
            burst(level);
            return;
        }
        HitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 end = wall.getLocation();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(end.subtract(from)).inflate(1))) {
            var box = victim.getBoundingBox().inflate(MARGIN + SIZE / 2);
            if (victim != owner && victim.isAlive() && !victim.isSpectator() && (box.contains(from) || box.clip(from, end).isPresent())) {
                onHit.accept(victim, damageSources().mobProjectile(this, owner));
                burst(level);
                return;
            }
        }
        setPos(end);
        if (wall.getType() != HitResult.Type.MISS) {
            burst(level);
        }
    }

    private void burst(ServerLevel level) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, kind().splash.defaultBlockState()), getX(), getY(), getZ(), 8, 0.1, 0.1, 0.1, 0.05);
        discard();
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return isSeenAcrossArena(distance);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_KIND, 0);
    }
}
