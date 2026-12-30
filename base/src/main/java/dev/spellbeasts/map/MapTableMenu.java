package dev.spellbeasts.map;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

/** What an enchanting table does instead of enchanting: a blank map, lapis and something from the place you want make a map to a lair. */
public final class MapTableMenu extends AbstractContainerMenu {
    public static final int MAP = 0;
    public static final int LAPIS = 1;
    /** The slot for the item from the place. */
    public static final int PLACE = 2;
    private static final int INPUTS = 3;
    public static final int LAPIS_COST = 3;

    private final Container inputs = new SimpleContainer(INPUTS);
    private final ContainerLevelAccess access;

    /** On the client. */
    MapTableMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL);
    }

    public MapTableMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(MapsModule.MAP_TABLE, containerId);
        this.access = access;
        // One blank map at a time, because the finished map takes its place.
        addSlot(new InputSlot(MAP, 8, 1, Spellbeasts.id("container/slot/map")) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.MAP);
            }
        });
        addSlot(new InputSlot(LAPIS, 26, Item.DEFAULT_MAX_STACK_SIZE, Identifier.withDefaultNamespace("container/slot/lapis_lazuli")) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.LAPIS_LAZULI);
            }
        });
        addSlot(new InputSlot(PLACE, 44, Item.DEFAULT_MAX_STACK_SIZE, null) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return groupFor(stack) != null;
            }
        });
        addStandardInventorySlots(inventory, 8, 84);
    }

    /** The place that this item comes from, or null if it doesn't stand for any. */
    public static @Nullable BeastGroup groupFor(ItemStack stack) {
        for (BeastGroup group : BeastGroup.values()) {
            if (stack.is(group.mapItem())) {
                return group;
            }
        }
        return null;
    }

    /** The place whose item lies in the table. */
    public @Nullable BeastGroup group() {
        return groupFor(inputs.getItem(PLACE));
    }

    /** Whether everything for a map is there. */
    public boolean isReady(Player player) {
        return inputs.getItem(MAP).is(Items.MAP) && group() != null
                && (inputs.getItem(LAPIS).getCount() >= LAPIS_COST || player.hasInfiniteMaterials());
    }

    /** The only button makes the map. */
    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button != 0 || !isReady(player)) {
            return false;
        }
        access.execute((level, pos) -> {
            ItemStack map = LairMapItem.of(group());
            inputs.getItem(LAPIS).consume(LAPIS_COST, player);
            inputs.getItem(PLACE).consume(1, player);
            inputs.setItem(MAP, map);
            level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1, level.getRandom().nextFloat() * 0.1F + 0.9F);
        });
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        // Each input only takes its own kind, so the game finds the right one.
        if (stack.isEmpty() || !(index < INPUTS ? moveItemStackTo(stack, INPUTS, slots.size(), true) : moveItemStackTo(stack, 0, INPUTS, false))) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, Blocks.ENCHANTING_TABLE);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        access.execute((level, pos) -> clearContainer(player, inputs));
    }

    /** One of the three in a row under the book. */
    private abstract class InputSlot extends Slot {
        private final int most;
        private final @Nullable Identifier icon;

        private InputSlot(int index, int x, int most, @Nullable Identifier icon) {
            super(inputs, index, x, 48, Slot.Section.INPUT);
            this.most = most;
            this.icon = icon;
        }

        @Override
        public int getMaxStackSize() {
            return most;
        }

        @Override
        public @Nullable Identifier getNoItemIcon() {
            return icon;
        }
    }
}
