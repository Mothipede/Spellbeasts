package dev.spellbeasts.beast.razorback;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.item.WeaponKind;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.power.Hit;
import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.power.PowerTargets;
import dev.spellbeasts.power.PowerUse;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.ByLevel;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.LevelBasedValue;
import net.minecraft.world.item.enchantment.effects.ApplyEntityImpulse;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Raw strength: harder hits, quicker digging, a shove for whoever is in the way, and a leap behind every stab of a spear. */
public final class RazorbackPower extends BeastPower {
    private static final ByLevel MELEE = new ByLevel(1, 1.5F, 2.5F, 3, 3.5F, 4.5F, 6);
    private static final ByLevel RANGED = new ByLevel(2, 3.5F, 6, 7.5F, 9.5F, 12, 15);
    /** The most that momentum adds to the digging speed, in percent. */
    private static final ByLevel MOMENTUM = new ByLevel(20, 30, 45, 60, 75, 90, 120);
    private static final ByLevel GUARD = new ByLevel(1, 1.5F, 2, 3, 4, 5, 6);
    private static final ByLevel HEADBUTT = new ByLevel(2, 2.5F, 3, 4, 5, 6, 8);

    /** How far a stab with a spear carries the player over flat ground, in blocks. A level of Lunge is about one block. */
    private static final ByLevel LUNGE = new ByLevel(1, 1.2F, 1.5F, 1.8F, 2.2F, 2.6F, 3);
    /** The push of one level of Lunge. */
    private static final float PUSH_FOR_A_BLOCK = 0.458F;
    /** Exhaustion for a stab that carries the player, half of what the first level of Lunge takes. 4 cost a point of food. */
    private static final float LUNGE_HUNGER = 2;

    /** Percent for each block. */
    private static final int MOMENTUM_STEP = 4;
    private static final int MOMENTUM_LASTS = 40;
    private static final int HEADBUTT_PAUSE = 80;
    private static final double THROW = 1;

    private static final AttachmentType<Momentum> DIGGING = AttachmentRegistry.create(Spellbeasts.id("razorback_momentum"));

    /** What a player has dug without a break: the bonus in percent, and the game time of the last block. */
    private record Momentum(int bonus, long lastBlock) {
        private static final Momentum NONE = new Momentum(0, 0);

        private static Momentum of(ServerPlayer player) {
            Momentum momentum = player.getAttachedOrElse(DIGGING, NONE);
            return player.level().getGameTime() - momentum.lastBlock > MOMENTUM_LASTS ? NONE : momentum;
        }
    }

    @Override
    public void onHit(PowerUse use, Hit hit) {
        hit.add(use.at(MELEE));
        hit.afterwards(() -> show(use, hit.target()));
    }

    /** Spears: the boar's charge. It adds to the push of Lunge, and works when Lunge would, but not while the player sneaks. */
    @Override
    public void onStab(PowerUse use) {
        ServerPlayer player = use.player();
        if (player.isShiftKeyDown() || player.isPassenger() || player.isFallFlying() || player.isInWater()
                || !player.isCreative() && !player.getFoodData().hasEnoughFood()) {
            return;
        }
        player.causeFoodExhaustion(LUNGE_HUNGER);
        // The game's own push for Lunge, so that it feels the same: level with the ground, however the player looks.
        new ApplyEntityImpulse(new Vec3(0, 0, 1), new Vec3(1, 0, 1), LevelBasedValue.constant(use.at(LUNGE) * PUSH_FOR_A_BLOCK))
                .apply(use.world(), use.level(), new EnchantedItemInUse(use.stack(), EquipmentSlot.MAINHAND, player), player, player.position());
        show(use, player);
    }

    @Override
    public void onProjectileHit(PowerUse use, Hit hit) {
        // A trident can't be thrown before it is fully drawn.
        if (hit.critical() || hit.projectile() instanceof ThrownTrident) {
            hit.add(use.at(RANGED));
            hit.afterwards(() -> show(use, hit.target()));
        }
    }

    @Override
    public void onBlockMined(PowerUse use, BlockPos pos, BlockState state) {
        int before = Momentum.of(use.player()).bonus;
        int most = (int) use.at(MOMENTUM);
        int now = Math.min(before + MOMENTUM_STEP, most);
        use.player().setAttached(DIGGING, new Momentum(now, use.world().getGameTime()));
        Vec3 centre = Vec3.atCenterOf(pos);
        // More sparks as it builds up, and a grunt once at the top.
        use.world().sendParticles(ParticleTypes.CRIT, centre.x, centre.y, centre.z, 1 + 7 * now / most, 0.3, 0.3, 0.3, 0.1);
        if (now == most && before < most) {
            grunt(use, centre);
        }
    }

    @Override
    public void wornTick(PowerUse use) {
        boolean isTool = use.stack() == use.player().getMainHandItem() && Family.of(use.stack()).contains(Family.TOOLS);
        int bonus = isTool ? Momentum.of(use.player()).bonus : 0;
        if (bonus > 0) {
            use.modify(Attributes.BLOCK_BREAK_SPEED, bonus / 100.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        }
    }

    @Override
    public void onGuard(PowerUse use, LivingEntity creature) {
        Vec3 away = creature.position().subtract(use.player().position());
        if (use.stack().getItem() instanceof FishingRodItem) {
            reel(creature, away);
        } else {
            Targets.toss(creature, away, THROW);
        }
        PowerDamage.hurt(use.player(), creature, use.at(GUARD));
        show(use, creature);
    }

    /** Throws a creature to the player's feet. The rod has pulled it already, and what it did better stays. */
    private static void reel(LivingEntity creature, Vec3 away) {
        Vec3 pulled = creature.getDeltaMovement();
        Targets.toss(creature, away.reverse(), Math.min(THROW * 1.5, away.horizontalDistance() / Targets.THROW_LENGTH));
        Vec3 thrown = creature.getDeltaMovement();
        Vec3 faster = thrown.horizontalDistanceSqr() > pulled.horizontalDistanceSqr() ? thrown : pulled;
        creature.setDeltaMovement(faster.x, Math.max(pulled.y, thrown.y), faster.z);
    }

    @Override
    public void armourTick(PowerUse use) {
        ServerPlayer player = use.player();
        if (!player.isSprinting()) {
            return;
        }
        Vec3 ahead = Vec3.directionFromRotation(0, player.getYRot());
        // Up to 2.5 blocks ahead, about as far as the player runs until this is asked again.
        PowerTargets.hostilesNear(use.world(), player.position().add(ahead), 1.5).stream()
                .filter(player::hasLineOfSight).findFirst()
                .filter(victim -> use.tryUse(HEADBUTT_PAUSE))
                .ifPresent(victim -> {
                    PowerDamage.hurt(player, victim, use.at(HEADBUTT));
                    Targets.toss(victim, ahead, THROW);
                    show(use, victim);
                });
    }

    private static void show(PowerUse use, LivingEntity victim) {
        use.world().sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.6), victim.getZ(), 8, 0.3, 0.3, 0.3, 0.2);
        grunt(use, victim.position());
    }

    private static void grunt(PowerUse use, Vec3 at) {
        use.world().playSound(null, at.x, at.y, at.z, Razorback.GRUNT, SoundSource.PLAYERS, 0.4F, 1);
    }

    @Override
    protected Object[] numbers(Family family, int level) {
        return switch (family) {
            case MELEE -> new Object[] {MELEE.text(level)};
            case RANGED -> new Object[] {RANGED.text(level)};
            case TOOLS -> new Object[] {MOMENTUM.text(level)};
            case GUARD -> new Object[] {GUARD.text(level)};
            case ARMOUR -> new Object[] {HEADBUTT.text(level)};
        };
    }

    @Override
    protected Object @Nullable [] weaponNumbers(WeaponKind kind, int level) {
        return kind == WeaponKind.SPEAR ? new Object[] {LUNGE.text(level)} : null;
    }
}
