package dev.spellbeasts.client.beast.anvilback;

import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.anvilback.AnvilbackPower;
import dev.spellbeasts.client.Shown;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.network.chat.Component;

/** Shows the Anvilback, its boulder, and when an item with one is worn out. */
public final class AnvilbackClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("anvilback", AnvilbackShape::createLayer);

    public static void register() {
        Shown.entity(AnvilbackModule.TYPE.entity(), AnvilbackRenderer::new);
        Shown.entity(AnvilbackModule.BOULDER, BoulderRenderer::new);
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            if (AnvilbackPower.isWornOut(stack)) {
                // Right below the name.
                lines.add(Math.min(1, lines.size()), Component.translatable("spellbeasts.anvilback.worn_out.tooltip").withStyle(ChatFormatting.RED));
            }
        });
    }

    private AnvilbackClientModule() {
    }
}
