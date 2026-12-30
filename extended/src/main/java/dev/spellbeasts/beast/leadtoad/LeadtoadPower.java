package dev.spellbeasts.beast.leadtoad;

import dev.spellbeasts.item.Family;
import dev.spellbeasts.item.WeaponKind;
import dev.spellbeasts.power.AirMoves;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.power.ExtraBlocks;
import dev.spellbeasts.power.Hit;
import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.power.PowerTargets;
import dev.spellbeasts.power.PowerUse;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.Abyss;
import dev.spellbeasts.util.ByLevel;
import dev.spellbeasts.util.Later;
import dev.spellbeasts.util.ModSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Weight: enemies in a pile, a slam, a shaft straight down, a drop from the air that hurts everyone but the player, and a mace
 * that falls harder.
 */
public final class LeadtoadPower extends BeastPower {
    static final SoundEvent POWER = ModSounds.register("power.leadtoad");
    private static final ByLevel PILE_RADIUS = new ByLevel(3, 3.5F, 4, 4.5F, 5, 6, 8);
    /** More damage of a mace's smash for each block fallen. Density adds 0.5 for each of its five levels. */
    private static final ByLevel SMASH_DAMAGE = new ByLevel(0.5F, 0.7F, 0.9F, 1.2F, 1.5F, 2, 2.5F);
    private static final ByLevel SHAFT_DEPTH = new ByLevel(3, 4, 6, 8, 10, 12, 16);
    private static final ByLevel SLAM_DAMAGE = new ByLevel(2, 3, 4, 5, 6, 8, 11);
    private static final ByLevel POUND_RADIUS = new ByLevel(2.5F, 3, 3, 3.5F, 4, 5, 6);
    private static final ByLevel POUND_DAMAGE = new ByLevel(2, 2.5F, 3, 4, 5, 6.5F, 9);

    private static final int PILE_PAUSE = 100;
    private static final int SLAM_PAUSE = 100;
    private static final int POUND_PAUSE = 40;
    /** The slam also hurts enemies this close to the creature. */
    private static final double SLAM_RADIUS = 2.5;
    private static final double POUND_SPEED = 1.5;
    /** How fast a creature is brought down from the air, in blocks a tick, and for how many ticks at most. */
    private static final double DOWN_SPEED = 0.9;
    private static final int DOWN_FOR = 20;

    // Melee and ranged

    @Override
    public void onHit(PowerUse use, Hit hit) {
        // The game has its own kind of damage for a smash, so a mace thrown with a Mockmonkey isn't one.
        if (hit.source().is(DamageTypes.MACE_SMASH)) {
            hit.add(use.at(SMASH_DAMAGE) * (float) use.player().fallDistance);
        }
        hit.afterwards(() -> pile(use, hit.target()));
    }

    @Override
    public void onProjectileHit(PowerUse use, Hit hit) {
        hit.afterwards(() -> pile(use, hit.target()));
    }

    /** Drags the enemies around the target to it, and brings down those in the air. The pause only starts if there are any. */
    private static void pile(PowerUse use, LivingEntity target) {
        Vec3 centre = target.position();
        List<LivingEntity> enemies = PowerTargets.hostilesNear(use.world(), centre, use.at(PILE_RADIUS));
        boolean isOfUse = enemies.stream()
                .anyMatch(enemy -> isAloft(enemy) || enemy.position().subtract(centre).horizontalDistance() > 1);
        if (!isOfUse || !use.tryUse(PILE_PAUSE)) {
            return;
        }
        for (LivingEntity enemy : enemies) {
            Vec3 way = centre.subtract(enemy.position());
            // Next to the target and not into it.
            double distance = way.horizontalDistance() - 1;
            boolean falls = isAloft(enemy);
            if (distance > 0 && PowerTargets.tryThrow(enemy)) {
                Targets.toss(enemy, way, distance / Targets.THROW_LENGTH);
            }
            if (falls) {
                bringDown(enemy, DOWN_FOR);
            }
        }
        show(use, centre, 12, 0.6);
    }

    /** Whether it flies or jumps, and a power may bring it down. */
    private static boolean isAloft(LivingEntity creature) {
        return !creature.onGround() && !creature.isInLiquid() && Targets.canControl(creature);
    }

    /** Presses a creature down, every tick until it is on the ground, because something that flies would rise again at once. */
    private static void bringDown(LivingEntity creature, int ticks) {
        if (ticks > 0 && creature.isAlive() && isAloft(creature)) {
            Vec3 speed = creature.getDeltaMovement();
            creature.setDeltaMovement(speed.x, -DOWN_SPEED, speed.z);
            Later.run(1, () -> bringDown(creature, ticks - 1));
        }
    }

    // Guard

    @Override
    public void onGuard(PowerUse use, LivingEntity creature) {
        if (!use.tryUse(SLAM_PAUSE)) {
            return;
        }
        if (Targets.canControl(creature)) {
            creature.setDeltaMovement(0, -DOWN_SPEED, 0);
            bringDown(creature, DOWN_FOR);
        }
        // Looked up before anyone is hurt, because the first one may die of it.
        List<LivingEntity> enemies = PowerTargets.hostilesNear(use.world(), creature.position(), SLAM_RADIUS);
        PowerDamage.hurt(use.player(), creature, use.at(SLAM_DAMAGE));
        for (LivingEntity enemy : enemies) {
            if (enemy != creature && enemy.hasLineOfSight(creature)) {
                PowerDamage.hurt(use.player(), enemy, use.at(SLAM_DAMAGE));
            }
        }
        show(use, creature.position(), 30, SLAM_RADIUS / 2);
    }

    // Tools

    @Override
    public boolean onSneakUse(PowerUse use, BlockHitResult hit) {
        ServerPlayer player = use.player();
        BlockPos top = hit.getBlockPos();
        // With a block in the other hand, a sneaking player wants to place that.
        if (hit.getDirection() != Direction.UP || !player.onGround() || !top.equals(player.getOnPos())
                || player.getOffhandItem().getItem() instanceof BlockItem) {
            return false;
        }
        List<BlockPos> shaft = shaftBelow(player, use.world(), top, (int) use.at(SHAFT_DEPTH));
        if (shaft.isEmpty()) {
            return false;
        }
        BlockState dust = use.world().getBlockState(top);
        ExtraBlocks.mineSneaking(use, shaft);
        // The first ones break at once, unless something forbids it.
        if (!use.world().getBlockState(top).isAir()) {
            return false;
        }
        // To the middle, or the player would hang on the edge. The game itself then forgives the fall down to the bottom.
        player.teleportTo(top.getX() + 0.5, player.getY(), top.getZ() + 0.5);
        player.setIgnoreFallDamageFromCurrentImpulse(true, Vec3.atBottomCenterOf(shaft.getLast()));
        show(use, player.position(), 30, 0.3, dust);
        return true;
    }

    /**
     * The blocks straight down from this one, as deep as it is safe: there is always ground left at the end, and no water or
     * lava touches the shaft. Stops at what the tool can't dig, and at chests and the like.
     */
    private static List<BlockPos> shaftBelow(ServerPlayer player, ServerLevel level, BlockPos top, int depth) {
        List<BlockPos> shaft = new ArrayList<>();
        for (int i = 0; i < depth; i++) {
            BlockPos pos = top.below(i);
            BlockPos floor = pos.below();
            BlockState ground = level.getBlockState(floor);
            // Gravel over a hole would fall down with the player on it.
            boolean isLoose = ground.getBlock() instanceof FallingBlock && FallingBlock.isFree(level.getBlockState(floor.below()));
            boolean isSafe = !isLoose && !ground.getCollisionShape(level, floor).isEmpty()
                    && Direction.stream().allMatch(side -> level.getFluidState(pos.relative(side)).isEmpty());
            if (!isSafe || level.getBlockState(pos).hasBlockEntity() || !ExtraBlocks.canMine(player, level, pos)) {
                break;
            }
            shaft.add(pos);
        }
        return shaft;
    }

    // Armour

    @Override
    public void onAirKey(PowerUse use, AirMoves.Key key) {
        ServerPlayer player = use.player();
        // Whoever sneaks in fear above lava or the void must not be pulled into it.
        if (key != AirMoves.Key.SNEAK || AirMoves.isMoving(use) || Abyss.isBelow(use.world(), player.position())
                || !use.tryUse(POUND_PAUSE)) {
            return;
        }
        AirMoves.start(use);
        Vec3 speed = player.getKnownMovement();
        player.setDeltaMovement(speed.x * 0.3, -POUND_SPEED, speed.z * 0.3);
        // Players move themselves, so they have to be told.
        player.syncVelocity = true;
        // The game forgives a fall as far down as this point.
        player.setIgnoreFallDamageFromCurrentImpulse(true, player.position().with(Direction.Axis.Y, use.world().getMinY()));
    }

    @Override
    public void onLanding(PowerUse use) {
        ServerPlayer player = use.player();
        float radius = use.at(POUND_RADIUS);
        for (LivingEntity enemy : PowerTargets.hostilesNear(use.world(), player.position(), radius)) {
            // Not those in a cave below.
            if (player.hasLineOfSight(enemy)) {
                PowerDamage.hurt(player, enemy, use.at(POUND_DAMAGE));
            }
        }
        show(use, player.position(), 40, radius / 2);
    }

    // What everyone sees and hears

    /** Throws up the ground at this point. */
    private static void show(PowerUse use, Vec3 at, int amount, double spread) {
        show(use, at, amount, spread, use.world().getBlockState(BlockPos.containing(at.x, at.y - 0.1, at.z)));
    }

    private static void show(PowerUse use, Vec3 at, int amount, double spread, BlockState dust) {
        if (!dust.isAir()) {
            use.world().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, dust), at.x, at.y + 0.1, at.z, amount, spread, 0.05, spread, 0.15);
        }
        use.world().playSound(null, at.x, at.y, at.z, LeadtoadPower.POWER, SoundSource.PLAYERS, 0.8F, 1);
    }

    @Override
    protected Object[] numbers(Family family, int level) {
        return switch (family) {
            case MELEE, RANGED -> new Object[] {PILE_RADIUS.text(level)};
            case TOOLS -> new Object[] {SHAFT_DEPTH.text(level)};
            case GUARD -> new Object[] {SLAM_DAMAGE.text(level)};
            case ARMOUR -> new Object[] {POUND_DAMAGE.text(level), POUND_RADIUS.text(level)};
        };
    }

    @Override
    protected Object @Nullable [] weaponNumbers(WeaponKind kind, int level) {
        return kind == WeaponKind.MACE ? new Object[] {SMASH_DAMAGE.text(level)} : null;
    }
}
