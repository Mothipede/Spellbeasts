package dev.spellbeasts.client.beast.anvilback;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.anvilback.AnvilbackPower;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.network.chat.Component;

/** Shows the Anvilback, its boulder, and when an item with one is worn out. */
public final class AnvilbackClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("anvilback"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, AnvilbackShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, AnvilbackModule.TYPE.entity(), AnvilbackRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, AnvilbackModule.BOULDER, BoulderRenderer::new);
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
