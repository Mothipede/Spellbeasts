package dev.spellbeasts.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.map.MapLevels;
import dev.spellbeasts.map.MapTableMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.Nameable;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnchantingTableBlock.class)
abstract class EnchantingTableBlockMixin {
    /** Enchanting tables make maps to lairs instead. A menu of its own, so that vanilla's stays whole for packs that turn this off. */
    @ModifyReturnValue(method = "getMenuProvider", at = @At("RETURN"))
    private @Nullable MenuProvider spellbeasts$makeMaps(@Nullable MenuProvider vanilla, BlockState state, Level level, BlockPos pos) {
        if (vanilla == null || !SpellbeastsConfig.get().beastMaps) {
            return vanilla;
        }
        // A table with a name of its own keeps it.
        Component title = level.getBlockEntity(pos) instanceof Nameable table && table.hasCustomName()
                ? table.getCustomName() : Component.translatable("container.spellbeasts.map_table");
        int shelves = MapLevels.shelvesAround(level, pos);
        return new SimpleMenuProvider((id, inventory, player) -> new MapTableMenu(id, inventory, ContainerLevelAccess.create(level, pos), shelves),
                Component.translatable("container.spellbeasts.map_table.level", title, MapLevels.name(MapLevels.ofTable(shelves))));
    }
}
