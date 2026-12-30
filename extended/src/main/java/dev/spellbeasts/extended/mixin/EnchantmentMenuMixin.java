package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.hammer.EnchantingOffers;
import dev.spellbeasts.hammer.TieredBlock;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.HolderGetter;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnchantmentMenu.class)
abstract class EnchantmentMenuMixin {
    @Shadow
    @Final
    private Container enchantSlots;
    @Shadow
    @Final
    public int[] costs;
    /** Whose table this is. Vanilla doesn't remember, but the offers have to be sent to someone. */
    @Unique
    private Player spellbeasts$player;

    @Shadow
    private List<EnchantmentInstance> getEnchantmentList(HolderGetter.Provider access, ItemStack item, int slot, int cost) {
        throw new AssertionError();
    }

    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V", at = @At("RETURN"))
    private void spellbeasts$rememberPlayer(int id, Inventory inventory, ContainerLevelAccess access, CallbackInfo info) {
        spellbeasts$player = inventory.player;
    }

    /** Both the hint and the enchanting itself come from here, so a weak table never promises more than it gives. */
    @ModifyReturnValue(method = "getEnchantmentList", at = @At("RETURN"))
    private List<EnchantmentInstance> spellbeasts$limit(List<EnchantmentInstance> offer) {
        return EnchantingOffers.limit(offer);
    }

    /** Tier 2. The lists come out the same as when the player pays: vanilla makes them from a fixed seed. */
    @Inject(method = "slotsChanged", at = @At("TAIL"))
    private void spellbeasts$sendOffers(Container container, CallbackInfo info) {
        if (container != enchantSlots || TieredBlock.ENCHANTING_TABLE.tier() < 2 || !(spellbeasts$player instanceof ServerPlayer player)) {
            return;
        }
        List<List<EnchantmentInstance>> offers = new ArrayList<>();
        for (int i = 0; i < costs.length; i++) {
            offers.add(costs[i] > 0 ? getEnchantmentList(player.registryAccess(), enchantSlots.getItem(0), i, costs[i]) : List.of());
        }
        ServerPlayNetworking.send(player, new EnchantingOffers(((EnchantmentMenu) (Object) this).containerId, offers));
    }
}
