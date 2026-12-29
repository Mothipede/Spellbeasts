package dev.spellbeasts.boss.quietone;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One of the three shadows that circle with the Quiet One. It isn't a mob but only a moving picture: nothing targets it, it
 * counts for nothing, drops nothing, is never saved, and goes as soon as its moth no longer knows it.
 */
public final class FalseMoth extends Entity {
    /** Whoever hits the wrong one stands in the dark for so long. */
    private static final int DARKNESS = 60;
    private static final EntityDataAccessor<Boolean> DATA_SWOOPING =
            SynchedEntityData.defineId(FalseMoth.class, EntityDataSerializers.BOOLEAN);

    /** Client: how long it has been swooping. */
    public final AnimationState swoop = new AnimationState();

    private @Nullable TheQuietOne moth;
    private int slot;
    /** Counts through its dust line; negative while it circles. */
    private int swoopTick = -1;
    private @Nullable ServerPlayer target;
    private Vec3 lineEnd = Vec3.ZERO;

    FalseMoth(EntityType<? extends FalseMoth> entityType, Level level) {
        super(entityType, level);
        noPhysics = true;
    }

    /** Gives it its place on the circle. Called once, before it is added to the world. */
    void dance(TheQuietOne moth, int slot) {
        this.moth = moth;
        this.slot = slot;
        Vec3 place = moth.placeOnCircle(slot);
        snapTo(place.x, place.y, place.z, moth.yawOnCircle(slot), 0);
    }

    /** Leaves the circle for a dust line at this player, after which it is gone. */
    void swoopAt(ServerPlayer player) {
        target = player;
        swoopTick = 0;
        entityData.set(DATA_SWOOPING, true);
    }

    public boolean isSwooping() {
        return entityData.get(DATA_SWOOPING);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            swoop.animateWhen(isSwooping(), tickCount);
        } else if (moth == null || !moth.dancesWith(this)) {
            discard();
        } else if (swoopTick < 0) {
            setPos(moth.placeOnCircle(slot));
            setYRot(moth.yawOnCircle(slot));
        } else {
            tickSwoop(level, swoopTick++);
        }
    }

    private void tickSwoop(ServerLevel level, int tick) {
        int windUp = TheQuietOne.DUST_LINE.windUp();
        if (tick == 0) {
            playSound(TheQuietOneModule.FLUTTER, 1, 1.2F);
        }
        if (tick < TheQuietOne.LINE_SETTLES) {
            Vec3 to = target.position().subtract(position());
            setYRot(Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Mth.atan2(-to.x, to.z)), 20));
        }
        if (tick < windUp) {
            lineEnd = moth.lineEnd(position(), Vec3.directionFromRotation(0, getYRot()));
            moth.showLine(level, position(), lineEnd, tick);
        } else if (TheQuietOne.DUST_LINE.isActive(tick)) {
            if (tick == windUp) {
                playSound(TheQuietOneModule.SWOOP, 1.2F, 1.1F);
            }
            Vec3 way = lineEnd.subtract(position());
            setPos(position().add(way.scale(Math.min(1, TheQuietOne.swoopSpeed() / Math.max(way.length(), 0.01)))));
            moth.strikeForFalseMoth(position(), tick == windUp);
        } else {
            burst(level);
        }
    }

    /** Falls to dust. */
    void burst(ServerLevel level) {
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY(0.5), getZ(), 20, 0.7, 0.4, 0.7, 0.05);
        playSound(TheQuietOneModule.BURST, 1, 1.2F);
        discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (isRemoved() || !(source.getEntity() instanceof Player player)) {
            return false;
        }
        burst(level);
        if (!player.isCreative()) {
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DARKNESS), moth);
        }
        return true;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public SoundSource getSoundSource() {
        // The room is quiet for everything else.
        return SoundSource.HOSTILE;
    }

    /** Clients would otherwise show it jump from place to place. */
    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_SWOOPING, false);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
