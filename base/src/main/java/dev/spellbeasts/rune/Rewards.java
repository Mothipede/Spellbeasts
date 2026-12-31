package dev.spellbeasts.rune;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.bestiary.Bestiary;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.trophy.Trophies;
import dev.spellbeasts.util.ModSounds;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;

/** What a win gives: higher enchantments on items with a rune, by the ordinary rules of the game. */
public final class Rewards {
    /** Whoever is this close to the beast when it dies shares the win. */
    private static final double SHARED_WITHIN = 32;

    /** Everyone who stood by the one who beat it wins too. */
    public static void beaten(ServerPlayer winner, BeastEntity beast) {
        for (ServerPlayer player : winner.level().players()) {
            if (player == winner || player.isAlive() && !player.isSpectator() && player.distanceToSqr(beast) < SHARED_WITHIN * SHARED_WITHIN) {
                Bestiary.meet(player, beast);
                win(player, beast.beastType(), beast.prize());
                Trophies.award(player, beast);
            }
        }
    }

    /**
     * One of the enchantments of this beast, by chance, goes up on as many items with a rune as the prize
     * allows, those in use first. Only enchantments
     * come into question that at least one of them can take.
     *
     * @return whether anything was improved
     */
    public static boolean win(ServerPlayer player, BeastType<?> type, Prize prize) {
        List<ResourceKey<Enchantment>> gives = type.gives(player.level().dimension() == Level.NETHER);
        if (!SpellbeastsConfig.get().runes || gives.isEmpty()) {
            return false;
        }
        Registry<Enchantment> all = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        List<ItemStack> runed = Runes.carried(player);
        List<Holder<Enchantment>> useful = new ArrayList<>();
        // A data pack may have taken one out of the game.
        gives.forEach(key -> all.get(key).filter(one -> runed.stream().anyMatch(stack -> canRaise(player, stack, one))).ifPresent(useful::add));
        if (useful.isEmpty()) {
            player.sendSystemMessage(Component.translatable(runed.isEmpty() ? "spellbeasts.reward.no_rune" : "spellbeasts.reward.nothing"));
            return false;
        }
        Holder<Enchantment> chosen = Util.getRandom(useful, player.getRandom());
        List<ItemStack> raised = runed.stream().filter(stack -> canRaise(player, stack, chosen)).limit(prize.items())
                .map(stack -> Runes.asEnchantable(player, stack)).toList();
        raised.forEach(stack -> raise(player, stack, chosen, prize.levels()));
        chosen.unwrapKey().ifPresent(key -> Bestiary.note(player, Set.of(Bestiary.gives(type, key))));
        celebrate(player, raised, Component.translatable("spellbeasts.reward.raised", chosen.value().description(), names(raised)));
        raised.forEach(Runes::wear);
        return true;
    }

    /**
     * Every enchantment that is already on an item with a rune goes up, for the big bosses of the game.
     *
     * @return whether anything was improved
     */
    public static boolean raiseAll(ServerPlayer player, int levels) {
        return raiseAll(player, levels, stack -> true);
    }

    /** The same, but only on the items that {@code which} picks. */
    public static boolean raiseAll(ServerPlayer player, int levels, Predicate<ItemStack> which) {
        if (!SpellbeastsConfig.get().runes) {
            return false;
        }
        Set<ItemStack> raised = new LinkedHashSet<>();
        for (ItemStack stack : Runes.carried(player).stream().filter(which).toList()) {
            // A copy, because raising changes the set.
            for (Holder<Enchantment> one : List.copyOf(EnchantmentHelper.getEnchantmentsForCrafting(stack).keySet())) {
                if (canRaise(player, stack, one)) {
                    raise(player, stack, one, levels);
                    raised.add(stack);
                }
            }
        }
        if (raised.isEmpty()) {
            return false;
        }
        celebrate(player, raised, Component.translatable("spellbeasts.reward.raised_all", names(raised)));
        raised.forEach(Runes::wear);
        return true;
    }

    /** By the {@link EnchantmentRules}: the item is made for it (a plain book for all, an enchanted one for what it holds), has nothing that clashes with it, and isn't at its limit. */
    private static boolean canRaise(ServerPlayer player, ItemStack stack, Holder<Enchantment> enchantment) {
        var present = EnchantmentHelper.getEnchantmentsForCrafting(stack);
        int level = present.getLevel(enchantment);
        return level < EnchantmentRules.get().limit(player, stack, enchantment) && (level > 0 || (stack.is(Items.BOOK) || enchantment.value().canEnchant(stack))
                && present.keySet().stream().allMatch(other -> EnchantmentRules.get().goTogether(stack, enchantment, other)));
    }

    private static void raise(ServerPlayer player, ItemStack stack, Holder<Enchantment> enchantment, int levels) {
        EnchantmentHelper.updateEnchantments(stack, now ->
                now.set(enchantment, Math.min(now.getLevel(enchantment) + levels, EnchantmentRules.get().limit(player, stack, enchantment))));
    }

    /** The names of the items, one after the other. */
    private static Component names(Iterable<ItemStack> stacks) {
        MutableComponent names = Component.empty();
        for (ItemStack stack : stacks) {
            if (!names.getSiblings().isEmpty()) {
                names.append(", ");
            }
            names.append(stack.getHoverName());
        }
        return names;
    }

    /** In the chat, because it is worth reading twice, and seen and heard by everyone near. */
    private static void celebrate(ServerPlayer player, Iterable<ItemStack> raised, Component message) {
        player.sendSystemMessage(message);
        for (ItemStack stack : raised) {
            // The advancement for the first enchanted item.
            CriteriaTriggers.ENCHANTED_ITEM.trigger(player, stack, 0);
            if (Runes.uses(stack) == 1) {
                player.sendSystemMessage(Component.translatable("spellbeasts.reward.rune_gone", stack.getHoverName()));
            }
        }
        player.level().playSound(null, player.blockPosition(), ModSounds.BEAST_BIND, SoundSource.PLAYERS, 1, 1);
        player.level().sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY(1), player.getZ(), 80, 0.5, 0.8, 0.5, 1);
    }

    private Rewards() {
    }
}
