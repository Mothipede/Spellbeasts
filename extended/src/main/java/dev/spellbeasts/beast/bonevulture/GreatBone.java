package dev.spellbeasts.beast.bonevulture;

import dev.spellbeasts.util.Fleeting;
import dev.spellbeasts.util.WarningParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The bone that a {@link BoneVulture} lets fall. It hurts where it lands, and then lies there for whoever dares to take it. A small one
 * breaks where it lands.
 */
public final class GreatBone extends Fleeting {
    private static final double GRAVITY = 0.12;
    private static final int FALLS_FOR = 60;
    /** So that whoever it has just hit doesn't take it by accident. */
    private static final int HOT_FOR = 12;
    private static final int LIES_FOR = 160;
    private static final double TAKEN_WITHIN = 0.4;

    private static final EntityDataAccessor<Boolean> DATA_SMALL = SynchedEntityData.defineId(GreatBone.class, EntityDataSerializers.BOOLEAN);

    /** Null on the client. */
    private @Nullable BoneVulture vulture;
    private boolean hasLanded;
    /** Ticks since it was let go, or since it landed. */
    private int age;

    public GreatBone(EntityType<? extends GreatBone> type, Level level) {
        super(type, level);
    }

    GreatBone(ServerLevel level, BoneVulture vulture, Vec3 place, boolean isSmall) {
        this(BoneVultureModule.BONE, level);
        this.vulture = vulture;
        entityData.set(DATA_SMALL, isSmall);
        snapTo(place.x, place.y, place.z, vulture.getYRot(), 0);
    }

    /** Works on both sides. */
    public boolean isSmall() {
        return entityData.get(DATA_SMALL);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_SMALL, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        age++;
        if (vulture == null || !vulture.isAlive() || age > (hasLanded ? LIES_FOR : FALLS_FOR)) {
            vanish(level);
        } else if (!hasLanded) {
            fall(level, vulture);
        } else if (age > HOT_FOR) {
            if (age % 5 == 0) {
                // The same sign as over an open beast.
                WarningParticles.send(level, ParticleTypes.CRIT, getX(), getY() + 0.6, getZ(), 3, 0.3, 0.1, 0.3, 0.05);
            }
            if (!level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(TAKEN_WITHIN), player -> !player.isSpectator() && player.isAlive()).isEmpty()) {
                playSound(BoneVultureModule.BONE_TAKEN, 1, 1);
                vulture.boneTaken(position());
                discard();
            }
        }
    }

    private void fall(ServerLevel level, BoneVulture owner) {
        setDeltaMovement(0, getDeltaMovement().y - GRAVITY, 0);
        move(MoverType.SELF, getDeltaMovement());
        if (onGround() && isSmall()) {
            playSound(BoneVultureModule.BONE_LANDS, 0.8F, 1.5F);
            owner.smallBoneLands(this);
            vanish(level);
        } else if (onGround()) {
            hasLanded = true;
            age = 0;
            setDeltaMovement(Vec3.ZERO);
            playSound(BoneVultureModule.BONE_LANDS, 1.5F, 1);
            owner.boneLands(level, this);
        }
    }

    private void vanish(ServerLevel level) {
        level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.2, getZ(), 6, 0.3, 0.1, 0.3, 0.01);
        discard();
    }
}
