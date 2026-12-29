package dev.spellbeasts.client.curse;

import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.curse.CurseMark;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Says on cursed armour how to get rid of its Curse of Binding. */
public final class DeathCurseClientModule {
    public static void register() {
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            CurseMark mark = stack.get(CurseMark.COMPONENT);
            BeastType<?> type = mark == null ? null : BeastTypes.get(mark.beast());
            if (type != null) {
                lines.add(Component.translatable(type.curse() ? "spellbeasts.tooltip.death_curse.by_hunter"
                        : "spellbeasts.tooltip.death_curse.by_beast", type.entity().getDescription()).withStyle(ChatFormatting.DARK_RED));
            }
        });
    }

    private DeathCurseClientModule() {
    }
}
