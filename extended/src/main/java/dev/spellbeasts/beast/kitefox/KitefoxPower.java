package dev.spellbeasts.beast.kitefox;

import dev.spellbeasts.beast.anvilback.AnvilbackPower;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.power.Hit;
import dev.spellbeasts.power.Hurt;
import dev.spellbeasts.power.PowerTargets;
import dev.spellbeasts.power.PowerUse;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.ByLevel;
import dev.spellbeasts.util.Later;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Wind in every item: Wind Burst for any weapon, Punch, tools that don't mind having no ground, creatures thrown into the air,
 * shots that miss, and Feather Falling in boots.
 */
public final class KitefoxPower extends BeastPower {
    // In blocks, on flat ground.
    private static final ByLevel BOUNCE = new ByLevel(1, 1.5F, 2, 2.5F, 3, 4, 6);
    private static final ByLevel PUNCH = new ByLevel(3, 4, 5, 6, 7, 8, 10);
    /** From about 4 blocks on, the fall back hurts. */
    private static final ByLevel THROWN_UP = new ByLevel(3, 4, 5, 6, 7, 9, 12);

    /** The part of the digging speed that is left off the ground. */
    private static final ByLevel DIGGING = new ByLevel(0.4F, 0.55F, 0.7F, 0.85F, 1, 1.15F, 1.4F);
    /** What the game divides the digging speed by for someone off the ground. */
    private static final float OFF_THE_GROUND = 5;

    private static final ByLevel SHOT_SECONDS = new ByLevel(15, 12, 10, 8, 6.5F, 5, 3);
    /** Boots only. The third level is as good as Feather Falling IV. */
    private static final ByLevel SOFT_LANDING = new ByLevel(0.24F, 0.36F, 0.48F, 0.55F, 0.62F, 0.7F, 0.8F);
    private static final int GUARD_PAUSE = 4 * 20;

    // Weapons

    @Override
    public void onHit(PowerUse use, Hit hit) {
        ServerPlayer player = use.player();
        if (hit.critical() && !player.isShiftKeyDown()) {
            // A mace takes the speed out of its own blow afterwards, so the bounce has to come a tick later.
            hit.afterwards(() -> Later.run(1, () -> bounce(use)));
        }
    }

    /** Up into the air again, ready for the next critical hit. */
    private static void bounce(PowerUse use) {
        ServerPlayer player = use.player();
        if (!player.isAlive() || player.isPassenger()) {
            return;
        }
        Vec3 now = player.getKnownMovement();
        player.setDeltaMovement(now.x, Targets.speedUp(player, use.at(BOUNCE)), now.z);
        player.syncVelocity = true;
        // As after a mace with Wind Burst, only a fall to below this point hurts.
        player.setIgnoreFallDamageFromCurrentImpulse(true, player.position());
        show(use, player.position());
    }

    @Override
    public void onProjectileHit(PowerUse use, Hit hit) {
        LivingEntity target = hit.target();
        Projectile shot = hit.projectile();
        if (shot == null) {
            return;
        }
        Vec3 way = shot.getDeltaMovement();
        hit.afterwards(() -> {
            if (PowerTargets.tryThrow(target)) {
                Targets.toss(target, way, use.at(PUNCH) / Targets.THROW_LENGTH);
                show(use, target.getBoundingBox().getCenter());
            }
        });
    }

    // Tools

    /**
     * How fast this player digs with the tool in the hand, on a ladder, in a jump or on wings. Not under water, which is a
     * matter of its own.
     *
     * @param speed what the game says
     */
    public static float digOffTheGround(Player player, float speed) {
        ItemStack tool = player.getMainHandItem();
        int level = player.onGround() || !Family.of(tool).contains(Family.TOOLS) ? 0 : BeastItems.level(tool, KitefoxModule.TYPE.id());
        if (level == 0 || AnvilbackPower.isWornOut(tool) || player.isEyeInFluid(FluidTags.WATER)) {
            return speed;
        }
        return speed * OFF_THE_GROUND * DIGGING.at(level);
    }

    // Guard

    @Override
    public void onGuard(PowerUse use, LivingEntity creature) {
        if (use.tryUse(GUARD_PAUSE) && PowerTargets.tryThrow(creature)) {
            Targets.lift(creature, use.at(THROWN_UP));
            show(use, creature.position());
        }
    }

    // Armour

    /** Turns a shot aside now and then, and in boots softens a fall. */
    @Override
    public void onHurt(PowerUse use, Hurt hurt) {
        if (hurt.source().is(DamageTypeTags.IS_PROJECTILE)) {
            if (use.tryUse(Math.round(use.at(SHOT_SECONDS) * 20))) {
                hurt.multiply(0);
                show(use, use.player().getBoundingBox().getCenter());
            }
        } else if (hurt.source().is(DamageTypeTags.IS_FALL)) {
            int boots = use.levelIn(EquipmentSlot.FEET);
            if (boots > 0) {
                hurt.multiply(1 - SOFT_LANDING.at(boots));
            }
        }
    }

    private static void show(PowerUse use, Vec3 at) {
        use.world().sendParticles(ParticleTypes.SMALL_GUST, at.x, at.y, at.z, 5, 0.4, 0.2, 0.4, 0);
        use.world().playSound(null, at.x, at.y, at.z, KitefoxModule.POWER, SoundSource.PLAYERS, 0.7F, 1.3F);
    }

    // Texts

    @Override
    protected Object[] numbers(Family family, int level) {
        return switch (family) {
            case MELEE -> new Object[] {BOUNCE.text(level)};
            case RANGED -> new Object[] {PUNCH.text(level)};
            case TOOLS -> new Object[] {percent(DIGGING, level)};
            case GUARD -> new Object[] {THROWN_UP.text(level)};
            case ARMOUR -> new Object[] {SHOT_SECONDS.text(level)};
        };
    }

    @Override
    protected Object @Nullable [] pieceNumbers(EquipmentSlot slot, int level) {
        return slot == EquipmentSlot.FEET ? new Object[] {percent(SOFT_LANDING, level)} : null;
    }

    private static int percent(ByLevel table, int level) {
        return Math.round(table.at(level) * 100);
    }
}
