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
 * The rune fragments that the Binders and old chests have, and the maps to lairs in old chests, unless their settings are off. How
 * much is plain data, in {@code loot_table/rune_fragments} and {@code loot_table/lair_map_in_old_chest}.
 */
final class BinderLoot {
    /** Places that are old, hidden or guarded, so that it takes some courage. No villages, which cost nothing. */
    private static final List<ResourceKey<LootTable>> OLD_CHESTS = List.of(BuiltInLootTables.SIMPLE_DUNGEON, BuiltInLootTables.ABANDONED_MINESHAFT,
            BuiltInLootTables.STRONGHOLD_LIBRARY, BuiltInLootTables.STRONGHOLD_CORRIDOR, BuiltInLootTables.DESERT_PYRAMID, BuiltInLootTables.JUNGLE_TEMPLE,
            BuiltInLootTables.WOODLAND_MANSION, BuiltInLootTables.PILLAGER_OUTPOST, BuiltInLootTables.ANCIENT_CITY, BuiltInLootTables.SHIPWRECK_TREASURE,
            BuiltInLootTables.RUINED_PORTAL, BuiltInLootTables.TRIAL_CHAMBERS_REWARD);
    static final ResourceKey<LootTable> CAMP = table("chests/binder_camp");
    static final ResourceKey<LootTable> HOLD = table("chests/keymaster_hold");
    /** For each table the one that is rolled as well. */
    private static final Map<ResourceKey<LootTable>, ResourceKey<LootTable>> FRAGMENTS = new HashMap<>();

    static void register() {
        for (String binder : List.of("binder_catcher", "binder_warden", "binder_scribe")) {
            FRAGMENTS.put(table("entities/" + binder), table("rune_fragments/binder"));
        }
        FRAGMENTS.put(CAMP, table("rune_fragments/camp"));
        FRAGMENTS.put(HOLD, table("rune_fragments/camp"));
        OLD_CHESTS.forEach(chest -> FRAGMENTS.put(chest, table("rune_fragments/old_chest")));
        LootTableEvents.MODIFY.register((key, builder, source, registries) -> {
            if (SpellbeastsConfig.get().runes) {
                add(builder, FRAGMENTS.get(key), registries);
            }
            if (SpellbeastsConfig.get().beastMaps && OLD_CHESTS.contains(key)) {
                add(builder, table("lair_map_in_old_chest"), registries);
            }
        });
    }

    static void add(LootTable.Builder builder, @Nullable ResourceKey<LootTable> added, HolderLookup.Provider registries) {
        if (added != null) {
            builder.withPool(LootPool.lootPool().add(NestedLootTable.lootTableReference(registries.lookupOrThrow(Registries.LOOT_TABLE).getOrThrow(added))));
        }
    }

    static ResourceKey<LootTable> table(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id(path));
    }

    private BinderLoot() {
    }
}
