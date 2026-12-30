package dev.spellbeasts.power;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.anvilback.AnvilbackPower;
import dev.spellbeasts.boss.nineswords.BloodUp;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.item.WeaponKind;
import dev.spellbeasts.journal.JournalKeeper;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** Calls the powers: listens to the game and asks each beast in the item that was used. Only {@link AirMoves} does so too. */
public final class PowerEvents {
    private static final int WORN_INTERVAL = 10;
    private static final int HOT_BURN_SECONDS = 4;
    /** The enchantments that change drops and that a power can stand in for. */
    private static final List<ResourceKey<Enchantment>> DROP_ENCHANTMENTS = List.of(Enchantments.FORTUNE, Enchantments.SILK_TOUCH);

    /** Whether a power is at work, so that nothing it causes sets off another one. Server thread only. */
    private static boolean running;
    /** The attack a player is making right now. The game forgets the charge before it deals the damage. */
    private static @Nullable Swing swing;

    /** One use of the attack button. */
    private static final class Swing {
        private final Object target;
        private final float charge;
        private boolean critical;

        private Swing(Object target, float charge) {
            this.target = target;
            this.charge = charge;
        }
    }

    public static void register() {
        PlayerPowers.register();
        AirMoves.register();
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                // Spread over the ticks, so that a full server doesn't do everyone at once.
                if ((server.getTickCount() + player.getId()) % WORN_INTERVAL == 0 && player.isAlive() && !player.isSpectator()) {
                    tickWorn(player);
                }
                if (player.isFallFlying()) {
                    runEach(player, player.getItemBySlot(EquipmentSlot.CHEST), Family.ARMOUR, BeastPower::glideTick);
                }
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register(PowerEvents::afterDeath);
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (player instanceof ServerPlayer serverPlayer) {
                runEach(serverPlayer, serverPlayer.getMainHandItem(), Family.TOOLS, (power, use) -> power.onBlockMined(use, pos, state));
            }
        });
        // Heating has registered for this event earlier, so it always comes first.
        UseBlockCallback.EVENT.register((player, level, hand, hit) ->
                player instanceof ServerPlayer user && hand == InteractionHand.MAIN_HAND && sneakUse(user, hit)
                        ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS);
        LootTableEvents.MODIFY_DROPS.register(PowerEvents::modifyDrops);
    }

    /** Asks the beasts in the main hand one after the other, until one does something. Returns whether one did. */
    private static boolean sneakUse(ServerPlayer player, BlockHitResult hit) {
        if (!player.isSecondaryUseActive() || player.isSpectator()) {
            return false;
        }
        boolean[] done = {false};
        runEach(player, player.getMainHandItem(), Family.TOOLS, (power, use) -> done[0] = done[0] || power.onSneakUse(use, hit));
        return done[0];
    }

    // Asking the beasts

    /** Calls this for each beast in the stack whose power works in this family. A worn out item has no powers. */
    private static void each(ServerPlayer player, ItemStack stack, Family family, BiConsumer<BeastPower, PowerUse> call) {
        if (!AnvilbackPower.isWornOut(stack)) {
            eachEvenWornOut(player, stack, family, call);
        }
    }

    /** The same for a worn out item too, because some powers repair it. */
    private static void eachEvenWornOut(ServerPlayer player, ItemStack stack, Family family, BiConsumer<BeastPower, PowerUse> call) {
        List<BoundBeast> beasts = BeastItems.beasts(stack);
        if (beasts.isEmpty() || !Family.of(stack).contains(family)) {
            return;
        }
        for (BoundBeast bound : beasts) {
            BeastType<?> type = bound.resolve();
            if (type != null) {
                call.accept(type.power(), new PowerUse(player, stack, family, type, bound.level()));
            }
        }
    }

    /** Runs hooks that may cause hits, kills or broken blocks, unless a power is the cause of this already. */
    static void guarded(Runnable hooks) {
        if (running) {
            return;
        }
        running = true;
        try {
            hooks.run();
        } finally {
            running = false;
        }
    }

    private static void runEach(ServerPlayer player, ItemStack stack, Family family, BiConsumer<BeastPower, PowerUse> call) {
        guarded(() -> each(player, stack, family, (power, use) -> {
            JournalKeeper.used(use);
            call.accept(power, use);
        }));
    }

    /** Calls this once for each beast in the player's armour, for the piece where its level is highest. */
    static void eachWorn(ServerPlayer player, BiConsumer<BeastPower, PowerUse> call) {
        Map<BeastType<?>, PowerUse> best = new HashMap<>();
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            if (slot.isArmor()) {
                each(player, player.getItemBySlot(slot), Family.ARMOUR, (power, use) -> keepHighest(best, use));
            }
        }
        best.values().forEach(use -> {
            JournalKeeper.used(use);
            call.accept(use.beast().power(), use);
        });
    }

    /** Calls this for each beast in each item that is worn or in a hand, whatever its family. Also for worn out items. */
    private static void eachItem(ServerPlayer player, BiConsumer<BeastPower, PowerUse> call) {
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            ItemStack stack = player.getItemBySlot(slot);
            if (BeastItems.hasBeasts(stack)) {
                // One call for each item: an axe is in two families, but must not repair itself twice.
                Family.of(stack).stream().findFirst().ifPresent(family -> eachEvenWornOut(player, stack, family, call));
            }
        }
    }

    /** Like {@link #eachItem}, but once for each beast, for the item where its level is highest, and not for worn out items. */
    private static void eachCarried(ServerPlayer player, BiConsumer<BeastPower, PowerUse> call) {
        Map<BeastType<?>, PowerUse> best = new HashMap<>();
        eachItem(player, (power, use) -> {
            if (!AnvilbackPower.isWornOut(use.stack())) {
                keepHighest(best, use);
            }
        });
        best.values().forEach(use -> call.accept(use.beast().power(), use));
    }

    private static void keepHighest(Map<BeastType<?>, PowerUse> best, PowerUse use) {
        best.merge(use.beast(), use, (a, b) -> a.level() >= b.level() ? a : b);
    }

    private static void tickWorn(ServerPlayer player) {
        guarded(() -> {
            eachItem(player, (power, use) -> {
                if (!AnvilbackPower.isWornOut(use.stack()) || power.repairs()) {
                    power.wornTick(use);
                }
            });
            eachWorn(player, BeastPower::armourTick);
        });
        PlayerPowers.of(player).applyAsked(player);
    }

    /** How much hunger the player really gets from something tiring. The curse that makes hungry counts from any item. */
    public static float exhaustion(ServerPlayer player, float amount) {
        float[] result = {amount};
        eachCarried(player, (power, use) -> result[0] *= power.exhaustionFactor(use));
        return result[0];
    }

    // Shots

    /** Whether a beast in the weapon saves the arrow that the player is about to use up. */
    public static boolean savesArrow(ServerPlayer player, ItemStack weapon) {
        boolean[] saved = {false};
        runEach(player, weapon, Family.RANGED, (power, use) -> saved[0] = saved[0] || power.savesArrow(use));
        return saved[0];
    }

    /** Called when an arrow or trident that somebody shot has been added to the world. */
    public static void onShot(AbstractArrow shot) {
        ItemStack weapon = shot.getWeaponItem();
        if (weapon != null && shot.getOwner() instanceof ServerPlayer player) {
            runEach(player, weapon, Family.RANGED, (power, use) -> power.onShot(use, shot));
        }
    }

    // Hits

    /** Called around {@code Player.attack}. */
    public static void aroundAttack(ServerPlayer player, Object target, Runnable attack) {
        Swing before = swing;
        // The dragon is hit at one of its parts, but hurt as a whole.
        swing = new Swing(target instanceof EnderDragonPart part ? part.parentMob : target, player.getAttackStrengthScale(0.5F));
        try {
            attack.run();
        } finally {
            swing = before;
        }
    }

    /** How far the attack that is landing right now was charged, 0 to 1. The game itself has forgotten it by then. */
    public static float swingCharge() {
        return swing == null ? 1 : swing.charge;
    }

    /** Called when the game has worked out whether the current attack is a critical hit. */
    public static void attackIsCritical(boolean critical) {
        if (swing != null) {
            swing.critical = critical;
        }
    }

    /**
     * Called around {@code LivingEntity.hurtServer}, so it can change the damage before shields and armour.
     *
     * @param counts   whether the game counts this hit even without powers; not so if a stronger one came just before
     * @param original the vanilla method
     */
    public static boolean aroundHurt(LivingEntity victim, ServerLevel level, DamageSource source, float amount,
                                     boolean counts, Operation<Boolean> original) {
        if (running || amount <= 0 || victim.isInvulnerableTo(level, source) || victim.isDeadOrDying()) {
            return original.call(level, source, amount);
        }
        Weapon weapon = source.is(PowerDamage.BEAST_POWER) ? null : Weapon.of(source);
        if (weapon != null && weapon.projectile() == null && AnvilbackPower.isWornOut(weapon.stack())) {
            return false;
        }
        // During an attack, everyone but the target is only hit by the sweep.
        boolean sweep = weapon != null && weapon.projectile() == null && swing != null && swing.target != victim;
        // Quick blows after a full one do nothing, so they don't set off powers either. The small hurt of a fire doesn't get in
        // the way of a full blow. Shots always count: each is aimed for itself, and one meant to heal a pet must not hurt it.
        boolean spammed = !counts && weapon != null && weapon.projectile() == null;
        Hit hit = weapon == null || sweep || spammed ? null : hitWith(weapon, victim, source, amount);
        if (hit != null) {
            if (hit.isCancelled()) {
                return false;
            }
            amount += Targets.takesHalf(victim) ? hit.extra() / 2 : hit.extra();
        }

        // Remembered first, because this very hit may kill it.
        if (weapon != null && victim instanceof Fighter fighter) {
            fighter.rememberHit(weapon);
        }
        boolean landed = original.call(level, source, amount);
        if (landed && weapon != null && BeastItems.isHot(weapon.stack(), level) && Targets.mayHarm(weapon.player(), victim)) {
            victim.igniteForSeconds(HOT_BURN_SECONDS);
        }
        if (landed && hit != null) {
            guarded(() -> hit.afterwards().forEach(Runnable::run));
        }
        return landed;
    }

    /** Called when a player's attack is over, for every weapon, right after the game has let Lunge do its work. */
    public static void afterAttack(ServerPlayer player) {
        ItemStack weapon = player.getMainHandItem();
        if (WeaponKind.of(weapon) == WeaponKind.SPEAR) {
            runEach(player, weapon, Family.MELEE, BeastPower::onStab);
        }
    }

    /** Asks the weapon's beasts about a hit. Null if they have no say in it. */
    private static @Nullable Hit hitWith(Weapon weapon, LivingEntity victim, DamageSource source, float amount) {
        boolean ranged = weapon.projectile() != null;
        boolean friend = !Targets.mayHarm(weapon.player(), victim);
        if (victim == weapon.player() || friend && !ranged) {
            return null;
        }
        boolean critical = ranged ? weapon.projectile() instanceof AbstractArrow arrow && arrow.isCritArrow()
                : swing != null && swing.critical;
        Hit hit = new Hit(victim, source, amount, ranged || swing == null ? 1 : swing.charge, critical);
        if (ranged) {
            runEach(weapon.player(), weapon.stack(), Family.RANGED, (power, use) -> {
                if (friend) {
                    power.onFriendHit(use, hit);
                } else {
                    power.onProjectileHit(use, hit);
                }
            });
        } else {
            runEach(weapon.player(), weapon.stack(), Family.MELEE, (power, use) -> power.onHit(use, hit));
        }
        if (!friend) {
            BloodUp.onHit(weapon.player(), hit);
        }
        return hit;
    }

    /** Asks the player's armour, and the curses they carry, about damage that a shield didn't stop. Returns what is left of it. */
    public static float onHurt(ServerPlayer player, DamageSource source, float amount) {
        Hurt hurt = new Hurt(source, amount);
        guarded(() -> {
            eachWorn(player, (power, use) -> power.onHurt(use, hurt));
            eachCarried(player, (power, use) -> power.carriedHurt(use, hurt));
        });
        return hurt.amount();
    }

    private static void afterDeath(LivingEntity victim, DamageSource source) {
        Weapon weapon = Weapon.of(source);
        if (weapon != null && !source.is(PowerDamage.BEAST_POWER)) {
            runEach(weapon.player(), weapon.stack(), familyOf(weapon), (power, use) -> power.onKill(use, victim));
        }
    }

    private static Family familyOf(Weapon weapon) {
        return weapon.projectile() == null ? Family.MELEE : Family.RANGED;
    }

    // Shield and rod

    /** Called when a player's shield has stopped a creature's blow, or the rod has pulled in a hostile one. */
    public static void onGuard(ServerPlayer player, ItemStack stack, LivingEntity creature) {
        runEach(player, stack, Family.GUARD, (power, use) -> power.onGuard(use, creature));
    }

    // Durability

    /** Called when an item is about to lose durability. The game also does this for items without a player. */
    public static int onDurabilityLoss(ItemStack stack, int amount) {
        for (BoundBeast bound : BeastItems.beasts(stack)) {
            BeastType<?> type = bound.resolve();
            if (type != null && amount > 0) {
                amount = type.power().onDurabilityLoss(stack, bound.level(), amount);
            }
        }
        return amount;
    }

    // Drops

    /** The tool a block's drops are worked out with: a copy with the enchantments that its beasts stand in for. */
    public static ItemStack toolForDrops(ServerPlayer player, ItemStack tool, BlockState state) {
        if (!BeastItems.hasBeasts(tool)) {
            return tool;
        }
        if (AnvilbackPower.isWornOut(tool)) {
            // A bare hand: no Silk Touch and no Fortune.
            return ItemStack.EMPTY;
        }
        ItemStack copy = tool.copy();
        for (ResourceKey<Enchantment> key : DROP_ENCHANTMENTS) {
            Holder<Enchantment> enchantment = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
            each(player, tool, Family.TOOLS, (power, use) -> {
                int level = power.dropEnchantment(use, key, state);
                if (level > 0) {
                    // Keeps the higher level if the tool has the real enchantment.
                    EnchantmentHelper.updateEnchantments(copy, enchantments -> enchantments.upgrade(enchantment, level));
                }
            });
        }
        return copy;
    }

    /** The Looting level for a killed creature's drops: the higher of the vanilla one and that of the weapon's beasts. */
    public static int lootingFor(int vanilla, @Nullable DamageSource source) {
        Weapon weapon = source == null ? null : Weapon.of(source);
        if (weapon == null) {
            return vanilla;
        }
        int[] best = {vanilla};
        each(weapon.player(), weapon.stack(), familyOf(weapon), (power, use) ->
                best[0] = Math.max(best[0], power.dropEnchantment(use, Enchantments.LOOTING, null)));
        return best[0];
    }

    /** Called for every loot table, also for one inside another, like the wool of a sheep. Only the outer one counts. */
    private static void modifyDrops(Holder<LootTable> table, LootContext context, List<ItemStack> drops) {
        BlockState block = context.getOptional(LootContextParams.BLOCK_STATE);
        Entity creature = context.getOptional(LootContextParams.THIS_ENTITY);
        Optional<ResourceKey<LootTable>> own = block != null ? block.getBlock().getLootTable()
                : creature != null ? creature.getLootTable() : Optional.empty();
        if (own.isEmpty() || !table.is(own.get())) {
            return;
        }
        if (block != null) {
            if (creature instanceof ServerPlayer player
                    && context.getOptional(LootContextParams.TOOL) instanceof ItemStack tool) {
                each(player, tool, Family.TOOLS, (power, use) -> power.modifyDrops(use, context, drops));
                each(player, tool, Family.TOOLS, (power, use) -> power.collectDrops(use, drops));
            }
            return;
        }
        DamageSource source = context.getOptional(LootContextParams.DAMAGE_SOURCE);
        Weapon weapon = source == null ? null : Weapon.of(source);
        if (weapon != null) {
            each(weapon.player(), weapon.stack(), familyOf(weapon), (power, use) -> power.modifyDrops(use, context, drops));
        }
    }

    private PowerEvents() {
    }
}
