package dev.spellbeasts.beast.gravemare;

import dev.spellbeasts.extended.mixin.PiercingArrow;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.power.Hit;
import dev.spellbeasts.power.Hurt;
import dev.spellbeasts.power.PowerTargets;
import dev.spellbeasts.power.PowerUse;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.ByLevel;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Death knows its own: Smite, arrows that ride straight through, a sense for the undead, and Soul Speed in boots. */
public final class GravemarePower extends BeastPower {
    /** The power at work. */
    static final SoundEvent POWER = ModSounds.register("power.gravemare");
    /** Health points. Smite gives 2.5 for each of its five levels, so a tamed one of level V is worth Smite IV. */
    private static final ByLevel SMITE = new ByLevel(2.5F, 4, 6, 8, 10, 12.5F, 16);
    private static final ByLevel RIDES_THROUGH = new ByLevel(1, 1, 2, 2, 3, 4, 5);
    private static final ByLevel SENSE_RANGE = new ByLevel(8, 10, 12, 14, 16, 20, 24);
    private static final ByLevel WEAK_SECONDS = new ByLevel(2, 2.5F, 3, 3.5F, 4, 5, 6);
    /** Parts of the damage that the undead do. */
    private static final ByLevel WARD = new ByLevel(0.06F, 0.09F, 0.12F, 0.15F, 0.18F, 0.22F, 0.28F);
    /** Boots only. Soul Speed gives about 40, 50 and 60 %. */
    private static final ByLevel SOUL_SPEED = new ByLevel(0.2F, 0.3F, 0.4F, 0.5F, 0.6F, 0.75F, 0.9F);

    private static final int SENSE_PAUSE = 60;
    private static final int SENSE_LASTS = 60;
    private static final int WEAK_PAUSE = 100;

    @Override
    public void onHit(PowerUse use, Hit hit) {
        LivingEntity target = hit.target();
        if (target.is(EntityTypeTags.SENSITIVE_TO_SMITE)) {
            hit.add(use.at(SMITE));
            hit.afterwards(() -> use.world().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX(), target.getY(0.6), target.getZ(),
                    8, 0.3, 0.3, 0.3, 0.02));
        }
    }

    /** Like Piercing. A trident is no such arrow, and only ever hits one. */
    @Override
    public void onShot(PowerUse use, AbstractArrow shot) {
        int through = (int) use.at(RIDES_THROUGH);
        if (shot.getPierceLevel() < through) {
            ((PiercingArrow) shot).spellbeasts$setPierceLevel((byte) through);
        }
    }

    /** The undead nearby glow through the stone. */
    @Override
    public void onBlockMined(PowerUse use, BlockPos pos, BlockState state) {
        if (!use.tryUse(SENSE_PAUSE)) {
            return;
        }
        for (LivingEntity undead : PowerTargets.hostilesNear(use.world(), Vec3.atCenterOf(pos), use.at(SENSE_RANGE),
                creature -> creature.is(EntityTypeTags.UNDEAD))) {
            undead.addEffect(new MobEffectInstance(MobEffects.GLOWING, SENSE_LASTS, 0, false, false));
        }
    }

    @Override
    public void onGuard(PowerUse use, LivingEntity creature) {
        // Asked first, so that a creature that can't be weakened doesn't use up the pause.
        if (Targets.canControl(creature) && use.tryUse(WEAK_PAUSE)) {
            creature.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, Math.round(use.at(WEAK_SECONDS) * 20)));
            use.world().playSound(null, creature.blockPosition(), GravemarePower.POWER, SoundSource.PLAYERS, 1, 1);
        }
    }

    @Override
    public void onHurt(PowerUse use, Hurt hurt) {
        // Also for what they shoot.
        if (hurt.source().getEntity() instanceof LivingEntity attacker && attacker.is(EntityTypeTags.UNDEAD)) {
            hurt.multiply(1 - use.at(WARD));
        }
    }

    /** Boots: Soul Speed, on soul sand and soul soil, and through every jump that begins there. */
    @Override
    public void armourTick(PowerUse use) {
        int boots = use.levelIn(EquipmentSlot.FEET);
        if (boots > 0 && isOnSoulSand(use.player())) {
            use.modify(Attributes.MOVEMENT_SPEED, SOUL_SPEED.at(boots), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            // So that soul sand doesn't hold the feet.
            use.modify(Attributes.MOVEMENT_EFFICIENCY, 1, AttributeModifier.Operation.ADD_VALUE);
        }
    }

    /** Whether the player stands on it or jumps over it. Armour is asked so rarely that it often finds a runner in the air. */
    private static boolean isOnSoulSand(ServerPlayer player) {
        if (player.isPassenger() || player.isFallFlying() || player.getAbilities().flying) {
            return false;
        }
        BlockPos feet = player.blockPosition();
        // Soul sand is a little lower than a full block, so whoever stands on it has their feet inside. A jump is 1.25 high.
        for (int down = 0; down <= 2; down++) {
            BlockState state = player.level().getBlockState(feet.below(down));
            // Plants that grow on it are no ground.
            if (!state.getCollisionShape(player.level(), feet.below(down)).isEmpty()) {
                return state.is(BlockTags.SOUL_SPEED_BLOCKS);
            }
        }
        return false;
    }

    @Override
    protected Object[] numbers(Family family, int level) {
        return switch (family) {
            case MELEE -> new Object[] {SMITE.text(level)};
            case RANGED -> new Object[] {RIDES_THROUGH.text(level)};
            case TOOLS -> new Object[] {SENSE_RANGE.text(level)};
            case GUARD -> new Object[] {WEAK_SECONDS.text(level)};
            case ARMOUR -> new Object[] {percent(WARD, level)};
        };
    }

    @Override
    protected Object @Nullable [] pieceNumbers(EquipmentSlot slot, int level) {
        return slot == EquipmentSlot.FEET ? new Object[] {percent(SOUL_SPEED, level)} : null;
    }

    private static int percent(ByLevel table, int level) {
        return Math.round(table.at(level) * 100);
    }
}
