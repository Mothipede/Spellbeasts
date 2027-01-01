package dev.spellbeasts.beast;

import dev.spellbeasts.boss.Burst;
import dev.spellbeasts.lightning.LightningModule;
import dev.spellbeasts.util.Fleeting;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The round mark on the ground where a blow is about to come down, such as a bolt. An entity, so that every client draws it
 * smoothly at the right place. Its owner may move it, and decides when the blow comes; it goes away by itself right after the
 * blow, or when the attack that it belongs to ends.
 */
public final class GroundMark extends Fleeting {
    /** What it is drawn with. The names are those of the pictures. */
    public enum Style { BOLT, LEAD, INK, FROST, GOLD, CRYSTAL, EMBER, DUST, EARTH }

    /**
     * It fills up during its last ticks, this many unless {@link #fillFor} was called. A mark for a player must stand still
     * by then, so that there is time to walk out.
     */
    public static final int FILL = 15;

    private static final EntityDataAccessor<Integer> DATA_LIFE =
            SynchedEntityData.defineId(GroundMark.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_RADIUS =
            SynchedEntityData.defineId(GroundMark.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_FILL =
            SynchedEntityData.defineId(GroundMark.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STYLE =
            SynchedEntityData.defineId(GroundMark.class, EntityDataSerializers.INT);

    private @Nullable Fighter owner;
    private @Nullable Attack attack;

    public GroundMark(EntityType<? extends GroundMark> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /**
     * Puts a new mark into the world.
     *
     * @param attack the owner's attack that it belongs to, or null if the blow comes even when that is over
     * @param at     a spot at about the height of the ground; each piece of the mark finds its own block from there
     * @param life   ticks until the blow comes
     */
    public static GroundMark place(Fighter owner, @Nullable Attack attack, Style style, Vec3 at, float radius, int life) {
        GroundMark mark = new GroundMark(LightningModule.MARK, owner.level());
        mark.owner = owner;
        mark.attack = attack;
        mark.entityData.set(DATA_LIFE, life);
        mark.entityData.set(DATA_RADIUS, radius);
        mark.entityData.set(DATA_STYLE, (SpellBoss.isGodly(owner) ? Style.GOLD : style).ordinal());
        mark.snapTo(at);
        owner.level().addFreshEntity(mark);
        return mark;
    }

    public Style style() {
        return Style.values()[entityData.get(DATA_STYLE)];
    }

    public float radius() {
        return entityData.get(DATA_RADIUS);
    }

    /**
     * Starts to fill it now, for one that stands still earlier than usual.
     *
     * @param ticks until the blow comes
     */
    public void fillFor(int ticks) {
        entityData.set(DATA_FILL, ticks);
    }

    /** Ticks until the blow comes. */
    public float left(float age) {
        return entityData.get(DATA_LIFE) - age;
    }

    /** How full it is, 0 to 1. Below 0 it hasn't started to fill and may still move. */
    public float filled(float age) {
        return 1 - left(age) / entityData.get(DATA_FILL);
    }

    /** As far as a bolt. The game would go by the tiny hitbox and hide it from 6 blocks away. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return isSeenAcrossArena(distance);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && (left(tickCount) < 0 || owner == null || !owner.isAlive() || attack != null && owner.currentAttack() != attack)) {
            discard();
        }
    }

    /** Whoever takes it away when the blow comes doesn't have to know how that looks. */
    @Override
    public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        if (!level().isClientSide() && left(tickCount) <= 1 && owner != null && SpellBoss.isGodly(owner)) {
            Burst.show(owner, position(), radius());
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_LIFE, FILL);
        builder.define(DATA_RADIUS, 1F);
        builder.define(DATA_FILL, FILL);
        builder.define(DATA_STYLE, 0);
    }
}
