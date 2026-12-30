package dev.spellbeasts.beast.emberwolf;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.power.Hit;
import dev.spellbeasts.power.Hurt;
import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.power.PowerTargets;
import dev.spellbeasts.power.PowerUse;
import dev.spellbeasts.util.ByLevel;
import dev.spellbeasts.util.ModSounds;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Fire: weapons set alight, tools smelt, whoever hits the wearer burns, and on the chest it keeps the heat out. With the
 * Stormheron, heavy hits explode.
 */
public final class EmberwolfPower extends BeastPower {
    static final SoundEvent BURN_SOUND = ModSounds.register("power.emberwolf.burn");
    static final SoundEvent THUNDERHEAD_SOUND = ModSounds.register("power.thunderhead");
    /** Warm air lifts an elytra. */
    public static final SoundEvent LIFT_SOUND = ModSounds.register("power.emberwolf.lift");
    // Seconds of fire.
    private static final ByLevel WEAPON = new ByLevel(3, 4, 6, 7, 9, 11, 14);
    private static final ByLevel GUARD_AND_ARMOUR = new ByLevel(2, 3, 4, 5, 6, 7, 9);
    // Percent.
    private static final ByLevel SMELT = new ByLevel(40, 60, 80, 100, 100, 100, 100);
    private static final ByLevel EXTRA_INGOT = new ByLevel(0, 0, 0, 0, 10, 20, 35);
    /** On the chest: less damage from fire, and less time on fire. One level of Fire Protection takes off 8 and 15. */
    private static final ByLevel HEATPROOF = new ByLevel(12, 16, 20, 25, 30, 38, 50);
    /** Blocks between an elytra and the heat that still lifts it. */
    private static final ByLevel LIFT_HEIGHT = new ByLevel(8, 10, 12, 15, 18, 22, 28);
    private static final double LIFT = 0.08;
    private static final double FASTEST_LIFT = 0.6;
    private static final ByLevel THUNDERHEAD = new ByLevel(3, 4, 5, 6, 7, 9, 12);

    private static final double JUMP_RANGE = 4;
    private static final double BLAST_RADIUS = 3;
    private static final int ARMOUR_PAUSE = 2 * 20;
    private static final int BLAST_PAUSE = 3 * 20;
    // Seconds, the same as in the game: for each level of Fire Aspect, and for a burning arrow.
    private static final float FIRE_ASPECT = 4;
    private static final float FLAME = 5;

    /** The other half of the pair, by its id, so that this works whether or not it is installed. */
    private static final Identifier STORMHERON = Spellbeasts.id("stormheron");
    /** Its Silk Touch leaves nothing to smelt. By id for the same reason. */
    private static final Identifier HUSHMOTH = Spellbeasts.id("hushmoth");
    /** What a tool smelts. Not everything a furnace takes: nobody wants charcoal for every log. */
    private static final TagKey<Item> SMELTS = TagKey.create(Registries.ITEM, Spellbeasts.id("emberwolf_smelts"));

    /** On a creature that this power has set alight. */
    private static final AttachmentType<Ember> EMBER = AttachmentRegistry.create(Spellbeasts.id("ember"));

    /** Whose fire it is, how long it lasts, and the game time at which it is out. */
    private record Ember(UUID player, float seconds, long end) {
    }

    public static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> jump(victim));
    }

    // Melee and ranged

    @Override
    public void onHit(PowerUse use, Hit hit) {
        // A mace that falls far enough smashes, also when the game doesn't call it critical.
        boolean smash = use.stack().getItem() instanceof MaceItem && MaceItem.canSmashAttack(use.player());
        strike(use, hit, hit.critical() || smash);
    }

    @Override
    public void onProjectileHit(PowerUse use, Hit hit) {
        strike(use, hit, hit.critical());
    }

    private static void strike(PowerUse use, Hit hit, boolean heavy) {
        LivingEntity target = hit.target();
        UUID player = use.player().getUUID();
        float seconds = bonusFor(target, use.at(WEAPON)) + enchantedFire(use, hit);
        if (target instanceof Player || target instanceof AbstractGolem) {
            // A shield may still stop the hit, or a Mending Stag in the same bow may turn it into healing.
            hit.afterwards(() -> ignite(target, player, seconds));
        } else {
            // At once, so that an animal killed by this very blow drops cooked meat.
            ignite(target, player, seconds);
            hit.afterwards(() -> credit(target, player, seconds));
        }
        int pair = use.pairLevel(STORMHERON);
        if (heavy && pair > 0) {
            hit.afterwards(() -> {
                if (use.tryUse(BLAST_PAUSE)) {
                    explode(use, target, THUNDERHEAD.at(pair));
                }
            });
        }
    }

    /** Players burn half as long, like all bonuses against them. */
    private static float bonusFor(LivingEntity victim, float seconds) {
        return victim instanceof Player ? seconds / 2 : seconds;
    }

    /** Seconds from Fire Aspect or Flame. The game itself would only keep the longer of the two fires. */
    private static float enchantedFire(PowerUse use, Hit hit) {
        if (hit.projectile() != null) {
            return hit.projectile().isOnFire() ? FLAME : 0;
        }
        return FIRE_ASPECT * enchantment(use, Enchantments.FIRE_ASPECT);
    }

    private static int enchantment(PowerUse use, ResourceKey<Enchantment> key) {
        return EnchantmentHelper.getItemEnchantmentLevel(
                use.world().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key), use.stack());
    }

    private static void ignite(LivingEntity victim, UUID player, float seconds) {
        if (victim.fireImmune() || !(victim.level() instanceof ServerLevel level)) {
            return;
        }
        victim.igniteForSeconds(seconds);
        victim.setAttached(EMBER, new Ember(player, seconds, level.getGameTime() + Math.round(seconds * 20)));
        credit(victim, player, seconds);
        level.sendParticles(ParticleTypes.FLAME, victim.getX(), victim.getY(0.5), victim.getZ(), 10, 0.3, 0.4, 0.3, 0.02);
        level.playSound(null, victim, EmberwolfPower.BURN_SOUND, SoundSource.PLAYERS, 0.5F, 1);
    }

    /**
     * If it burns to death, that is still this player's kill, with experience and all. Needed again after a hit, because
     * the hit itself makes the game remember its player for only 5 seconds.
     */
    private static void credit(LivingEntity victim, UUID player, float seconds) {
        if (!victim.fireImmune()) {
            victim.setLastHurtByPlayer(player, Math.max(100, Math.round(seconds * 20)));
        }
    }

    /** When something dies in this fire, the nearest hostile mob catches it. */
    private static void jump(LivingEntity victim) {
        Ember ember = victim.getAttached(EMBER);
        if (ember == null || !victim.isOnFire() || !(victim.level() instanceof ServerLevel level)
                || level.getGameTime() > ember.end) {
            return;
        }
        for (LivingEntity next : PowerTargets.hostilesNear(level, victim.position(), JUMP_RANGE)) {
            if (!next.isOnFire() && !next.fireImmune()) {
                Vec3 way = next.position().subtract(victim.position());
                for (int i = 0; i < 8; i++) {
                    level.sendParticles(ParticleTypes.FLAME, victim.getX() + way.x * i / 8, victim.getY(0.5) + way.y * i / 8,
                            victim.getZ() + way.z * i / 8, 1, 0, 0, 0, 0);
                }
                ignite(next, ember.player, ember.seconds);
                return;
            }
        }
    }

    /** Thunderhead: hurts the target and every hostile mob around it. Breaks no blocks. */
    private static void explode(PowerUse use, LivingEntity target, float damage) {
        ServerLevel level = use.world();
        // The target always counts, also if it is a cow.
        Set<LivingEntity> victims = new LinkedHashSet<>(List.of(target));
        victims.addAll(PowerTargets.hostilesNear(level, target.position(), BLAST_RADIUS));
        level.sendParticles(ParticleTypes.EXPLOSION, target.getX(), target.getY(0.5), target.getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY(0.5), target.getZ(), 25, 1.2, 0.7, 1.2, 0.3);
        level.playSound(null, target, EmberwolfPower.THUNDERHEAD_SOUND, SoundSource.PLAYERS, 0.8F, 1);
        victims.forEach(victim -> PowerDamage.hurt(use.player(), victim, damage));
    }

    // Tools

    @Override
    public void modifyDrops(PowerUse use, LootContext loot, List<ItemStack> drops) {
        ServerLevel level = use.world();
        // Sneaking keeps drops raw. With a Hushmoth in the same tool it smelts them, because it turns off the Silk Touch.
        boolean keepsRaw = use.player().isShiftKeyDown() && BeastItems.level(use.stack(), HUSHMOTH) == 0;
        // The Silk Touch of a Hushmoth counts here too.
        if (use.family() != Family.TOOLS || keepsRaw || enchantment(use, Enchantments.SILK_TOUCH) > 0
                || drops.stream().noneMatch(drop -> drop.is(SMELTS))
                || level.getRandom().nextFloat() * 100 >= use.at(SMELT)) {
            return;
        }
        boolean extra = level.getRandom().nextFloat() * 100 < use.at(EXTRA_INGOT);
        drops.replaceAll(drop -> drop.is(SMELTS) ? smelt(level, drop, extra) : drop);
        Vec3 at = loot.getOptional(LootContextParams.ORIGIN) instanceof Vec3 origin ? origin : use.player().position();
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 8, 0.25, 0.25, 0.25, 0.01);
        level.playSound(null, at.x, at.y, at.z, EmberwolfPower.BURN_SOUND, SoundSource.BLOCKS, 0.25F, 1.4F);
    }

    /** @param extra whether a raw metal gives one more ingot */
    private static ItemStack smelt(ServerLevel level, ItemStack raw, boolean extra) {
        SingleRecipeInput input = new SingleRecipeInput(raw);
        return level.recipeAccess().getRecipeFor(RecipeType.SMELTING, input, level).map(recipe -> {
            ItemStack smelted = recipe.value().assemble(input);
            smelted.setCount(smelted.getCount() * raw.getCount());
            if (extra && raw.is(ConventionalItemTags.RAW_MATERIALS)) {
                smelted.grow(1);
            }
            return smelted;
        }).orElse(raw);
    }

    // Guard and armour

    @Override
    public void onGuard(PowerUse use, LivingEntity creature) {
        burnAttacker(use, creature);
    }

    @Override
    public void armourTick(PowerUse use) {
        int chest = use.levelIn(EquipmentSlot.CHEST);
        if (chest > 0) {
            // The attribute that Fire Protection lowers.
            use.modify(Attributes.BURNING_TIME, -HEATPROOF.at(chest) / 100, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        }
    }

    @Override
    public void onHurt(PowerUse use, Hurt hurt) {
        int chest = use.levelIn(EquipmentSlot.CHEST);
        if (chest > 0 && hurt.source().is(DamageTypeTags.IS_FIRE)) {
            hurt.multiply(1 - HEATPROOF.at(chest) / 100);
        }
        LivingEntity attacker = hurt.meleeAttacker();
        if (attacker != null && !attacker.fireImmune() && use.tryUse(ARMOUR_PAUSE)) {
            burnAttacker(use, attacker);
        }
    }

    /** Not a pet or a friend: unlike with weapons, shields and rods, nobody has asked about that before armour. */
    private static void burnAttacker(PowerUse use, LivingEntity attacker) {
        if (PowerTargets.mayHarm(use.player(), attacker)) {
            ignite(attacker, use.player().getUUID(), bonusFor(attacker, use.at(GUARD_AND_ARMOUR)));
        }
    }

    /**
     * Elytra extra: heat below lifts a gliding player. Call it every tick on the client that controls the player, because
     * only that one can move them smoothly.
     *
     * @return whether warm air is lifting the player now
     */
    public static boolean lift(Player player) {
        int level = BeastItems.level(player.getItemBySlot(EquipmentSlot.CHEST), EmberwolfModule.TYPE.id());
        if (level == 0 || !player.isFallFlying() || !isHeatBelow(player, (int) LIFT_HEIGHT.at(level))) {
            return false;
        }
        Vec3 movement = player.getDeltaMovement();
        if (movement.y < FASTEST_LIFT) {
            player.setDeltaMovement(movement.x, Math.min(movement.y + LIFT, FASTEST_LIFT), movement.z);
        }
        return true;
    }

    /** Whether the first thing below the player is hot. */
    private static boolean isHeatBelow(Player player, int height) {
        BlockPos.MutableBlockPos pos = player.blockPosition().mutable();
        for (int i = 0; i <= height; i++) {
            BlockState state = player.level().getBlockState(pos);
            if (!state.isAir()) {
                return state.is(BlockTags.FIRE) || state.getFluidState().is(FluidTags.LAVA) || CampfireBlock.isLitCampfire(state);
            }
            pos.move(0, -1, 0);
        }
        return false;
    }

    @Override
    public @Nullable Component describePair(ItemStack stack, Family family, int level) {
        int pair = Math.min(level, BeastItems.level(stack, STORMHERON));
        return pair == 0 || family != Family.MELEE && family != Family.RANGED ? null
                : Component.translatable("power.spellbeasts.thunderhead", THUNDERHEAD.text(pair)).withStyle(ChatFormatting.GOLD);
    }

    @Override
    protected Object[] numbers(Family family, int level) {
        return switch (family) {
            case MELEE, RANGED -> new Object[] {WEAPON.text(level)};
            case TOOLS -> new Object[] {SMELT.text(level), EXTRA_INGOT.at(level) == 0 ? ""
                    : Component.translatable("power.spellbeasts.emberwolf.tools.extra", EXTRA_INGOT.text(level))};
            case GUARD -> new Object[] {GUARD_AND_ARMOUR.text(level)};
            case ARMOUR -> new Object[] {GUARD_AND_ARMOUR.text(level), LIFT_HEIGHT.text(level)};
        };
    }

    @Override
    protected Object @Nullable [] pieceNumbers(EquipmentSlot slot, int level) {
        return slot == EquipmentSlot.CHEST ? new Object[] {HEATPROOF.text(level)} : null;
    }
}
