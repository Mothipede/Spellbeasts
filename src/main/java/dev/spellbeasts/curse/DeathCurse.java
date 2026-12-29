package dev.spellbeasts.curse;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.rune.Runes;
import dev.spellbeasts.util.ModSounds;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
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

/**
 * What it costs to be killed by a beast: a use of every rune, an {@link Affliction}, and Curse of Binding on a piece of the
 * armour that was worn.
 * Neither milk nor another death ends it. A win over the same kind of beast lifts both. The night hunters count as one kind,
 * because nobody can choose which of them comes.
 */
public final class DeathCurse {
    private static final int CHECK_EVERY = 20;
    /** Friends this near share the win, as they share the fight. */
    private static final double SHARED_WITHIN = 32;
    /** A pack is beaten when none that carries its power is left this near. */
    private static final double PACK_WITHIN = 32;
    private static final List<EquipmentSlot> ARMOUR =
            List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    private static final AttachmentType<List<Curse>> CURSES = AttachmentRegistry.create(Spellbeasts.id("death_curses"),
            builder -> builder.persistent(Curse.CODEC.listOf()).copyOnDeath());
    private static final Identifier AFTER_THE_COPY = Spellbeasts.id("after_the_copy");
    private static final SoundEvent LIFTED = ModSounds.register("death_curse.lifted");

    /**
     * @param beast      the kind that killed the player
     * @param affliction what it does to them; each only once at a time
     * @param id         tells the armour that belongs to this curse from that of earlier ones
     */
    record Curse(Identifier beast, Affliction affliction, UUID id) {
        private static final Codec<Curse> CODEC = RecordCodecBuilder.create(fields -> fields.group(
                Identifier.CODEC.fieldOf("beast").forGetter(Curse::beast),
                Affliction.CODEC.fieldOf("affliction").forGetter(Curse::affliction),
                UUIDUtil.CODEC.fieldOf("id").forGetter(Curse::id)).apply(fields, Curse::new));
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
            if (victim instanceof BeastEntity beast) {
                onBeaten(beast, source);
            }
        });
        // Milk, a totem and commands. A curse that is being lifted is no longer on the list by then.
        ServerMobEffectEvents.ALLOW_EARLY_REMOVE.register((effect, entity, context) -> !(entity instanceof ServerPlayer player)
                || of(player).stream().noneMatch(curse -> effect.is(curse.affliction().effect())));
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

    /** Whether a night hunter has cursed this player. They have to meet another to get rid of it. */
    public static boolean isHaunted(ServerPlayer player) {
        return of(player).stream().anyMatch(curse -> isHunter(curse.beast()));
    }

    private static boolean isHunter(Identifier beast) {
        return BeastTypes.get(beast) instanceof BeastType<?> type && type.curse();
    }

    private static boolean isSameKind(Identifier one, Identifier other) {
        return one.equals(other) || isHunter(one) && isHunter(other);
    }

    // Being killed

    /** Called while a dead player still has their things. */
    public static void onDeath(ServerPlayer player, DamageSource source) {
        // The fire or the fall after its blow is its kill too.
        LivingEntity killer = source.getEntity() instanceof BeastEntity beast ? beast : player.getKillCredit();
        if (SpellbeastsConfig.get().deathCurse && killer instanceof BeastEntity beast && !beast.isBorrowed()) {
            if (Runes.loseUse(player) > 0) {
                player.sendSystemMessage(Component.translatable("spellbeasts.death_curse.runes"));
            }
            curse(player, beast.beastType());
        }
    }

    /** Nothing happens to someone who has the curse of this kind already, or all three afflictions. */
    static void curse(ServerPlayer player, BeastType<?> type) {
        List<Curse> curses = new ArrayList<>(of(player));
        List<Affliction> free = Arrays.stream(Affliction.values())
                .filter(affliction -> curses.stream().noneMatch(curse -> curse.affliction() == affliction)).toList();
        if (free.isEmpty() || curses.stream().anyMatch(curse -> isSameKind(curse.beast(), type.id()))) {
            return;
        }
        // A night hunter leaves its own, the others any.
        Affliction affliction = free.stream().filter(one -> one.getSerializedName().equals(type.id().getPath()))
                .findFirst().orElseGet(() -> Util.getRandom(free, player.getRandom()));
        Curse curse = new Curse(type.id(), affliction, UUID.randomUUID());
        curses.add(curse);
        player.setAttached(CURSES, List.copyOf(curses));
        bindArmour(player, curse);
        player.sendSystemMessage(Component.translatable(type.curse() ? "spellbeasts.death_curse.by_hunter" : "spellbeasts.death_curse.by_beast",
                type.displayName(), Component.translatable("spellbeasts.death_curse." + affliction.getSerializedName())));
    }

    /** One worn piece, if there is one that isn't bound yet. */
    private static void bindArmour(ServerPlayer player, Curse curse) {
        Holder<Enchantment> binding = binding(player);
        List<ItemStack> worn = ARMOUR.stream().map(player::getItemBySlot)
                .filter(stack -> !stack.isEmpty() && binding.value().canEnchant(stack)
                        && EnchantmentHelper.getEnchantmentsForCrafting(stack).getLevel(binding) == 0).toList();
        if (!worn.isEmpty()) {
            ItemStack stack = Util.getRandom(worn, player.getRandom());
            stack.enchant(binding, 1);
            stack.set(CurseMark.COMPONENT, new CurseMark(player.getUUID(), curse.id(), curse.beast()));
        }
    }

    private static Holder<Enchantment> binding(ServerPlayer player) {
        return player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.BINDING_CURSE);
    }

    // While it lasts

    /** Keeps the effects going, and frees armour whose curse is over, also if it lay somewhere else when that happened. */
    private static void check(ServerPlayer player) {
        if (!SpellbeastsConfig.get().deathCurse && !of(player).isEmpty()) {
            lift(player, curse -> true);
        }
        for (Curse curse : of(player)) {
            if (!player.hasEffect(curse.affliction().effect())) {
                player.addEffect(new MobEffectInstance(curse.affliction().effect(), MobEffectInstance.INFINITE_DURATION, 0, false, false, true));
            }
        }
        freeArmour(player);
    }

    private static void freeArmour(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            CurseMark mark = stack.get(CurseMark.COMPONENT);
            // Somebody else's says nothing about whether that player is still cursed.
            if (mark != null && mark.owner().equals(player.getUUID())
                    && of(player).stream().noneMatch(curse -> curse.id().equals(mark.curse()))) {
                stack.remove(CurseMark.COMPONENT);
                Holder<Enchantment> binding = binding(player);
                EnchantmentHelper.updateEnchantments(stack, enchantments -> enchantments.removeIf(binding::equals));
            }
        }
    }

    /** How much hunger a player really gets from something tiring. */
    public static float exhaustion(ServerPlayer player, float amount) {
        return player.hasEffect(Affliction.GLUTTON_HOUND.effect()) ? amount * 2 : amount;
    }

    // Getting rid of it

    private static void onBeaten(BeastEntity beast, DamageSource source) {
        ServerPlayer winner = source.getEntity() instanceof ServerPlayer player ? player
                : beast.getKillCredit() instanceof ServerPlayer player ? player : null;
        if (winner == null || !(beast.level() instanceof ServerLevel level) || beast.isBorrowed()) {
            return;
        }
        boolean isPackLeft = !level.getEntitiesOfClass(BeastEntity.class, beast.getBoundingBox().inflate(PACK_WITHIN),
                other -> other != beast && other.isAlive() && other.beastType() == beast.beastType() && other.holdsPower()).isEmpty();
        if (isPackLeft) {
            return;
        }
        for (ServerPlayer player : List.copyOf(level.players())) {
            if (player == winner || player.isAlive() && player.distanceTo(beast) < SHARED_WITHIN) {
                lift(player, curse -> isSameKind(curse.beast(), beast.beastType().id()));
            }
        }
    }

    /** @return whether there was one */
    private static boolean lift(ServerPlayer player, Predicate<Curse> which) {
        List<Curse> lifted = of(player).stream().filter(which).toList();
        if (lifted.isEmpty()) {
            return false;
        }
        // First, because as long as it is on the list its effect can't be removed.
        player.setAttached(CURSES, of(player).stream().filter(which.negate()).toList());
        lifted.forEach(curse -> player.removeEffect(curse.affliction().effect()));
        freeArmour(player);
        player.sendOverlayMessage(Component.translatable("spellbeasts.death_curse.lifted"));
        player.level().playSound(null, player.blockPosition(), LIFTED, SoundSource.PLAYERS, 1, 1);
        player.level().sendParticles(ParticleTypes.SOUL, player.getX(), player.getY(0.6), player.getZ(), 20, 0.4, 0.5, 0.4, 0.05);
        return true;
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
