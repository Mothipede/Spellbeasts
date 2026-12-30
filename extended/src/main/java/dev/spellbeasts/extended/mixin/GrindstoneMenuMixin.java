package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.hammer.AnvilRules;
import dev.spellbeasts.hammer.GrindstoneMove;
import dev.spellbeasts.util.Later;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GrindstoneMenu.class)
abstract class GrindstoneMenuMixin extends AbstractContainerMenu implements GrindstoneMove.Menu {
    /** The sound of a grindstone at work. */
    @Unique
    private static final int SPELLBEASTS$GRIND_SOUND = 1042;

    @Shadow
    @Final
    private Container repairSlots;
    @Shadow
    @Final
    private ContainerLevelAccess access;
    /** How often the player asked for the next enchantment or beast. */
    @Unique
    private int spellbeasts$choice;
    /** Keeps the result slot empty while a finished move changes the inputs. */
    @Unique
    private boolean spellbeasts$finishing;

    private GrindstoneMenuMixin(MenuType<?> type, int id) {
        super(type, id);
    }

    @Override
    public @Nullable GrindstoneMove spellbeasts$move() {
        return GrindstoneMove.find(repairSlots.getItem(0), repairSlots.getItem(1), spellbeasts$choice);
    }

    /** Fills in only where vanilla makes nothing, and takes a result away only if it would destroy something. */
    @ModifyReturnValue(method = "computeResult", at = @At("RETURN"))
    private ItemStack spellbeasts$computeResult(ItemStack result, ItemStack input, ItemStack additional) {
        if (spellbeasts$finishing || AnvilRules.loss(input, additional) != null) {
            return ItemStack.EMPTY;
        }
        GrindstoneMove move = result.isEmpty() ? spellbeasts$move() : null;
        return move == null ? result : move.result();
    }

    @Override
    public boolean spellbeasts$finishMove(Player player) {
        GrindstoneMove move = spellbeasts$move();
        if (move == null) {
            return false;
        }
        int bookSlot = 1 - move.sourceSlot();
        ItemStack books = repairSlots.getItem(bookSlot);
        spellbeasts$finishing = true;
        repairSlots.setItem(bookSlot, books.copyWithCount(books.getCount() - 1));
        repairSlots.setItem(move.sourceSlot(), move.rest());
        spellbeasts$finishing = false;
        access.execute((level, pos) -> level.levelEvent(SPELLBEASTS$GRIND_SOUND, pos, 0));
        if (player instanceof ServerPlayer) {
            // The next result waits a tick. Otherwise one shift-click would go on until everything is off the item.
            Later.run(1, () -> slotsChanged(repairSlots));
        }
        return true;
    }

    /** The button beside the result: shows the next enchantment or beast that can move. */
    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button != 0 || spellbeasts$move() == null) {
            return super.clickMenuButton(player, button);
        }
        spellbeasts$choice++;
        slotsChanged(repairSlots);
        return true;
    }
}
