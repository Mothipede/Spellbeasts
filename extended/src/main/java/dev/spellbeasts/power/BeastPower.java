package dev.spellbeasts.power;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.item.WeaponKind;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * What a beast does in an item. Override the hooks you need; the others do nothing.
 *
 * <p>All hooks run on the server, and only {@link PowerEvents} and {@link AirMoves} call them, and {@link dev.spellbeasts.beast.ExtendedBeast}
 * calls {@link #tickHelping}. While one runs, nothing it causes calls another: a power never sets off a power. There is one object for each beast, so it can't remember anything
 * about a player.
 */
public class BeastPower {
    /** Every tick while this beast helps its owner from a book. What it does besides following and fighting. */
    public void tickHelping(BeastEntity helper, ServerLevel level, ServerPlayer owner) {
    }

    /**
     * Melee: a blow is about to land. Sweeping hits on bystanders don't count, and neither do blows against anyone that
     * {@link PowerTargets#mayHarm} protects: those stay as they are in vanilla.
     */
    public void onHit(PowerUse use, Hit hit) {
    }

    /** Melee: the player has stabbed with a spear, whether or not anyone was in the way. The hits come before this. */
    public void onStab(PowerUse use) {
    }

    /**
     * Ranged: the player is about to use up an arrow. Return true to let them keep it; the one that flies then can't be picked
     * up, as with Infinity. Not asked when Infinity or Creative saves it anyway.
     */
    public boolean savesArrow(PowerUse use) {
        return false;
    }

    /**
     * Ranged: the player has shot an arrow or thrown a trident, and it is on its way. Called for each arrow of a Multishot,
     * all in the same tick.
     */
    public void onShot(PowerUse use, AbstractArrow shot) {
    }

    /** Ranged: an arrow or trident is about to hurt someone. Not called for the friends below. */
    public void onProjectileHit(PowerUse use, Hit hit) {
    }

    /** Ranged: a shot is about to hurt someone else that {@link PowerTargets#mayHarm} protects. Only for doing them good. */
    public void onFriendHit(PowerUse use, Hit hit) {
    }

    /** Melee and ranged: the weapon has killed someone. */
    public void onKill(PowerUse use, LivingEntity victim) {
    }

    /** Tools: the player has broken a block. Not called for blocks that a power breaks. */
    public void onBlockMined(PowerUse use, BlockPos pos, BlockState state) {
    }

    /**
     * Tools: the player sneaks and uses the item on a block. If the block is hot, that heats the item instead.
     *
     * @return whether this did something. Then neither the game nor another beast does anything more
     */
    public boolean onSneakUse(PowerUse use, BlockHitResult hit) {
        return false;
    }

    /**
     * Guard: a shield has stopped this creature's blow, or a rod has reeled in something hostile. {@code use.stack()} tells
     * which. Everyone else on a hook is only pulled, as in vanilla, and a shield does nothing to those that
     * {@link PowerTargets#mayHarm} protects. Ask {@link Targets#canControl} before taking away its control.
     */
    public void onGuard(PowerUse use, LivingEntity creature) {
    }

    /** Armour: the player is about to be hurt. Called once, for the best piece with this beast. */
    public void onHurt(PowerUse use, Hurt hurt) {
    }

    /** The player is about to be hurt. Called once for each beast in anything worn or held. For the curses' catches. */
    public void carriedHurt(PowerUse use, Hurt hurt) {
    }

    /** What everything tiring is multiplied with, once for each beast in anything worn or held. For the curses' catches. */
    public float exhaustionFactor(PowerUse use) {
        return 1;
    }

    /** Every 10 ticks for each item in a hand or worn, whatever its family. */
    public void wornTick(PowerUse use) {
    }

    /**
     * Whether {@link #wornTick} also runs for an item that an Anvilback keeps at its last durability. Nothing else about such
     * an item works, so only a power that repairs it should say yes.
     */
    public boolean repairs() {
        return false;
    }

    /** Armour: every 10 ticks, once for the best piece with this beast. */
    public void armourTick(PowerUse use) {
    }

    /** Armour: the player has just pressed this key in mid-air. {@link AirMoves#start} keeps a move to one until they land. */
    public void onAirKey(PowerUse use, AirMoves.Key key) {
    }

    /** Armour: the player has landed on the ground after a move that this beast had started with {@link AirMoves#start}. */
    public void onLanding(PowerUse use) {
    }

    /** Every tick while the player glides on wings that hold this beast. */
    public void glideTick(PowerUse use) {
    }

    /**
     * Tools, melee and ranged: change what a block or creature drops. {@code loot} tells what it was. Also called for
     * blocks that a power breaks.
     */
    public void modifyDrops(PowerUse use, LootContext loot, List<ItemStack> drops) {
    }

    /** Tools: take away what a block drops. Runs when every beast in the tool has changed the drops. */
    public void collectDrops(PowerUse use, List<ItemStack> drops) {
    }

    /**
     * Makes the item act as if it had a vanilla enchantment, for drops only: Fortune, Silk Touch or Looting. The higher
     * of this and the real enchantment counts.
     *
     * @param block the block being broken, or null for the drops of a creature
     */
    public int dropEnchantment(PowerUse use, ResourceKey<Enchantment> enchantment, @Nullable BlockState block) {
        return 0;
    }

    /**
     * The item is about to lose durability, after Unbreaking.
     *
     * @return how much it loses instead
     */
    public int onDurabilityLoss(ItemStack stack, int level, int amount) {
        return amount;
    }

    /**
     * The tooltip line for one family: text {@code power.spellbeasts.<id>.<family>}, with {@link #numbers} filled in.
     * A beast that none has been made for says so. Runs on the client.
     */
    public final Component describe(BeastType<?> beast, Family family, int level) {
        return getClass() == BeastPower.class ? Component.translatable("spellbeasts.tooltip.no_power") : Component.translatable("power." + beast.id().toLanguageKey() + "." + family.key(), numbers(family, level));
    }

    /**
     * The tooltip line for what this beast does only in one piece of armour, on top of what it does in all of them: text
     * {@code power.spellbeasts.<id>.<slot>}, with {@link #pieceNumbers} filled in. Null if that piece has nothing of its own.
     * Runs on the client.
     */
    public final @Nullable Component describePiece(BeastType<?> beast, EquipmentSlot slot, int level) {
        Object[] numbers = pieceNumbers(slot, level);
        return numbers == null ? null : Component.translatable("power." + beast.id().toLanguageKey() + "." + slot.getName(), numbers);
    }

    /**
     * The numbers in the text of {@link #describePiece}, or null if this piece has nothing of its own. What it does there goes
     * by {@link PowerUse#levelIn}, because the hooks for armour only name the best piece.
     */
    protected Object @Nullable [] pieceNumbers(EquipmentSlot slot, int level) {
        return null;
    }

    /**
     * The tooltip line for what this beast does only in one kind of weapon, on top of what it does in the whole family: text
     * {@code power.spellbeasts.<id>.<kind>}, with {@link #weaponNumbers} filled in. Null if it does nothing of its own there.
     * Runs on the client.
     */
    public final @Nullable Component describeWeapon(BeastType<?> beast, WeaponKind kind, int level) {
        Object[] numbers = weaponNumbers(kind, level);
        return numbers == null ? null : Component.translatable("power." + beast.id().toLanguageKey() + "." + kind.key(), numbers);
    }

    /** The numbers in the text of {@link #describeWeapon}, or null if this beast does nothing of its own in this kind. */
    protected Object @Nullable [] weaponNumbers(WeaponKind kind, int level) {
        return null;
    }

    /** Curses: the tooltip line for what it gives in any item, text {@code power.spellbeasts.<id>.gift}. Client only. */
    public final Component describeGift(BeastType<?> beast, int level) {
        return Component.translatable("power." + beast.id().toLanguageKey() + ".gift", giftNumbers(level));
    }

    /** Curses: the tooltip line for the price, text {@code power.spellbeasts.<id>.catch}. The same at every level. */
    public final Component describeCatch(BeastType<?> beast) {
        return Component.translatable("power." + beast.id().toLanguageKey() + ".catch");
    }

    /** The numbers in the text of {@link #describeGift}. */
    protected Object[] giftNumbers(int level) {
        return new Object[0];
    }

    /**
     * A second tooltip line if a partner in the same item makes a pair with this beast, otherwise null. A translatable text of
     * its own, because the journal knows a pair by its key. Runs on both sides.
     */
    public @Nullable Component describePair(ItemStack stack, Family family, int level) {
        return null;
    }

    /** The numbers in the tooltip text at this level, in the order of its {@code %s}. */
    protected Object[] numbers(Family family, int level) {
        return new Object[0];
    }
}
