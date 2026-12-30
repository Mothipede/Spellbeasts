package dev.spellbeasts.extended.mixin.client;

import dev.spellbeasts.client.HotItems;
import dev.spellbeasts.item.BeastItems;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemModelResolver.class)
abstract class ItemModelResolverMixin {

    /** Notes whether the item is hot, wherever it is about to be drawn: hand, inventory, ground or frame. */
    @Inject(method = "appendItemLayers", at = @At("TAIL"))
    private void spellbeasts$noteHeat(ItemStackRenderState output, ItemStack stack, ItemDisplayContext context,
                                      @Nullable Level level, @Nullable ItemOwner owner, int seed, CallbackInfo info) {
        boolean hot = level != null && BeastItems.isHot(stack, level);
        output.setData(HotItems.HOT, hot);
        if (hot) {
            // The inventory keeps pictures of items. This gives hot ones a picture of their own.
            output.appendModelIdentityElement(HotItems.HOT);
        }
    }
}
