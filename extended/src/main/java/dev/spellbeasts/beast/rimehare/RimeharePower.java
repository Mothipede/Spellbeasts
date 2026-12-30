package dev.spellbeasts.beast.rimehare;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.boss.Elders;
import dev.spellbeasts.boss.slowwinter.SlowWinterModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.power.Hit;
import dev.spellbeasts.power.PowerTargets;
import dev.spellbeasts.power.PowerUse;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.power.Wet;
import dev.spellbeasts.util.ByLevel;
import dev.spellbeasts.util.Later;
import dev.spellbeasts.util.ModSounds;
import java.util.ArrayDeque;
import java.util.Deque;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FrostedIceBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/** Freezes things: creatures that are hit often enough or blocked, water under the feet, and lava behind a mined block. */
public final class RimeharePower extends BeastPower {
    /** The power at work: something freezes, or its ice shatters. */
    static final SoundEvent POWER = ModSounds.register("power.rimehare");
    private static final ByLevel HITS = new ByLevel(4, 4, 3, 3, 3, 2, 2);
    private static final ByLevel SECONDS = new ByLevel(1, 1.2F, 1.5F, 1.8F, 2.2F, 2.6F, 3);
    private static final ByLevel SHATTER = new ByLevel(2, 3, 4, 5, 6, 7.5F, 10);
    private static final ByLevel RAFT = new ByLevel(1, 1, 1, 2, 2, 2, 3);
    private static final ByLevel LAVA = new ByLevel(1, 2, 3, 4, 5, 6, 8);
    private static final ByLevel GUARD_SECONDS = new ByLevel(0.6F, 0.8F, 1, 1.2F, 1.5F, 1.8F, 2.4F);
    private static final ByLevel ICE = new ByLevel(1, 2, 2, 3, 3, 4, 5);

    private static final Identifier RIPTAIL = Spellbeasts.id("riptail");

    /** A weapon can only freeze the same creature again after this time. */
    private static final int FREEZE_PAUSE = 160;
    private static final int GUARD_PAUSE = 100;
    /** How far the ice of a shattered creature jumps for an Elder, in blocks. */
    private static final double SPREADS = 3;
    /** Without another hit for this long, the chill is gone. */
    private static final int CHILL_LASTS = 100;
    private static final int FLAKES_INTERVAL = 4;
    /** Weaker swings neither chill nor break the ice, so that clicking fast doesn't pay. */
    private static final float FULL_SWING = 0.9F;
    /** Armour is asked every 10 ticks, but a runner is over open water long before that. */
    private static final int ICE_INTERVAL = 2;
    /** How long an arrow may look for water. */
    private static final int LONGEST_FLIGHT = 100;

    /** Not saved: after a restart everything has thawed. */
    private static final AttachmentType<Chill> CHILL = AttachmentRegistry.create(Spellbeasts.id("rimehare_chill"));

    /**
     * How cold a creature is. Times are game times.
     *
     * @param frozenUntil until then the next hit shatters the ice
     * @param isHeld      whether the ice also holds it; not so for players, beasts, Binders and bosses
     * @param nextFreeze  from when a weapon can freeze it again
     */
    private record Chill(int hits, long lastHit, long frozenUntil, boolean isHeld, long nextFreeze) {
        private static final Chill NONE = new Chill(0, 0, 0, false, 0);

        private static Chill of(LivingEntity creature) {
            return creature.getAttachedOrElse(CHILL, NONE);
        }
    }

    public static void registerEvents() {
        // The game hurts whatever is this cold. Then it couldn't be hurt again for a moment, and the hit that should
        // shatter the ice would be lost.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((creature, source, amount) ->
                !(source.is(DamageTypes.FREEZE) && isFrozenSolid(creature)));
    }

    // Creatures

    /** Whether it can't do anything because it is a block of ice. Asked by the game every tick; always false on clients. */
    public static boolean isFrozenSolid(LivingEntity creature) {
        Chill chill = creature.getAttached(CHILL);
        return chill != null && chill.isHeld && creature.level().getGameTime() < chill.frozenUntil;
    }

    @Override
    public void onHit(PowerUse use, Hit hit) {
        LivingEntity creature = hit.target();
        long now = use.world().getGameTime();
        if (hit.charge() < FULL_SWING) {
            return;
        }
        if (now < Chill.of(creature).frozenUntil) {
            hit.add(use.at(SHATTER));
            hit.afterwards(() -> {
                shatter(use.world(), creature);
                spread(use, creature);
            });
        } else {
            hit.afterwards(() -> chill(use, creature));
        }
    }

    @Override
    public void onProjectileHit(PowerUse use, Hit hit) {
        onHit(use, hit);
    }

    /** One more hit. Enough of them freeze it, if the last time was long enough ago. */
    private static void chill(PowerUse use, LivingEntity creature) {
        ServerLevel level = use.world();
        long now = level.getGameTime();
        Chill before = Chill.of(creature);
        // Flash Freeze: with a Riptail in the same weapon, water on the creature turns to ice at once.
        int needed = Wet.isWet(creature) && use.pairLevel(RIPTAIL) > 0 ? 1 : (int) use.at(HITS);
        int hits = now - before.lastHit > CHILL_LASTS ? 1 : before.hits + 1;
        if (hits >= needed && now >= before.nextFreeze) {
            freeze(level, creature, use.at(SECONDS));
            return;
        }
        // During the pause it stays one hit short.
        hits = Math.min(hits, needed - 1);
        creature.setAttached(CHILL, new Chill(hits, now, 0, false, before.nextFreeze));
        level.sendParticles(ParticleTypes.SNOWFLAKE, creature.getX(), creature.getY(0.6), creature.getZ(), 4 * hits, 0.3, 0.3, 0.3, 0.02);
        if (Targets.canControl(creature)) {
            int cold = creature.getTicksRequiredToFreeze() * hits / needed;
            creature.setTicksFrozen(Math.max(creature.getTicksFrozen(), cold));
        }
    }

    private static void freeze(ServerLevel level, LivingEntity creature, float seconds) {
        int ticks = Math.round(seconds * 20);
        long now = level.getGameTime();
        // Not only what the frost of the game can hurt: that would leave out all the undead.
        boolean isHeld = Targets.canControl(creature);
        creature.setAttached(CHILL, new Chill(0, now, now + ticks, isHeld, now + FREEZE_PAUSE));
        if (isHeld) {
            // A hot weapon has set it alight, and what burns is never shown as frozen.
            creature.clearFire();
            // Thaws by 2 a tick. Until then the game shows it shivering, as in powder snow.
            creature.setTicksFrozen(creature.getTicksRequiredToFreeze() + 2 * ticks);
            if (creature instanceof Creeper creeper) {
                // Its fuse isn't part of its will, and would burn on in the ice.
                creeper.setSwellDir(-1);
            }
        }
        show(level, creature, 1);
        // Flakes for as long as the next hit shatters the ice, or nobody could tell when it is over.
        for (int wait = FLAKES_INTERVAL; wait < ticks; wait += FLAKES_INTERVAL) {
            Later.run(wait, () -> {
                if (creature.isAlive() && level.getGameTime() < Chill.of(creature).frozenUntil) {
                    level.sendParticles(ParticleTypes.SNOWFLAKE, creature.getX(), creature.getY(0.5), creature.getZ(), 5, 0.35, 0.5, 0.35, 0);
                }
            });
        }
    }

    private static void shatter(ServerLevel level, LivingEntity creature) {
        Chill before = Chill.of(creature);
        creature.setAttached(CHILL, new Chill(0, before.lastHit, 0, false, before.nextFreeze));
        if (before.isHeld) {
            creature.setTicksFrozen(0);
        }
        show(level, creature, 0.7F);
    }

    /** The power of the Elder: the ice of a shattered creature jumps to those around it. Each has its usual pause, so it can't go on for ever. */
    private static void spread(PowerUse use, LivingEntity shattered) {
        if (!Elders.has(use.player(), SlowWinterModule.TYPE)) {
            return;
        }
        long now = use.world().getGameTime();
        for (LivingEntity next : PowerTargets.hostilesNear(use.world(), shattered.position(), SPREADS)) {
            if (next != shattered && Targets.canControl(next) && now >= Chill.of(next).nextFreeze) {
                freeze(use.world(), next, use.at(SECONDS));
            }
        }
    }

    private static void show(ServerLevel level, LivingEntity creature, float pitch) {
        level.sendParticles(ParticleTypes.SNOWFLAKE, creature.getX(), creature.getY(0.5), creature.getZ(), 25, 0.35, 0.5, 0.35, 0.05);
        level.playSound(null, creature.getX(), creature.getY(), creature.getZ(), RimeharePower.POWER, SoundSource.PLAYERS, 1, pitch);
    }

    @Override
    public void onGuard(PowerUse use, LivingEntity creature) {
        if (Targets.canControl(creature) && !isFrozenSolid(creature) && use.tryUse(GUARD_PAUSE)) {
            freeze(use.world(), creature, use.at(GUARD_SECONDS));
        }
    }

    // Lava

    /** Hardens the lava next to a mined block and what lies behind it, nearest first. Not while the player sneaks. */
    @Override
    public void onBlockMined(PowerUse use, BlockPos mined, BlockState state) {
        ServerLevel level = use.world();
        if (use.player().isShiftKeyDown()) {
            return;
        }
        int left = (int) use.at(LAVA);
        Deque<BlockPos> next = new ArrayDeque<>();
        next.add(mined);
        while (!next.isEmpty()) {
            BlockPos from = next.remove();
            for (Direction side : Direction.values()) {
                BlockPos pos = from.relative(side);
                BlockState lava = level.getBlockState(pos);
                if (lava.is(Blocks.LAVA) && level.mayInteract(use.player(), pos)) {
                    level.setBlockAndUpdate(pos, (lava.getFluidState().isSource() ? Blocks.OBSIDIAN : Blocks.COBBLESTONE).defaultBlockState());
                    level.levelEvent(LevelEvent.LAVA_FIZZ, pos, 0);
                    if (--left == 0) {
                        return;
                    }
                    next.add(pos);
                }
            }
        }
    }

    // Water

    @Override
    public void armourTick(PowerUse use) {
        int radius = (int) use.at(ICE);
        ServerPlayer player = use.player();
        walkOnWater(player, radius);
        for (int wait = ICE_INTERVAL; wait < 10; wait += ICE_INTERVAL) {
            Later.run(wait, () -> walkOnWater(player, radius));
        }
    }

    private static void walkOnWater(ServerPlayer player, int radius) {
        // It may have died or left since the armour was asked.
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }
        ServerLevel level = player.level();
        if (player.isShiftKeyDown()) {
            sink(level, player);
        } else if (!player.isInWater() && !player.isPassenger() && !player.isFallFlying() && !player.getAbilities().flying
                // Whoever falls from high up wants to land in the water, not on ice.
                && player.fallDistance < 3) {
            BlockPos feet = player.blockPosition();
            freezeWater(level, player, feet.below(), player.position(), radius);
            // One lower too, for stepping down from a shore and for coming down from a jump.
            freezeWater(level, player, feet.below(2), player.position(), radius);
        }
    }

    /** Melts the ice under the feet of someone who sneaks. */
    private static void sink(ServerLevel level, ServerPlayer player) {
        AABB feet = player.getBoundingBox();
        for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(feet.minX), Mth.floor(feet.minY - 0.1), Mth.floor(feet.minZ),
                Mth.floor(feet.maxX), Mth.floor(feet.minY - 0.1), Mth.floor(feet.maxZ))) {
            if (level.getBlockState(pos).is(Blocks.FROSTED_ICE)) {
                level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
            }
        }
    }

    /**
     * Turns the surface of still water into frosted ice, which melts again by itself, as with Frost Walker.
     *
     * @param layer  any block at the height of the water
     * @param middle only its place along the ground counts
     */
    private static void freezeWater(ServerLevel level, ServerPlayer player, BlockPos layer, Vec3 middle, int radius) {
        BlockState ice = Blocks.FROSTED_ICE.defaultBlockState();
        // One more, because the first ring is the block that they stand on.
        int reach = radius + 1;
        for (BlockPos pos : BlockPos.betweenClosed(layer.offset(-reach, 0, -reach), layer.offset(reach, 0, reach))) {
            if (pos.distToCenterSqr(middle.x, pos.getY() + 0.5, middle.z) >= reach * reach) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            boolean isMelting = state.is(Blocks.FROSTED_ICE) && state.getValue(FrostedIceBlock.AGE) > 1;
            boolean isSurface = state.is(Blocks.WATER) && state.getFluidState().isSource() && level.isEmptyBlock(pos.above())
                    && level.isUnobstructed(ice, pos, CollisionContext.empty()) && level.mayInteract(player, pos);
            if (isMelting || isSurface) {
                // Without telling its neighbours: frosted ice melts at once when it hears of new ice and has few others around it.
                level.setBlock(pos, ice, Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    public void onShot(PowerUse use, AbstractArrow shot) {
        watch(use, shot, shot.position(), LONGEST_FLIGHT);
    }

    /** Follows a shot from tick to tick, until it comes down on water or anywhere else. */
    private static void watch(PowerUse use, AbstractArrow shot, Vec3 before, int ticksLeft) {
        Later.run(1, () -> {
            if (shot.isRemoved() || ticksLeft == 0 || shot.level() != use.world()) {
                return;
            }
            Vec3 now = shot.position();
            BlockHitResult hit = use.world().clip(new ClipContext(before, now, ClipContext.Block.COLLIDER, ClipContext.Fluid.SOURCE_ONLY, shot));
            if (hit.getType() == HitResult.Type.MISS) {
                watch(use, shot, now, ticksLeft - 1);
            } else {
                // Does nothing if this is the ground, or water without air above it.
                freezeWater(use.world(), use.player(), hit.getBlockPos(), hit.getLocation(), (int) use.at(RAFT));
            }
        });
    }

    @Override
    public @Nullable Component describePair(ItemStack stack, Family family, int level) {
        return (family == Family.MELEE || family == Family.RANGED) && BeastItems.level(stack, RIPTAIL) > 0
                ? Component.translatable("power.spellbeasts.pair.flash_freeze").withStyle(ChatFormatting.GOLD) : null;
    }

    @Override
    protected Object[] numbers(Family family, int level) {
        return switch (family) {
            case MELEE -> new Object[] {HITS.text(level), SECONDS.text(level), SHATTER.text(level)};
            case RANGED -> new Object[] {HITS.text(level), SECONDS.text(level), SHATTER.text(level), RAFT.text(level)};
            case TOOLS -> new Object[] {LAVA.text(level)};
            case GUARD -> new Object[] {GUARD_SECONDS.text(level)};
            case ARMOUR -> new Object[] {ICE.text(level)};
        };
    }

    @Override
    public void tickHelping(BeastEntity hare, ServerLevel level, ServerPlayer owner) {
        LivingEntity target = hare.getTarget();
        if (hare.tickCount % 10 == 0 && target != null && hare.distanceTo(target) < 4 && Targets.canControl(target)) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 1, false, false));
            level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY(0.3), target.getZ(), 4, 0.3, 0.2, 0.3, 0.02);
        }
    }
}
