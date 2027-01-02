package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.config.SpellbeastsConfig;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What a tame dog knows about the lairs around it. It never sets foot in one whose beast lives: it finds no way through it, doesn't
 * appear beside its owner in there, lets go of whatever runs in, and is stopped at the edge if something pushes or pulls it.
 * {@link LairFearGoal} is what it does instead.
 */
public final class LairFear {
    /** What a dog with this fear has to be. */
    public interface Dog {
        LairFear spellbeasts$lairFear();

        /** What it growls with, if it can. */
        Optional<Holder<SoundEvent>> spellbeasts$growl();
    }

    /** How often it looks around for lairs, in ticks. */
    private static final int LOOKS_EVERY = 20;
    /** Further than it gets in that time, and than it plans its way, in blocks. */
    private static final int KNOWS_WITHIN = 24;
    /** So near to the way in its owner has to be before the dog gets nervous, and so far away before it calms down. */
    private static final int OWNER_COMES = 12;
    private static final int OWNER_LEAVES = 20;
    /** How long something may hold it against the edge in the air, in ticks. */
    private static final int HANGS = 10;
    private static final int TRIES = 40;

    private final TamableAnimal dog;
    private List<StructureStart> lairs = List.of();
    /** The one that its owner is in, or in front of. */
    private @Nullable StructureStart ownersLair;
    private int looksAt;
    private BlockPos lookedFrom = BlockPos.ZERO;
    private @Nullable Vec3 outside;
    private int hung;

    public LairFear(TamableAnimal dog) {
        this.dog = dog;
    }

    /** Once in every tick, after it has moved. */
    public void tick(ServerLevel level) {
        if (!dog.isTame() || !SpellbeastsConfig.get().dogsStayOutsideLairs) {
            lairs = List.of();
            ownersLair = null;
            outside = null;
            return;
        }
        if (dog.tickCount >= looksAt || !lookedFrom.closerThan(dog.blockPosition(), KNOWS_WITHIN / 2.0)) {
            look(level);
        }
        if (dog.getTarget() != null && !mayAttack(dog.getTarget())) {
            dog.setTarget(null);
        }
        StructureStart lair = lairAt(dog.blockPosition());
        if (lair == null) {
            outside = dog.position();
            hung = 0;
        } else if (!dog.isOrderedToSit()) {
            stayOut(level, lair);
        }
    }

    private void look(ServerLevel level) {
        looksAt = dog.tickCount + LOOKS_EVERY;
        lookedFrom = dog.blockPosition();
        lairs = livedIn(level, lookedFrom, KNOWS_WITHIN);
        StructureStart before = ownersLair;
        ownersLair = null;
        LivingEntity owner = dog.getOwner();
        if (owner != null && owner.level() == level && !owner.isSpectator()) {
            BlockPos at = owner.blockPosition();
            for (StructureStart lair : livedIn(level, at, OWNER_LEAVES)) {
                int near = before != null && before.getChunkPos().equals(lair.getChunkPos()) ? OWNER_LEAVES : OWNER_COMES;
                if (Lairs.isInside(lair, at) || Lairs.waitingPlace(lair).closerThan(at, near)) {
                    ownersLair = lair;
                }
            }
        }
    }

    private static List<StructureStart> livedIn(ServerLevel level, BlockPos pos, int distance) {
        return LairKeeper.near(level, pos, distance).stream().filter(lair -> !Lairs.isBeaten(level, lair)).toList();
    }

    private void stayOut(ServerLevel level, StructureStart lair) {
        dog.stopRiding();
        boolean isHanging = !dog.onGround() && !dog.isInWater() && ++hung > HANGS;
        if (outside != null && !isHanging && outside.closerThan(dog.position(), 3)) {
            dog.setPos(outside);
            dog.setDeltaMovement(0, Math.min(0, dog.getDeltaMovement().y), 0);
        } else {
            goToTheWayIn(level, lair);
        }
    }

    /** Puts it on the ground in front of the way in, as pets come to their owner when they can't walk there. */
    void goToTheWayIn(ServerLevel level, StructureStart lair) {
        BlockPos place = Lairs.waitingPlace(lair);
        RandomSource random = dog.getRandom();
        for (int i = 0; i < TRIES; i++) {
            int reach = 1 + i / 10;
            BlockPos pos = place.offset(random.nextIntBetweenInclusive(-reach, reach), random.nextIntBetweenInclusive(-2, 2), random.nextIntBetweenInclusive(-reach, reach));
            PathType ground = WalkNodeEvaluator.getPathTypeStatic(dog, pos);
            if ((ground == PathType.WALKABLE || ground == PathType.WATER || ground == PathType.WATER_BORDER) && !Lairs.isInside(lair, pos)
                    && level.noCollision(dog, dog.getBoundingBox().move(Vec3.atBottomCenterOf(pos).subtract(dog.position())))) {
                comeTo(Vec3.atBottomCenterOf(pos));
                return;
            }
        }
        comeTo(Vec3.atBottomCenterOf(place));
    }

    private void comeTo(Vec3 pos) {
        dog.snapTo(pos.x, pos.y, pos.z, dog.getYRot(), dog.getXRot());
        dog.setDeltaMovement(Vec3.ZERO);
        dog.getNavigation().stop();
        outside = pos;
        hung = 0;
    }

    /** Whether it may not be here. Asked for many blocks whenever it looks for a way. */
    public boolean forbids(BlockPos pos) {
        return !lairs.isEmpty() && lairAt(pos) != null;
    }

    private @Nullable StructureStart lairAt(BlockPos pos) {
        for (StructureStart lair : lairs) {
            if (Lairs.isInside(lair, pos)) {
                return lair;
            }
        }
        return null;
    }

    /** The lair that its owner is in, or in front of. Then it waits at the way in. */
    @Nullable StructureStart ownersLair() {
        return ownersLair;
    }

    /** Whether it may appear beside its owner. */
    public boolean mayComeToOwner() {
        if (dog.level() instanceof ServerLevel level && dog.isTame() && SpellbeastsConfig.get().dogsStayOutsideLairs) {
            look(level);
        }
        return ownersLair == null;
    }

    /** Nothing in a lair, and no beast that lives in one, wherever it has run to. */
    public boolean mayAttack(LivingEntity target) {
        if (!(dog.level() instanceof ServerLevel level) || !dog.isTame() || !SpellbeastsConfig.get().dogsStayOutsideLairs) {
            return true;
        }
        return !forbids(target.blockPosition()) && !(target instanceof BeastEntity beast && (ownersLair != null || LairKeeper.landOf(level, beast) != null));
    }
}
