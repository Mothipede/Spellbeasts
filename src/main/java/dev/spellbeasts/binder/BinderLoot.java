package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.config.SpellbeastsConfig;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;
import org.jspecify.annotations.Nullable;

/**
 * What the Binders and the small places only have with a certain setting: rune fragments, and chained books for the add-on. How
 * much is plain data, in {@code loot_table/rune_fragments} and {@code loot_table/chained_books}.
 */
final class BinderLoot {
    /** Places that are old, hidden or guarded, so that it takes some courage. No villages, which cost nothing. */
    private static final List<ResourceKey<LootTable>> OLD_CHESTS = List.of(BuiltInLootTables.SIMPLE_DUNGEON, BuiltInLootTables.ABANDONED_MINESHAFT,
            BuiltInLootTables.STRONGHOLD_LIBRARY, BuiltInLootTables.STRONGHOLD_CORRIDOR, BuiltInLootTables.DESERT_PYRAMID, BuiltInLootTables.JUNGLE_TEMPLE,
            BuiltInLootTables.WOODLAND_MANSION, BuiltInLootTables.PILLAGER_OUTPOST, BuiltInLootTables.ANCIENT_CITY, BuiltInLootTables.SHIPWRECK_TREASURE,
            BuiltInLootTables.RUINED_PORTAL, BuiltInLootTables.TRIAL_CHAMBERS_REWARD);
    /** For each table the one that is rolled as well. */
    private static final Map<ResourceKey<LootTable>, ResourceKey<LootTable>> FRAGMENTS = new HashMap<>();
    private static final Map<ResourceKey<LootTable>, ResourceKey<LootTable>> CHAINED_BOOKS = new HashMap<>();

    static void register() {
        for (String binder : List.of("binder_catcher", "binder_warden", "binder_scribe")) {
            FRAGMENTS.put(table("entities/" + binder), table("rune_fragments/binder"));
        }
        FRAGMENTS.put(table("chests/binder_camp"), table("rune_fragments/camp"));
        FRAGMENTS.put(table("chests/keymaster_hold"), table("rune_fragments/camp"));
        for (String place : List.of("broken_wagon", "hunters_hide", "drowned_reading_room", "sunken_reading_room")) {
            FRAGMENTS.put(table("chests/" + place), table("rune_fragments/small_place"));
        }
        OLD_CHESTS.forEach(chest -> FRAGMENTS.put(chest, table("rune_fragments/old_chest")));
        for (String place : List.of("binder_camp", "broken_wagon", "drowned_reading_room")) {
            CHAINED_BOOKS.put(table("chests/" + place), table("chained_books/one"));
        }
        // With a map to a den, which is what the add-on has besides lairs.
        CHAINED_BOOKS.put(table("chests/hunters_hide"), table("chained_books/hunters_hide"));
        CHAINED_BOOKS.put(table("entities/keymaster"), table("chained_books/one"));
        LootTableEvents.MODIFY.register((key, builder, source, registries) -> {
            if (SpellbeastsConfig.get().runes) {
                add(builder, FRAGMENTS.get(key), registries);
            }
            if (SpellbeastsConfig.isExtended()) {
                add(builder, CHAINED_BOOKS.get(key), registries);
            }
        });
    }

    private static void add(LootTable.Builder builder, @Nullable ResourceKey<LootTable> added, HolderLookup.Provider registries) {
        if (added != null) {
            builder.withPool(LootPool.lootPool().add(NestedLootTable.lootTableReference(registries.lookupOrThrow(Registries.LOOT_TABLE).getOrThrow(added))));
        }
    }

    private static ResourceKey<LootTable> table(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id(path));
    }

    private BinderLoot() {
    }
}
