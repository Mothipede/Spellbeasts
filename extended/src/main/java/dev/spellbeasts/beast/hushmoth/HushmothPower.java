package dev.spellbeasts.beast.hushmoth;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.anvilback.AnvilbackPower;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.power.Hit;
import dev.spellbeasts.power.Hurt;
import dev.spellbeasts.power.PowerTargets;
import dev.spellbeasts.power.PowerUse;
import dev.spellbeasts.util.ByLevel;
import dev.spellbeasts.util.ModSounds;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Stealth: harder blows on whoever doesn't see you, Silk Touch, mobs that overlook you, in leggings a quicker sneak, and in
 * boots a softer landing.
 */
public final class HushmothPower extends BeastPower {
    /** Its power at work: wings right beside the ear. */
    static final SoundEvent POWER = ModSounds.register("power.hushmoth");
    /** Parts of the weapon's own damage. */
    private static final ByLevel SNEAK_ATTACK = new ByLevel(0.2F, 0.3F, 0.45F, 0.55F, 0.7F, 0.9F, 1.2F);
    private static final ByLevel FREE_OF_DURABILITY = new ByLevel(0.15F, 0.25F, 0.35F, 0.45F, 0.55F, 0.65F, 0.75F);
    private static final ByLevel FORGET_SECONDS = new ByLevel(1, 1.3F, 1.7F, 2, 2.4F, 2.8F, 3.5F);
    private static final int FORGET_PAUSE = 8 * 20;
    private static final ByLevel NOTICED_LATER = new ByLevel(0.08F, 0.12F, 0.18F, 0.24F, 0.3F, 0.38F, 0.5F);
    /** Leggings only, in parts of the walking speed. Swift Sneak adds 0.15 for each of its three levels, and sneaking has 0.3. */
    private static final ByLevel SWIFT_SNEAK = new ByLevel(0.08F, 0.12F, 0.17F, 0.22F, 0.28F, 0.36F, 0.45F);
    /** Boots only. Weaker than Feather Falling, which takes off 12 % for each of its four levels. */
    private static final ByLevel SOFT_LANDING = new ByLevel(0.08F, 0.12F, 0.16F, 0.2F, 0.24F, 0.3F, 0.36F);

    /** For the pair Light Fingers. By id, so that the two beasts don't need each other's code. */
    private static final Identifier GOLDWING = Spellbeasts.id("goldwing");
    /** For the pair Backstab. */
    private static final Identifier RAZORBACK = Spellbeasts.id("razorback");
    private static final int BACKSTAB_PAUSE = 3 * 20;
    /** Ores and crops. */
    private static final TagKey<Block> LOVES_FORTUNE = TagKey.create(Registries.BLOCK, Spellbeasts.id("loves_fortune"));

    @Override
    public void onHit(PowerUse use, Hit hit) {
        sneakAttack(use, hit);
    }

    @Override
    public void onProjectileHit(PowerUse use, Hit hit) {
        sneakAttack(use, hit);
    }

    private static void sneakAttack(PowerUse use, Hit hit) {
        LivingEntity target = hit.target();
        boolean behind = isBehind(use.player(), target);
        if (behind && backstab(use, hit)) {
            return;
        }
        // Bosses always notice. The Ender Dragon never says whom it is after, so it would seem unaware for ever.
        boolean unnoticed = target instanceof Mob mob && mob.getTarget() != use.player()
                && !target.is(ConventionalEntityTypeTags.BOSSES);
        if (unnoticed || behind) {
            hit.add(hit.damage() * use.at(SNEAK_ATTACK));
            hit.afterwards(() -> {
                use.world().sendParticles(ParticleTypes.WHITE_ASH, target.getX(), target.getY(0.6), target.getZ(), 12, 0.3, 0.3, 0.3, 0);
                playSound(use);
            });
        }
    }

    /** Backstab: triples the weapon's own damage, instead of the usual bonus. Returns false if the pair isn't there or ready. */
    private static boolean backstab(PowerUse use, Hit hit) {
        // A hasty blow gets the usual bonus and leaves the pause alone.
        if (use.family() != Family.MELEE || hit.charge() < 0.9F || BeastItems.level(use.stack(), RAZORBACK) == 0
                || !use.tryUse(BACKSTAB_PAUSE)) {
            return false;
        }
        LivingEntity target = hit.target();
        hit.add(hit.damage() * 2);
        hit.afterwards(() -> {
            // Few, because the Razorback adds 8 of its own to the same hit.
            use.world().sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 4, 0.3, 0.3, 0.3, 0.6);
            use.world().playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1, 0.7F);
        });
        return true;
    }

    /** Whether someone stands in the half that a creature doesn't face, the half where a shield wouldn't help it either. */
    public static boolean isBehind(LivingEntity attacker, LivingEntity target) {
        Vec3 to = attacker.position().subtract(target.position());
        // The Ender Dragon is the one creature whose rotation points to its tail. It never turns its head on purpose either.
        float facing = target instanceof EnderDragon ? target.getYRot() + 180 : target.getYHeadRot();
        return to.dot(Vec3.directionFromRotation(0, facing)) < 0;
    }

    @Override
    public int dropEnchantment(PowerUse use, ResourceKey<Enchantment> enchantment, @Nullable BlockState block) {
        return enchantment == Enchantments.SILK_TOUCH && silkTouches(use, block) ? 1 : 0;
    }

    /**
     * Whether this block comes out whole. With a Goldwing in the same tool (Light Fingers) it doesn't if it is an ore or a
     * crop, because Silk Touch would take the Goldwing's Fortune away.
     */
    private static boolean silkTouches(PowerUse use, @Nullable BlockState block) {
        boolean leaveToGoldwing = block != null && block.is(LOVES_FORTUNE) && BeastItems.level(use.stack(), GOLDWING) > 0;
        return !use.player().isShiftKeyDown() && !leaveToGoldwing;
    }

    @Override
    public void onBlockMined(PowerUse use, BlockPos pos, BlockState state) {
        // Without a sound: this happens for every single block.
        if (silkTouches(use, state)) {
            use.world().sendParticles(ParticleTypes.WHITE_ASH, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0);
        }
    }

    @Override
    public int onDurabilityLoss(ItemStack stack, int level, int amount) {
        boolean free = Family.of(stack).contains(Family.TOOLS) && ThreadLocalRandom.current().nextFloat() < FREE_OF_DURABILITY.at(level);
        return free ? 0 : amount;
    }

    @Override
    public void onGuard(PowerUse use, LivingEntity creature) {
        // Asked first, so that a creature that can't forget doesn't use up the pause.
        if (creature instanceof Mob mob && Forgetting.canForget(mob) && use.tryUse(FORGET_PAUSE)) {
            Forgetting.forget(mob, use.player(), Math.round(use.at(FORGET_SECONDS) * 20));
            playSound(use);
        }
    }

    private static void playSound(PowerUse use) {
        use.world().playSound(null, use.player().blockPosition(), HushmothPower.POWER, SoundSource.PLAYERS, 0.8F, 1);
    }

    /** Leggings: a quicker sneak, through the attribute that Swift Sneak raises. It ends at walking speed. */
    @Override
    public void armourTick(PowerUse use) {
        int leggings = use.levelIn(EquipmentSlot.LEGS);
        if (leggings > 0) {
            use.modify(Attributes.SNEAKING_SPEED, SWIFT_SNEAK.at(leggings), AttributeModifier.Operation.ADD_VALUE);
        }
    }

    /** Boots: a softer landing. */
    @Override
    public void onHurt(PowerUse use, Hurt hurt) {
        int boots = use.levelIn(EquipmentSlot.FEET);
        if (boots > 0 && hurt.source().is(DamageTypeTags.IS_FALL)) {
            hurt.multiply(1 - SOFT_LANDING.at(boots));
        }
    }

    // Armour. The game asks these questions itself, through mixins, so nothing has to be remembered about the player.

    /** How much of their usual range mobs notice this player from: 1 without a Hushmoth in the armour. */
    public static double noticeRange(Player player) {
        int level = wornLevel(player);
        return level == 0 ? 1 : 1 - NOTICED_LATER.at(level);
    }

    /** Whether this player's steps make no vibrations. */
    public static boolean stepsSilently(Player player) {
        return wornLevel(player) > 0;
    }

    /** The highest level of a Hushmoth in the player's armour, or 0. Worn-out pieces do nothing, as with every other power. */
    private static int wornLevel(Player player) {
        int best = 0;
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            ItemStack piece = player.getItemBySlot(slot);
            if (slot.isArmor() && !AnvilbackPower.isWornOut(piece)) {
                best = Math.max(best, BeastItems.level(piece, HushmothModule.TYPE.id()));
            }
        }
        return best;
    }

    @Override
    public @Nullable Component describePair(ItemStack stack, Family family, int level) {
        return family == Family.MELEE && BeastItems.level(stack, RAZORBACK) > 0
                ? Component.translatable("power.spellbeasts.backstab").withStyle(ChatFormatting.GOLD) : null;
    }

    @Override
    protected Object[] numbers(Family family, int level) {
        return switch (family) {
            case MELEE, RANGED -> new Object[] {percent(SNEAK_ATTACK, level)};
            case TOOLS -> new Object[] {percent(FREE_OF_DURABILITY, level)};
            case GUARD -> new Object[] {FORGET_SECONDS.text(level)};
            case ARMOUR -> new Object[] {percent(NOTICED_LATER, level)};
        };
    }

    @Override
    protected Object @Nullable [] pieceNumbers(EquipmentSlot slot, int level) {
        return switch (slot) {
            case LEGS -> new Object[] {percent(SWIFT_SNEAK, level)};
            case FEET -> new Object[] {percent(SOFT_LANDING, level)};
            default -> null;
        };
    }

    private static int percent(ByLevel table, int level) {
        return Math.round(table.at(level) * 100);
    }

    /** From a book it hides its owner: every 4 seconds the nearest hostile mob forgets them. */
    @Override
    public void tickHelping(BeastEntity moth, ServerLevel level, ServerPlayer owner) {
        if (moth.tickCount % 80 == 0) {
            PowerTargets.hostilesNear(level, owner.position(), 12).stream()
                    .filter(mob -> mob instanceof Mob hostile && Forgetting.forget(hostile, owner, 60))
                    .findFirst().ifPresent(mob -> moth.playSound(HushmothModule.BURST, 0.4F, 1.2F));
        }
    }
}
