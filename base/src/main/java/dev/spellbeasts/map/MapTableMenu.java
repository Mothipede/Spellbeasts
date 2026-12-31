package dev.spellbeasts.map;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.bestiary.Bestiary;
import java.util.Set;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

/** What an enchanting table does instead of enchanting: a blank map, lapis and something that stands for a land make a map to a lair there. */
public final class MapTableMenu extends AbstractContainerMenu {
    public static final int MAP = 0;
    public static final int LAPIS = 1;
    /** The slot for the thing that stands for a land. */
    public static final int PLACE = 2;
    /** Where the finished map is taken from. */
    public static final int RESULT = 3;
    private static final int INPUTS = 3;
    private static final int OWN_SLOTS = 4;

    private final Container inputs = new SimpleContainer(INPUTS) {
        @Override
        public void setChanged() {
            super.setChanged();
            slotsChanged(this);
        }
    };
    private final ResultContainer result = new ResultContainer();
    private final ContainerLevelAccess access;
    private final Player player;
    /** Of the maps it makes. Only known on the server. */
    private final MapStrength strength;
    /** How much lapis and how many of the thing one map takes, which the client is told. */
    private final DataSlot lapisCost = addDataSlot(DataSlot.standalone());
    private final DataSlot placeCost = addDataSlot(DataSlot.standalone());
    /** When it last made its sound, because a shift-click makes several maps at once. */
    private long lastSound;

    /** On the client. */
    MapTableMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL, 0);
    }

    public MapTableMenu(int containerId, Inventory inventory, ContainerLevelAccess access, int shelves) {
        super(MapsModule.MAP_TABLE, containerId);
        this.access = access;
        strength = MapStrength.of(shelves);
        boolean isMax = shelves >= MapStrength.ALL_SHELVES;
        lapisCost.set(isMax ? 1 : 3);
        placeCost.set(isMax ? 1 : 2);
        player = inventory.player;
        // Around the book: lapis on its left, the thing on its right, the map below, and the finished one next to that.
        addSlot(new InputSlot(MAP, 80, 51, Spellbeasts.id("container/slot/map")) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.MAP);
            }
        });
        addSlot(new InputSlot(LAPIS, 40, 22, Identifier.withDefaultNamespace("container/slot/lapis_lazuli")) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.LAPIS_LAZULI);
            }
        });
        addSlot(new InputSlot(PLACE, 120, 22, null) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return groupFor(stack) != null;
            }
        });
        addSlot(new Slot(result, 0, 145, 51, Slot.Section.RESULT) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(Player taker, ItemStack stack) {
                pay(taker);
                super.onTake(taker, stack);
            }
        });
        addStandardInventorySlots(inventory, 8, 84);
    }

    /** The land that this item stands for, or null if it doesn't stand for any. */
    public static @Nullable BeastGroup groupFor(ItemStack stack) {
        for (BeastGroup group : BeastGroup.values()) {
            if (stack.is(group.mapItem())) {
                return group;
            }
        }
        return null;
    }

    /** The land whose item lies in the table. */
    public @Nullable BeastGroup group() {
        return groupFor(inputs.getItem(PLACE));
    }

    public int lapisCost() {
        return lapisCost.get();
    }

    public int placeCost() {
        return placeCost.get();
    }

    public boolean hasLapis() {
        return inputs.getItem(LAPIS).getCount() >= lapisCost() || player.hasInfiniteMaterials();
    }

    /** Whether there are enough of the thing that stands for a land. */
    public boolean hasPlace() {
        return group() != null && (inputs.getItem(PLACE).getCount() >= placeCost() || player.hasInfiniteMaterials());
    }

    /** Lays the finished map out as soon as everything is there. Only on the server, which then tells the client. */
    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        access.execute((level, pos) -> {
            boolean isReady = hasPlace() && hasLapis() && inputs.getItem(MAP).is(Items.MAP);
            result.setItem(0, isReady ? LairMapItem.of(group(), strength) : ItemStack.EMPTY);
            broadcastChanges();
        });
    }

    private void pay(Player taker) {
        if (taker instanceof ServerPlayer mapmaker && group() != null) {
            Bestiary.note(mapmaker, Set.of(Bestiary.mapItem(group())));
        }
        inputs.getItem(MAP).consume(1, taker);
        inputs.getItem(LAPIS).consume(lapisCost(), taker);
        inputs.getItem(PLACE).consume(placeCost(), taker);
        inputs.setChanged();
        access.execute((level, pos) -> {
            if (lastSound != level.getGameTime()) {
                lastSound = level.getGameTime();
                level.playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 1, level.getRandom().nextFloat() * 0.1F + 0.9F);
            }
        });
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        // Each input only takes its own kind, so the game finds the right one.
        if (stack.isEmpty() || !(index < OWN_SLOTS ? moveItemStackTo(stack, OWN_SLOTS, slots.size(), true) : moveItemStackTo(stack, 0, INPUTS, false))) {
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

    /** A double click on a map doesn't collect the finished one. */
    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != result && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, Blocks.ENCHANTING_TABLE);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        // The map that wasn't taken isn't paid for.
        result.removeItemNoUpdate(0);
        access.execute((level, pos) -> clearContainer(player, inputs));
    }

    /** One of the three things that a map is made of. */
    private abstract class InputSlot extends Slot {
        private final @Nullable Identifier icon;

        private InputSlot(int index, int x, int y, @Nullable Identifier icon) {
            super(inputs, index, x, y, Slot.Section.INPUT);
            this.icon = icon;
        }

        @Override
        public @Nullable Identifier getNoItemIcon() {
            return icon;
        }
    }
}
