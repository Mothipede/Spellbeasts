package dev.spellbeasts.map;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import java.util.Objects;
import java.util.stream.StreamSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jspecify.annotations.Nullable;

/**
 * What an enchanting table does instead of enchanting: a map, lapis and something that stands for a land make a map to a lair there. It
 * looks for the lair at once, so that it can refuse if there is none. Both empty maps and drawn ones will do, and a drawn one keeps its land.
 */
public final class MapTableMenu extends AbstractContainerMenu {
    public static final int MAP = 0;
    public static final int LAPIS = 1;
    /** The slot for the thing that stands for a land. */
    public static final int PLACE = 2;
    /** Where the finished map is taken from. */
    public static final int RESULT = 3;
    private static final int INPUTS = 3;
    private static final int OWN_SLOTS = 4;
    /** The time in each tick that the search may take. A tick has 50 million. */
    private static final long SEARCH_NANOS = 10_000_000;

    /** Why the table refuses a map. */
    public enum Refusal {
        NONE, NEEDS_MEDIUM, NEEDS_STRONG, NO_LAIRS
    }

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
    /** The best maps it can enchant, and what empty ones become. Only known on the server. */
    private final MapStrength strength;
    /** How much lapis and how many of the thing one map takes, which the client is told. */
    private final DataSlot lapisCost = addDataSlot(DataSlot.standalone());
    private final DataSlot placeCost = addDataSlot(DataSlot.standalone());
    private final DataSlot refusal = addDataSlot(DataSlot.standalone());
    private final DataSlot looking = addDataSlot(DataSlot.standalone());
    /** What is being looked for, or was. Null as long as the map or the land is missing. */
    private @Nullable Wish wish;
    private @Nullable LairSearch search;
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
                return LairMapItem.canEnchant(stack);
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

    /** Whether the search for a lair is still going on. It can take some seconds. */
    public boolean isLooking() {
        return looking.get() != 0;
    }

    public Refusal refusal() {
        return Refusal.values()[refusal.get()];
    }

    /** Starts to look for a lair as soon as the map and the land are known. Only on the server, which then tells the client. */
    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        access.execute((level, pos) -> {
            if (level instanceof ServerLevel here) {
                Wish now = wish(here, pos);
                if (!Objects.equals(now, wish)) {
                    wish = now;
                    search = now == null || now.strength.compareTo(strength) > 0 ? null
                            : MapTrail.searchFor(now.level, now.from, now.strength.range(), now.group, player);
                }
                layOut();
                broadcastChanges();
            }
        });
    }

    /** The game calls this every tick. */
    @Override
    public void broadcastChanges() {
        if (search != null && !search.isDone()) {
            search.step(SEARCH_NANOS);
            if (search.isDone()) {
                layOut();
            }
        }
        super.broadcastChanges();
    }

    /** Lays out the finished map, or says why there is none. */
    private void layOut() {
        StructureStart lair = search != null && search.isDone() ? search.nearest() : null;
        looking.set(search != null && !search.isDone() ? 1 : 0);
        MapStrength needed = neededStrength();
        refusal.set((needed.compareTo(strength) > 0 ? needed == MapStrength.STRONG ? Refusal.NEEDS_STRONG : Refusal.NEEDS_MEDIUM
                : search != null && search.isDone() && lair == null ? Refusal.NO_LAIRS : Refusal.NONE).ordinal());
        result.setItem(0, wish != null && lair != null && hasPlace() && hasLapis()
                ? LairMapItem.enchant(inputs.getItem(MAP), wish.group, wish.strength, LairTarget.of(wish.level, lair)) : ItemStack.EMPTY);
    }

    /** What a map in the table takes at least. The client doesn't know how large it is. */
    private MapStrength neededStrength() {
        return access.evaluate((level, pos) -> {
            MapItemSavedData land = land(level);
            return land == null ? MapStrength.WEAK : MapStrength.ofScale(land.scale);
        }, MapStrength.WEAK);
    }

    /** What is drawn on the map in the table, or null if it is empty. */
    private @Nullable MapItemSavedData land(Level level) {
        ItemStack map = inputs.getItem(MAP);
        return map.has(DataComponents.MAP_ID) ? MapItem.getSavedData(map, level) : null;
    }

    /** What to look for with the things in the table, or null if there is nothing to look for yet. */
    private @Nullable Wish wish(ServerLevel here, BlockPos table) {
        BeastGroup group = group();
        ItemStack map = inputs.getItem(MAP);
        if (group == null || !LairMapItem.canEnchant(map)) {
            return null;
        }
        MapItemSavedData land = land(here);
        if (land != null) {
            ServerLevel there = here.getServer().getLevel(land.dimension);
            return there == null ? null : new Wish(there, new BlockPos(land.centerX, 0, land.centerZ), neededStrength(), group, map.get(DataComponents.MAP_ID));
        }
        if (!map.is(Items.MAP)) {
            return null;
        }
        // For a land of another dimension an empty map looks around the place that belongs to this one over there, as a portal would.
        ServerLevel there = hasLairs(here, group) ? here : StreamSupport.stream(here.getServer().getAllLevels().spliterator(), false)
                .filter(level -> hasLairs(level, group)).findFirst().orElse(here);
        double scale = DimensionType.getTeleportationScale(here.dimensionType(), there.dimensionType());
        return new Wish(there, BlockPos.containing(table.getX() * scale, 0, table.getZ() * scale), strength, group, null);
    }

    private boolean hasLairs(ServerLevel level, BeastGroup group) {
        return !MapTrail.searchFor(level, BlockPos.ZERO, 0, group, player).isDone();
    }

    private void pay(Player taker) {
        inputs.getItem(MAP).consume(1, taker);
        inputs.getItem(LAPIS).consume(lapisCost(), taker);
        inputs.getItem(PLACE).consume(placeCost(), taker);
        // The next map leads to another lair.
        wish = null;
        search = null;
        inputs.setChanged();
        access.execute((level, pos) -> {
            if (lastSound != level.getGameTime()) {
                lastSound = level.getGameTime();
                level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1, level.getRandom().nextFloat() * 0.1F + 0.9F);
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

    /** A search for the lairs of a land around this place. Each drawn map has its own, because the land on it counts. */
    private record Wish(ServerLevel level, BlockPos from, MapStrength strength, BeastGroup group, @Nullable MapId map) {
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
