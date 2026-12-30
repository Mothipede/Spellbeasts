package dev.spellbeasts.beast.stormheron;

import dev.spellbeasts.item.Family;
import dev.spellbeasts.lightning.Lightning;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.power.Hit;
import dev.spellbeasts.power.Hurt;
import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.power.PowerTargets;
import dev.spellbeasts.power.PowerUse;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.ByLevel;
import dev.spellbeasts.util.Later;
import dev.spellbeasts.util.ModSounds;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Lightning: blows that discharge, marked targets, sparks towards ore, a shock from the shield, and speed in the rain. */
public final class StormheronPower extends BeastPower {
    static final SoundEvent SHOCK_SOUND = ModSounds.register("power.stormheron.shock");
    private static final ByLevel DISCHARGE = new ByLevel(3, 3.5F, 4.5F, 5.5F, 6.5F, 8, 11);
    private static final ByLevel JUMPS = new ByLevel(1, 1, 2, 2, 3, 4, 5);
    private static final ByLevel BOLT = new ByLevel(3, 3.5F, 5, 6, 7, 8.5F, 11);
    private static final ByLevel ORE_RANGE = new ByLevel(3, 4, 5, 6, 7, 8, 9);
    private static final ByLevel SHOCK = new ByLevel(1.5F, 2, 3, 3.5F, 4.5F, 5.5F, 7);
    private static final ByLevel RAIN_SPEED = new ByLevel(8, 11, 15, 18, 22, 26, 32);
    private static final ByLevel WING_BEAT = new ByLevel(0.4F, 0.5F, 0.6F, 0.7F, 0.8F, 0.95F, 1.2F);

    private static final int HITS_TO_DISCHARGE = 4;
    /** The game itself calls a blow from here on fully charged. */
    private static final float FULL_CHARGE = 0.9F;
    private static final double JUMP_RANGE = 4;
    private static final int BOLT_DELAY = 20;
    private static final int BOLT_PAUSE = 6 * 20;
    private static final int ORE_PAUSE = 2 * 20;
    private static final int SHOCK_PAUSE = 3 * 20;
    private static final int STUN = 10;
    /** As long as a fire burns on someone who has stepped out of it. */
    private static final int SAFE_FROM_FIRE = 8 * 20;
    private static final int BEAT_PAUSE = 30 * 20;
    private static final int BEAT_PAUSE_IN_RAIN = 10 * 20;

    @Override
    public void onHit(PowerUse use, Hit hit) {
        if (hit.charge() < FULL_CHARGE) {
            return;
        }
        LivingEntity target = hit.target();
        int count = use.count(HITS_TO_DISCHARGE);
        if (count == HITS_TO_DISCHARGE) {
            hit.add(use.at(DISCHARGE));
            hit.afterwards(() -> discharge(use, target));
        } else if (count == HITS_TO_DISCHARGE - 1) {
            // Crackles in the hand: the next one counts.
            Vec3 hand = use.player().getEyePosition().add(use.player().getLookAngle().scale(0.6)).add(0, -0.4, 0);
            use.world().sendParticles(ParticleTypes.ELECTRIC_SPARK, hand.x, hand.y, hand.z, 6, 0.15, 0.15, 0.15, 0.02);
        }
    }

    private static void discharge(PowerUse use, LivingEntity target) {
        ServerLevel level = use.world();
        play(level, target, StormheronPower.SHOCK_SOUND, 0.4F);
        Vec3 from = middle(target);
        Lightning.arc(level, use.player().getEyePosition().add(0, -0.4, 0), from);
        PowerTargets.hostilesNear(level, target.position(), JUMP_RANGE).stream()
                .filter(other -> other != target)
                .limit((long) use.at(JUMPS))
                .forEach(other -> {
                    Lightning.arc(level, from, middle(other));
                    PowerDamage.hurt(use.player(), other, use.at(DISCHARGE) / 2);
                });
    }

    @Override
    public void onProjectileHit(PowerUse use, Hit hit) {
        hit.afterwards(() -> {
            // A target that the shot killed would waste the bolt.
            if (hit.target().isAlive() && use.tryUse(BOLT_PAUSE)) {
                mark(use, hit.target());
            }
        });
    }

    /** Sparks over its head for a second, then the bolt. It follows the target, so there is no way out of it. */
    private static void mark(PowerUse use, LivingEntity target) {
        ServerLevel level = use.world();
        for (int tick = 1; tick < BOLT_DELAY; tick += 2) {
            Later.run(tick, () -> level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    target.getX(), target.getY() + target.getBbHeight() + 0.4, target.getZ(), 3, 0.2, 0.1, 0.2, 0.02));
        }
        Later.run(BOLT_DELAY, () -> {
            if (target.isAlive() && target.level() == level) {
                Lightning.strike(level, target.position());
                PowerDamage.hurt(use.player(), target, use.at(BOLT));
            }
        });
    }

    @Override
    public void onBlockMined(PowerUse use, BlockPos pos, BlockState state) {
        if (!state.is(ConventionalBlockTags.ORES) || !use.tryUse(ORE_PAUSE)) {
            return;
        }
        ServerLevel level = use.world();
        int range = (int) use.at(ORE_RANGE);
        for (BlockPos other : BlockPos.withinBoxByManhattanDistance(pos, range, range, range)) {
            // The player can see the ones that touch the hole.
            if (other.distManhattan(pos) > 1 && other.closerThan(pos, range + 0.5) && level.getBlockState(other).is(ConventionalBlockTags.ORES)) {
                pointTo(level, pos, other.immutable());
                return;
            }
        }
    }

    /** Sparks gather for a second and a half on the wall of the hole that the ore is behind. */
    private static void pointTo(ServerLevel level, BlockPos hole, BlockPos ore) {
        Vec3 way = Vec3.atLowerCornerOf(ore.subtract(hole));
        double longest = Math.max(Math.abs(way.x), Math.max(Math.abs(way.y), Math.abs(way.z)));
        Vec3 wall = Vec3.atCenterOf(hole).add(way.scale(0.45 / longest));
        // Again and again, because one spark only lasts two or three ticks.
        for (int tick = 1; tick <= 30; tick += 3) {
            Later.run(tick, () -> level.sendParticles(ParticleTypes.ELECTRIC_SPARK, wall.x, wall.y, wall.z, 4, 0.06, 0.06, 0.06, 0.02));
        }
    }

    @Override
    public void onGuard(PowerUse use, LivingEntity creature) {
        if (use.tryUse(SHOCK_PAUSE)) {
            Lightning.arc(use.world(), use.player().getEyePosition().add(0, -0.4, 0), middle(creature));
            play(use.world(), creature, StormheronPower.SHOCK_SOUND, 0.4F);
            PowerDamage.hurt(use.player(), creature, use.at(SHOCK));
            Targets.hold(creature, STUN);
        }
    }

    @Override
    public void onHurt(PowerUse use, Hurt hurt) {
        if (hurt.source().is(DamageTypeTags.IS_LIGHTNING)) {
            hurt.multiply(0);
            // The bolt also sets fire to the ground right here.
            use.player().addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, SAFE_FROM_FIRE));
        }
    }

    @Override
    public void armourTick(PowerUse use) {
        ServerPlayer player = use.player();
        if (player.isInWater()) {
            // Worked out from how the game moves players, so that each is about as many percent faster as the table says:
            // someone who swims, who wades, and who treads water.
            double factor = player.isSwimming() ? 1.5 : player.onGround() ? 0.4 : 0.8;
            use.modify(Attributes.WATER_MOVEMENT_EFFICIENCY, use.at(RAIN_SPEED) / 100 * factor, AttributeModifier.Operation.ADD_VALUE);
        } else if (player.isInWaterOrRain()) {
            use.modify(Attributes.MOVEMENT_SPEED, use.at(RAIN_SPEED) / 100, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        }
    }

    @Override
    public void glideTick(PowerUse use) {
        ServerPlayer player = use.player();
        if (player.isShiftKeyDown() && use.tryUse(player.isInWaterOrRain() ? BEAT_PAUSE_IN_RAIN : BEAT_PAUSE)) {
            // The client flies by itself, so start from what it reports and send the result back.
            player.setDeltaMovement(player.getKnownMovement().add(player.getLookAngle().scale(use.at(WING_BEAT))));
            player.syncVelocity = true;
            use.world().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(), player.getZ(), 8, 0.6, 0.1, 0.6, 0.05);
            use.world().sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY(), player.getZ(), 12, 0.6, 0.1, 0.6, 0.1);
            play(use.world(), player, StormheronModule.WING_BEAT_SOUND, 0.8F);
        }
    }

    @Override
    protected Object[] numbers(Family family, int level) {
        return switch (family) {
            case MELEE -> new Object[] {DISCHARGE.text(level), JUMPS.text(level)};
            case RANGED -> new Object[] {BOLT.text(level)};
            case TOOLS -> new Object[] {ORE_RANGE.text(level)};
            case GUARD -> new Object[] {SHOCK.text(level)};
            case ARMOUR -> new Object[] {RAIN_SPEED.text(level)};
        };
    }

    private static void play(ServerLevel level, LivingEntity at, SoundEvent sound, float volume) {
        level.playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundSource.PLAYERS, volume, 1);
    }

    private static Vec3 middle(LivingEntity creature) {
        return creature.position().add(0, creature.getBbHeight() * 0.6, 0);
    }
}
