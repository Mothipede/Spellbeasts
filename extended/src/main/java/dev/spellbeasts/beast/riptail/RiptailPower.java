package dev.spellbeasts.beast.riptail;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.emberwolf.Emberwolf;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.power.Hit;
import dev.spellbeasts.power.PowerTargets;
import dev.spellbeasts.power.PowerUse;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.power.Wet;
import dev.spellbeasts.util.ByLevel;
import dev.spellbeasts.util.ModSounds;
import java.util.LinkedHashSet;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * At home in the water: Respiration in any armour, Aqua Affinity in a helmet, Depth Strider in boots, Impaling in weapons,
 * tools that dig and shots that fly under water, and a wave from the shield.
 */
public final class RiptailPower extends BeastPower {
    /** The power at work: a wave. */
    static final SoundEvent POWER = ModSounds.register("power.riptail");
    private static final ByLevel IMPALING = new ByLevel(2, 3.5F, 5, 6.5F, 8, 10, 13);
    /** How far a fully drawn shot goes under water, in blocks. Without a beast it is about 10. */
    private static final ByLevel UNDER_WATER = new ByLevel(14, 18, 22, 28, 36, 46, 60);
    /** The part of the digging speed on land. */
    private static final ByLevel DIGGING = new ByLevel(0.4F, 0.6F, 0.8F, 1, 1, 1.2F, 1.5F);
    private static final ByLevel WAVE_RADIUS = new ByLevel(2, 2.5F, 3, 3, 3.5F, 4, 5);
    private static final ByLevel WAVE_THROW = new ByLevel(3, 3.5F, 4, 5, 6, 7, 9);
    private static final ByLevel BREATH = new ByLevel(1, 1.5F, 2, 2.5F, 3, 4, 6);
    /** The part of the water's drag that is gone. All of it is Depth Strider III, and there is no more than that. */
    private static final ByLevel STRIDING = new ByLevel(0.25F, 0.4F, 0.6F, 0.8F, 1, 1, 1);

    private static final int WAVE_PAUSE = 80;
    private static final int SOAKED = 80;
    /** The seconds that a player can hold their breath without any help. */
    private static final int LUNGS = 15;
    /** The speed of an arrow at full draw, in blocks a tick. */
    private static final float FULL_DRAW = 3;
    /** By how much the game slows the digging of someone without ground under the feet. */
    private static final int AFLOAT = 5;
    /** What Aqua Affinity multiplies the digging speed under water with. */
    private static final int AQUA_AFFINITY = 5;

    /** How much of its speed a shot keeps in each tick under water. Clients fly their own copy of it, so they have to know. */
    private static final AttachmentType<Float> GLIDES = AttachmentRegistry.create(Spellbeasts.id("glides_under_water"),
            builder -> builder.syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.all()));

    // Weapons

    @Override
    public void onHit(PowerUse use, Hit hit) {
        LivingEntity target = hit.target();
        if (Wet.isWet(target)) {
            hit.add(use.at(IMPALING));
            hit.afterwards(() -> use.world().sendParticles(ParticleTypes.SPLASH, target.getX(), target.getY(0.6), target.getZ(),
                    12, 0.3, 0.3, 0.3, 0.1));
        }
    }

    @Override
    public void onProjectileHit(PowerUse use, Hit hit) {
        onHit(use, hit);
    }

    @Override
    public void onShot(PowerUse use, AbstractArrow shot) {
        // The water only slows it from the second tick on. Losing this share of its speed in each of them, it comes to rest
        // after just that way.
        shot.setAttached(GLIDES, 1 - FULL_DRAW / (use.at(UNDER_WATER) - FULL_DRAW));
    }

    /** How much of its speed this shot keeps in each tick under water. A trident keeps more than most by itself. */
    public static float waterInertia(AbstractArrow shot, float vanilla) {
        return Math.max(vanilla, shot.getAttachedOrElse(GLIDES, 0F));
    }

    // Digging

    @Override
    public void wornTick(PowerUse use) {
        ServerPlayer player = use.player();
        if (use.stack() == player.getMainHandItem() && Family.of(use.stack()).contains(Family.TOOLS)) {
            // A tool also makes up for having no ground under the feet, which Aqua Affinity doesn't. Asked every 10 ticks, so
            // whoever touches the ground digs faster for up to half a second.
            boolean isAfloat = !player.onGround() && player.isEyeInFluid(FluidTags.WATER);
            digUnderWater(use, use.at(DIGGING) * (isAfloat ? AFLOAT : 1));
        }
    }

    /** @param share the part of the speed on land that the player should dig with, however much Aqua Affinity does already */
    private static void digUnderWater(PowerUse use, float share) {
        ServerPlayer player = use.player();
        boolean hasAffinity = EnchantmentHelper.getEnchantmentLevel(player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.AQUA_AFFINITY), player) > 0;
        double more = share / (hasAffinity ? AQUA_AFFINITY : 1) - player.getAttributeBaseValue(Attributes.SUBMERGED_MINING_SPEED);
        if (more > 0) {
            use.modify(Attributes.SUBMERGED_MINING_SPEED, more, Operation.ADD_VALUE);
        }
    }

    // Armour

    @Override
    public void armourTick(PowerUse use) {
        use.modify(Attributes.OXYGEN_BONUS, use.at(BREATH), Operation.ADD_VALUE);
        int helmet = use.levelIn(EquipmentSlot.HEAD);
        if (helmet > 0) {
            digUnderWater(use, DIGGING.at(helmet));
        }
        int boots = use.levelIn(EquipmentSlot.FEET);
        if (boots > 0) {
            use.modify(Attributes.WATER_MOVEMENT_EFFICIENCY, STRIDING.at(boots), Operation.ADD_VALUE);
        }
    }

    // Guard

    /** A wave from the player's feet. What hangs on a rod stays on it, and only everything round it is washed away. */
    @Override
    public void onGuard(PowerUse use, LivingEntity creature) {
        if (!use.tryUse(WAVE_PAUSE)) {
            return;
        }
        ServerPlayer player = use.player();
        boolean isHooked = use.stack().getItem() instanceof FishingRodItem;
        // The creature first: it may be a player, who is never among the hostile mobs.
        Set<LivingEntity> washed = new LinkedHashSet<>();
        washed.add(creature);
        washed.addAll(PowerTargets.hostilesNear(use.world(), creature.position(), use.at(WAVE_RADIUS)));
        for (LivingEntity each : washed) {
            Wet.soak(each, SOAKED);
            if (each instanceof Emberwolf wolf) {
                // Water is water: it does to the wolf what rain does.
                wolf.soak();
            }
            if (!(isHooked && each == creature) && PowerTargets.tryThrow(each)) {
                Targets.toss(each, each.position().subtract(player.position()), use.at(WAVE_THROW) / Targets.THROW_LENGTH);
            }
        }
        Vec3 middle = player.position().lerp(creature.position(), 0.6);
        use.world().sendParticles(ParticleTypes.SPLASH, middle.x, middle.y + 0.4, middle.z, 40, 0.8, 0.3, 0.8, 0.2);
        use.world().playSound(null, middle.x, middle.y, middle.z, RiptailPower.POWER, SoundSource.PLAYERS, 0.8F, 1);
    }

    // Texts

    @Override
    protected Object[] numbers(Family family, int level) {
        return switch (family) {
            case MELEE -> new Object[] {IMPALING.text(level)};
            case RANGED -> new Object[] {UNDER_WATER.text(level), IMPALING.text(level)};
            case TOOLS -> new Object[] {percent(DIGGING, level)};
            case GUARD -> new Object[] {WAVE_THROW.text(level)};
            case ARMOUR -> new Object[] {Math.round(LUNGS * (1 + BREATH.at(level)))};
        };
    }

    @Override
    protected Object @Nullable [] pieceNumbers(EquipmentSlot slot, int level) {
        return switch (slot) {
            case HEAD -> new Object[] {percent(DIGGING, level)};
            case FEET -> new Object[] {percent(STRIDING, level)};
            default -> null;
        };
    }

    private static int percent(ByLevel table, int level) {
        return Math.round(table.at(level) * 100);
    }
}
