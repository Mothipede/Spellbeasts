package dev.spellbeasts.hammer;

import dev.spellbeasts.Spellbeasts;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.equipment.Equippable;

/** Gear made stronger on an improved smithing table: tier 1 tempers it, tier 2 gives all tempered gear room for more beasts. */
public final class Tempering {
    /** Marks tempered gear. The bonuses themselves are ordinary vanilla components. */
    static final DataComponentType<Unit> TEMPERED = DataComponentType.<Unit>builder()
            .persistent(Unit.CODEC).networkSynchronized(Unit.STREAM_CODEC).build();
    private static final float DURABILITY = 1.25F;
    private static final AttributeModifier BONUS = new AttributeModifier(Spellbeasts.id("tempered"), 1, AttributeModifier.Operation.ADD_VALUE);

    public static boolean isTempered(ItemStack stack) {
        return stack.has(TEMPERED);
    }

    /** How many beasts this item holds beyond the usual number. */
    public static int extraPlaces(DataComponentGetter item) {
        if (item.get(TEMPERED) == null || TieredBlock.SMITHING_TABLE.tier() < 2) {
            return 0;
        }
        return item.get(DataComponents.EQUIPPABLE) == null ? 2 : 1;
    }

    /** A tempered copy with everything else kept: enchantments, beasts, name, trim and wear. */
    static ItemStack temper(ItemStack gear) {
        ItemStack result = gear.copyWithCount(1);
        result.set(TEMPERED, Unit.INSTANCE);
        // From the item's own durability: repairing in the crafting grid keeps the bonus but not the mark, and must not add up.
        int durability = Math.round(gear.getPrototype().getOrDefault(DataComponents.MAX_DAMAGE, 0) * DURABILITY);
        result.set(DataComponents.MAX_DAMAGE, Math.max(gear.getMaxDamage(), durability));
        Equippable armour = gear.get(DataComponents.EQUIPPABLE);
        Holder<Attribute> attribute = armour == null ? Attributes.ATTACK_DAMAGE : Attributes.ARMOR_TOUGHNESS;
        EquipmentSlotGroup slot = armour == null ? EquipmentSlotGroup.MAINHAND : EquipmentSlotGroup.bySlot(armour.slot());
        result.set(DataComponents.ATTRIBUTE_MODIFIERS, gear.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                .withModifierAdded(attribute, BONUS, slot));
        return result;
    }

    /** The line under the item's name. The attribute bonus shows up by itself, with the other attributes. */
    static void describe(DataComponentGetter item, Consumer<Component> lines) {
        int places = extraPlaces(item);
        lines.accept((places == 0 ? Component.translatable("spellbeasts.tempered") : Component.translatable("spellbeasts.tempered.places", places))
                .withStyle(ChatFormatting.GOLD));
    }

    private Tempering() {
    }
}
