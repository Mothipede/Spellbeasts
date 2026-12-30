package dev.spellbeasts.beast;

import dev.spellbeasts.config.SpellbeastsConfig;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.biome.Biome;
import org.jspecify.annotations.Nullable;

/** Every beast there is, in the order they were registered. */
public final class BeastTypes {
    private static final Map<Identifier, BeastType<?>> BY_ID = new LinkedHashMap<>();
    private static final Map<EntityType<?>, BeastType<?>> BY_ENTITY = new LinkedHashMap<>();

    static void add(BeastType<?> type) {
        if (BY_ID.putIfAbsent(type.id(), type) != null) {
            throw new IllegalStateException("Beast registered twice: " + type.id());
        }
        BY_ENTITY.put(type.entity(), type);
    }

    /** The beast with this id, or null if nothing by that name is installed. */
    public static @Nullable BeastType<?> get(Identifier id) {
        return BY_ID.get(id);
    }

    static BeastType<?> of(EntityType<?> entity) {
        return BY_ENTITY.get(entity);
    }

    public static Collection<BeastType<?>> all() {
        return Collections.unmodifiableCollection(BY_ID.values());
    }

    /** All that belong in the mod as it is set. The night hunters are kept for the add-on. */
    public static List<BeastType<?>> inPlay() {
        return BY_ID.values().stream().filter(type -> SpellbeastsConfig.isExtended() || !type.curse()).<BeastType<?>>map(type -> type).toList();
    }

    /** The wild beasts that live on the surface in this biome. A curse is no wild beast. */
    public static List<BeastType<?>> onLandIn(Holder<Biome> biome) {
        return BY_ID.values().stream().filter(type -> type.spawns() != null && !type.curse() && !type.underground() && biome.is(type.biomes()))
                .<BeastType<?>>map(type -> type).toList();
    }

    private BeastTypes() {
    }
}
