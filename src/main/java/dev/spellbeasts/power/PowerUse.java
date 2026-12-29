package dev.spellbeasts.power;

import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.anvilback.AnvilbackPower;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.util.ByLevel;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;

/**
 * One beast in one item, at the moment its power is asked to do something.
 *
 * @param stack  the item it lives in; a copy if the item fired a projectile
 * @param level  1 to 7
 * @param family how the item is being used right now
 */
public record PowerUse(ServerPlayer player, ItemStack stack, Family family, BeastType<?> beast, int level) {

    public ServerLevel world() {
        return player.level();
    }

    /** The number for this level. */
    public float at(ByLevel table) {
        return table.at(level);
    }

    /**
     * This beast's level in one piece of the player's armour, or 0 if it isn't in there. For what it does only in that piece:
     * {@link #level} is that of the best piece, which may be another.
     */
    public int levelIn(EquipmentSlot slot) {
        ItemStack piece = player.getItemBySlot(slot);
        return AnvilbackPower.isWornOut(piece) ? 0 : BeastItems.level(piece, beast.id());
    }

    /** For pairs: the lower of the two levels if the other beast is in the same item, otherwise 0. */
    public int pairLevel(Identifier other) {
        return Math.min(level, BeastItems.level(stack, other));
    }

    /**
     * Starts a pause for this beast and family. Returns false if the last one isn't over yet, and then the power should
     * do nothing.
     */
    public boolean tryUse(int pauseTicks) {
        return PlayerPowers.of(player).tryUse(key(), player.level().getGameTime(), pauseTicks);
    }

    /** Starts the pause of {@link #tryUse} over again, whatever is left of it. For "after 8 s without being hurt". */
    public void pause(int ticks) {
        PlayerPowers.of(player).pause(key(), player.level().getGameTime(), ticks);
    }

    /** Counts the uses of this beast and family: 1 to {@code n}, then 1 again. For "every 4th hit". */
    public int count(int n) {
        return PlayerPowers.of(player).count(key(), n);
    }

    private String key() {
        return beast.id() + "/" + family;
    }

    /**
     * Changes an attribute of the player for as long as the power keeps asking for it. Only in {@code wornTick} and
     * {@code armourTick}. If two items ask for the same, the higher amount counts.
     */
    public void modify(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
        PlayerPowers.of(player).ask(attribute, new AttributeModifier(modifierId(), amount, operation));
    }

    /** Whether this beast has been changing the attribute since the last time it was asked. */
    public boolean isModifying(Holder<Attribute> attribute) {
        return player.getAttribute(attribute).hasModifier(modifierId());
    }

    private Identifier modifierId() {
        return beast.id().withPrefix("power/");
    }
}
