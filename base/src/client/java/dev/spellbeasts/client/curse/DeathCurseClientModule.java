package dev.spellbeasts.client.curse;

import dev.spellbeasts.curse.CurseMark;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Says on an item that the Binders cursed how to get rid of it. */
public final class DeathCurseClientModule {
    public static void register() {
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            if (stack.has(CurseMark.COMPONENT)) {
                lines.add(Component.translatable("spellbeasts.tooltip.death_curse").withStyle(ChatFormatting.DARK_RED));
            }
        });
    }

    private DeathCurseClientModule() {
    }
}
