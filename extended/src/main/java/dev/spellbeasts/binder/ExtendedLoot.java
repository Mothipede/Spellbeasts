package dev.spellbeasts.binder;

import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootTable;

/** Chained books among what the Binders have. How many is plain data, in {@code loot_table/chained_books}. */
public final class ExtendedLoot {
    /** For each table those that are rolled as well. */
    private static final Map<ResourceKey<LootTable>, List<ResourceKey<LootTable>>> ADDED = Map.of(
            BinderLoot.table("chests/binder_camp"), List.of(BinderLoot.table("chained_books/one")),
            BinderLoot.table("entities/keymaster"), List.of(BinderLoot.table("chained_books/one")));

    public static void register() {
        LootTableEvents.MODIFY.register((key, builder, source, registries) ->
                ADDED.getOrDefault(key, List.of()).forEach(added -> BinderLoot.add(builder, added, registries)));
    }

    private ExtendedLoot() {
    }
}
