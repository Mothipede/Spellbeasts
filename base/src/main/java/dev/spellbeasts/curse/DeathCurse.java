package dev.spellbeasts.curse;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.binder.Binder;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.rune.Runes;
import dev.spellbeasts.util.ModSounds;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.entity.event.v1.effect.ServerMobEffectEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.jspecify.annotations.Nullable;

/**
 * What it costs to be killed by a beast or a Binder: a use of every rune and a curse. A beast leaves an {@link Affliction}.
 * The Binders and the Keymaster put a curse of the game on an item: Binding on what can be worn, Vanishing on anything else.
 * Neither milk nor another death ends it, only a win over the same kind. The curse beasts count as one kind, because nobody
 * can choose which of them comes, and so do all Binders. A blow can leave an affliction too, but only for a while, see {@link #prolong}.
 */
public final class DeathCurse {
    /**
     * Beasts that count as one kind: a win over any of them lifts the curse of any other. Empty here; a mod built on this one that
     * adds to it also has the text {@code spellbeasts.death_curse.by_kin}, which says who they are.
     */
    public static final Set<Identifier> KIN = new HashSet<>();

    /**
     * How many ticks {@link #KIN} curse somebody whom they kill. Such a curse runs out by itself like one from a blow, and then no
     * win lifts what any of them did. Below 0 it stays until the player beats one of them, and that win ends the curses of all.
     */
    public static IntSupplier kinCurseTicks = () -> Curse.UNTIL_BEATEN;

    private static final int CHECK_EVERY = 20;
    /** Friends this near share the win, as they share the fight. */
    private static final double SHARED_WITHIN = 32;
    /** A pack is beaten when none that carries its power is left this near. */
    private static final double PACK_WITHIN = 32;
    private static final Identifier BINDERS = Spellbeasts.id("binder");
    /** What a Binder may curse besides the hotbar. */
    private static final List<EquipmentSlot> WORN =
            List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND);

    private static final AttachmentType<List<Curse>> CURSES = AttachmentRegistry.create(Spellbeasts.id("death_curses"),
            builder -> builder.persistent(Curse.CODEC.listOf()).copyOnDeath());
    private static final Identifier AFTER_THE_COPY = Spellbeasts.id("after_the_copy");
    private static final SoundEvent LIFTED = ModSounds.register("death_curse.lifted");

    /**
     * @param beast      the kind that killed the player, or {@link #BINDERS}
     * @param affliction what it does to them; each only once at a time. The Binders leave none
     * @param id         tells the items that belong to this curse from those of earlier ones
     * @param ticksLeft  how long it still lasts by itself, or {@link #UNTIL_BEATEN}
     */
    record Curse(Identifier beast, Optional<Affliction> affliction, UUID id, int ticksLeft) {
        static final int UNTIL_BEATEN = -1;
        private static final Codec<Curse> CODEC = RecordCodecBuilder.create(fields -> fields.group(
                Identifier.CODEC.fieldOf("beast").forGetter(Curse::beast),
                Affliction.CODEC.optionalFieldOf("affliction").forGetter(Curse::affliction),
                UUIDUtil.CODEC.fieldOf("id").forGetter(Curse::id),
                Codec.INT.optionalFieldOf("ticks_left", UNTIL_BEATEN).forGetter(Curse::ticksLeft)).apply(fields, Curse::new));

        /** One that stays until the player wins. */
        Curse(Identifier beast, Optional<Affliction> affliction) {
            this(beast, affliction, UUID.randomUUID(), UNTIL_BEATEN);
        }

        boolean stays() {
            return ticksLeft == UNTIL_BEATEN;
        }

        Curse withTicksLeft(int ticks) {
            return new Curse(beast, affliction, id, ticks);
        }
    }

    public static void register() {
        CurseMark.register();
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if ((server.getTickCount() + player.getId()) % CHECK_EVERY == 0) {
                    check(player);
                }
            }
        });
        // At once, or a new player would start with the full number of hearts. Late, because the list of curses is itself copied
        // to the new player in this event.
        ServerPlayerEvents.AFTER_RESPAWN.addPhaseOrdering(Event.DEFAULT_PHASE, AFTER_THE_COPY);
        ServerPlayerEvents.AFTER_RESPAWN.register(AFTER_THE_COPY, (oldPlayer, newPlayer, alive) -> check(newPlayer));
        ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
            if (victim instanceof Binder) {
                onBeaten(victim, BINDERS, source);
            } else if (victim instanceof BeastEntity beast && !beast.isBorrowed() && !isPackLeft(beast)) {
                onBeaten(beast, beast.beastType().id(), source);
            }
        });
        // Milk, a totem and commands. A curse that is being lifted is no longer on the list by then.
        ServerMobEffectEvents.ALLOW_EARLY_REMOVE.register((effect, entity, context) -> !(entity instanceof ServerPlayer player)
                || of(player).stream().flatMap(curse -> curse.affliction().stream()).noneMatch(affliction -> effect.is(affliction.effect())));
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(
                // The whole word needs the rights: whoever registers it first decides that for all its parts.
                Commands.literal(Spellbeasts.MOD_ID).requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("uncurse")
                                .executes(command -> uncurse(command.getSource(), command.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(command -> uncurse(command.getSource(), EntityArgument.getPlayer(command, "player")))))));
    }

    static List<Curse> of(ServerPlayer player) {
        return player.getAttachedOrElse(CURSES, List.of());
    }

    /** Whether one of {@link #KIN} has cursed this player for as long as they don't win. */
    public static boolean isByKin(ServerPlayer player) {
        return of(player).stream().anyMatch(curse -> curse.stays() && KIN.contains(curse.beast()));
    }

    /** Whether the curse of this beast only ends when its time is up. */
    private static boolean runsOut(Identifier beast) {
        return KIN.contains(beast) && kinCurseTicks.getAsInt() >= 0;
    }

    private static boolean isSameKind(Identifier one, Identifier other) {
        return one.equals(other) || KIN.contains(one) && KIN.contains(other);
    }

    // Being killed

    /** Called while a dead player still has their things. */
    public static void onDeath(ServerPlayer player, DamageSource source) {
        // The fire or the fall after its blow is its kill too.
        LivingEntity killer = source.getEntity() instanceof LivingEntity direct && canCurse(direct) ? direct : player.getKillCredit();
        if (!SpellbeastsConfig.get().deathCurse || !canCurse(killer)) {
            return;
        }
        if (Runes.loseUse(player) > 0) {
            player.sendSystemMessage(Component.translatable("spellbeasts.death_curse.runes"));
        }
        if (killer instanceof BeastEntity beast) {
            curse(player, beast.beastType());
        } else {
            curseItem(player);
        }
    }

    private static boolean canCurse(@Nullable LivingEntity killer) {
        return killer instanceof Binder || killer instanceof BeastEntity beast && !beast.isBorrowed();
    }

    /**
     * Puts the curse of this beast on a player until they win, or for a while if it {@link #runsOut}. Nothing happens to someone who has the curse of this kind already,
     * or all the afflictions that it could leave. What its blows have left becomes this one.
     */
    static void curse(ServerPlayer player, BeastType<?> type) {
        if (runsOut(type.id())) {
            prolong(player, type, kinCurseTicks.getAsInt());
            return;
        }
        Affliction own = Affliction.of(type.id());
        // Two kinds can leave the same affliction.
        List<Curse> curses = of(player).stream().filter(curse -> curse.stays()
                || !curse.beast().equals(type.id()) && !curse.affliction().equals(Optional.ofNullable(own))).toList();
        if (!SpellbeastsConfig.get().deathCurse || curses.stream().anyMatch(curse -> curse.stays() && isSameKind(curse.beast(), type.id()))) {
            return;
        }
        Predicate<Affliction> isFree = affliction -> curses.stream().noneMatch(curse -> curse.affliction().equals(Optional.of(affliction)));
        List<Affliction> free = Affliction.LEFT_BY_ANY.stream().filter(isFree).toList();
        // One that has an affliction of its own leaves that, the others any.
        Affliction affliction = own != null && isFree.test(own) ? own : free.isEmpty() ? null : Util.getRandom(free, player.getRandom());
        if (affliction == null) {
            return;
        }
        player.setAttached(CURSES, curses);
        add(player, new Curse(type.id(), Optional.of(affliction)));
        player.sendSystemMessage(Component.translatable(KIN.contains(type.id()) ? "spellbeasts.death_curse.by_kin" : "spellbeasts.death_curse.by_beast",
                type.displayName(), Component.translatable("spellbeasts.death_curse." + affliction.name())));
    }

    /**
     * Gives a player the affliction that this beast leaves for a while, or adds that time to what is left of it. Nothing
     * happens to someone who suffers from it until they win. Milk and death don't end it. A win does, unless it {@link #runsOut}.
     */
    public static void prolong(ServerPlayer player, BeastType<?> type, int ticks) {
        Affliction own = Affliction.of(type.id());
        if (!SpellbeastsConfig.get().deathCurse || own == null || ticks <= 0) {
            return;
        }
        Curse before = of(player).stream().filter(curse -> curse.affliction().equals(Optional.of(own))).findFirst().orElse(null);
        if (before == null) {
            add(player, new Curse(type.id(), Optional.of(own)).withTicksLeft(ticks));
            player.sendSystemMessage(Component.translatable("spellbeasts.death_curse.by_blow", type.displayName(),
                    Component.translatable("spellbeasts.death_curse." + own.name())));
        } else if (!before.stays()) {
            player.setAttached(CURSES, of(player).stream()
                    .map(curse -> curse == before ? curse.withTicksLeft(curse.ticksLeft() + ticks) : curse).toList());
        }
        of(player).forEach(curse -> keepOn(player, curse));
    }

    private static void add(ServerPlayer player, Curse curse) {
        List<Curse> curses = new ArrayList<>(of(player));
        curses.add(curse);
        player.setAttached(CURSES, List.copyOf(curses));
    }

    /**
     * One more thing that was worn or in the hotbar with every death by a Binder. It is only marked here and gets its curse once
     * the player has it back: with Vanishing on it, it would be gone at once.
     */
    static void curseItem(ServerPlayer player) {
        List<ItemStack> free = Stream.concat(WORN.stream().map(player::getItemBySlot),
                        IntStream.range(0, Inventory.getSelectionSize()).mapToObj(player.getInventory()::getItem))
                .filter(stack -> !stack.isEmpty() && !stack.has(CurseMark.COMPONENT) && curseFor(player, stack).value().canEnchant(stack)
                        && EnchantmentHelper.getEnchantmentsForCrafting(stack).getLevel(curseFor(player, stack)) == 0).toList();
        if (free.isEmpty()) {
            return;
        }
        if (of(player).stream().noneMatch(DeathCurse::isByBinders)) {
            add(player, new Curse(BINDERS, Optional.empty()));
        }
        Curse curse = of(player).stream().filter(DeathCurse::isByBinders).findFirst().orElseThrow();
        ItemStack stack = Util.getRandom(free, player.getRandom());
        stack.set(CurseMark.COMPONENT, new CurseMark(player.getUUID(), curse.id()));
        player.sendSystemMessage(Component.translatable("spellbeasts.death_curse.by_binder", stack.getHoverName(),
                curseFor(player, stack).value().description()));
    }

    private static boolean isByBinders(Curse curse) {
        return curse.beast().equals(BINDERS);
    }

    /** Binding for what can be worn, or else Vanishing. */
    private static Holder<Enchantment> curseFor(ServerPlayer player, ItemStack stack) {
        var enchantments = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> binding = enchantments.getOrThrow(Enchantments.BINDING_CURSE);
        return binding.value().canEnchant(stack) ? binding : enchantments.getOrThrow(Enchantments.VANISHING_CURSE);
    }

    // While it lasts

    /** Keeps the effects going and the items as they should be. */
    private static void check(ServerPlayer player) {
        if (!SpellbeastsConfig.get().deathCurse && !of(player).isEmpty()) {
            lift(player, curse -> true);
        }
        letTimePass(player);
        of(player).forEach(curse -> keepOn(player, curse));
        checkItems(player);
    }

    private static void keepOn(ServerPlayer player, Curse curse) {
        curse.affliction().ifPresent(affliction ->
                affliction.keepOn(player, curse.stays() ? MobEffectInstance.INFINITE_DURATION : curse.ticksLeft()));
    }

    /** Counted here and not by the effect, because that is gone after a death. */
    private static void letTimePass(ServerPlayer player) {
        List<Curse> forGood = of(player).stream().filter(curse -> curse.stays() && runsOut(curse.beast())).toList();
        if (!forGood.isEmpty()) {
            // From a world where a win still lifted them: nothing could end these any more.
            remove(player, forGood::contains);
            forGood.forEach(curse -> add(player, curse.withTicksLeft(kinCurseTicks.getAsInt())));
        }
        if (of(player).stream().allMatch(Curse::stays)) {
            return;
        }
        List<Curse> over = of(player).stream().filter(curse -> !curse.stays() && curse.ticksLeft() <= CHECK_EVERY).toList();
        player.setAttached(CURSES, of(player).stream().filter(curse -> !over.contains(curse))
                .map(curse -> curse.stays() ? curse : curse.withTicksLeft(curse.ticksLeft() - CHECK_EVERY)).toList());
        over.forEach(curse -> curse.affliction().ifPresent(affliction -> player.removeEffect(affliction.effect())));
    }

    /** Curses what the Binders have marked, and frees it when that is over, also if it lay somewhere else when that happened. */
    private static void checkItems(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            CurseMark mark = stack.get(CurseMark.COMPONENT);
            // Somebody else's says nothing about whether that player is still cursed.
            if (mark == null || !mark.owner().equals(player.getUUID())) {
                continue;
            }
            Holder<Enchantment> enchantment = curseFor(player, stack);
            if (of(player).stream().anyMatch(curse -> isByBinders(curse) && curse.id().equals(mark.curse()))) {
                stack.enchant(enchantment, 1);
            } else {
                stack.remove(CurseMark.COMPONENT);
                EnchantmentHelper.updateEnchantments(stack, enchantments -> enchantments.removeIf(enchantment::equals));
            }
        }
    }

    /** How much hunger a player really gets from something tiring. */
    public static float exhaustion(ServerPlayer player, float amount) {
        return player.hasEffect(Affliction.GLUTTON_HOUND.effect()) ? amount * 2 : amount;
    }

    // Getting rid of it

    private static boolean isPackLeft(BeastEntity beast) {
        return !beast.level().getEntitiesOfClass(BeastEntity.class, beast.getBoundingBox().inflate(PACK_WITHIN),
                other -> other != beast && other.isAlive() && other.beastType() == beast.beastType() && other.holdsPower()).isEmpty();
    }

    private static void onBeaten(LivingEntity loser, Identifier kind, DamageSource source) {
        ServerPlayer winner = loser instanceof Fighter fighter ? fighter.winner() : source.getEntity() instanceof ServerPlayer player ? player
                : loser.getKillCredit() instanceof ServerPlayer player ? player : null;
        if (winner == null || !(loser.level() instanceof ServerLevel level)) {
            return;
        }
        for (ServerPlayer player : List.copyOf(level.players())) {
            if (player == winner || player.isAlive() && player.distanceTo(loser) < SHARED_WITHIN) {
                lift(player, curse -> isSameKind(curse.beast(), kind) && !runsOut(curse.beast()));
            }
        }
    }

    /** @return whether there was one */
    private static boolean lift(ServerPlayer player, Predicate<Curse> which) {
        List<Curse> lifted = of(player).stream().filter(which).toList();
        if (lifted.isEmpty()) {
            return false;
        }
        remove(player, which);
        checkItems(player);
        player.level().playSound(null, player.blockPosition(), LIFTED, SoundSource.PLAYERS, 1, 1);
        player.level().sendParticles(ParticleTypes.SOUL, player.getX(), player.getY(0.6), player.getZ(), 20, 0.4, 0.5, 0.4, 0.05);
        return true;
    }

    private static void remove(ServerPlayer player, Predicate<Curse> which) {
        List<Curse> removed = of(player).stream().filter(which).toList();
        // First, because as long as it is on the list its effect can't be removed.
        player.setAttached(CURSES, of(player).stream().filter(which.negate()).toList());
        removed.forEach(curse -> curse.affliction().ifPresent(affliction -> player.removeEffect(affliction.effect())));
    }

    private static int uncurse(CommandSourceStack source, ServerPlayer player) {
        if (!lift(player, curse -> true)) {
            source.sendFailure(Component.translatable("commands.spellbeasts.uncurse.none", player.getDisplayName()));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("commands.spellbeasts.uncurse.done", player.getDisplayName()), true);
        return 1;
    }

    private DeathCurse() {
    }
}
