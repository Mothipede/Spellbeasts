package dev.spellbeasts.beast;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jspecify.annotations.Nullable;

/** The kinds of land that beasts have their lairs in. Each has its own map, trail colour and lair. */
public enum BeastGroup implements StringRepresentable {
    WATER("water", 0x3FA7D6, () -> Items.KELP),
    PLAINS("plains", 0xE8C547, () -> Items.WHEAT_SEEDS),
    FOREST("forest", 0x4C9A2A, () -> Items.LEAF_LITTER),
    SWAMP("swamp", 0x7A8F3C, () -> Items.BROWN_MUSHROOM),
    SNOW("snow", 0xD6F1FF, () -> Items.SNOWBALL),
    MOUNTAIN("mountain", 0xA9A9B8, () -> Items.FEATHER),
    DESERT("desert", 0xE07B39, () -> Items.BONE),
    JUNGLE("jungle", 0x1FBF75, () -> Items.STICK),
    CAVES("caves", 0xC77B58, () -> Items.STRING),
    DEEP_CAVES("deep_caves", 0x6A5ACD, () -> Items.FERMENTED_SPIDER_EYE),
    NETHER("nether", 0xD62828, () -> Items.GLOWSTONE_DUST);

    public static final Codec<BeastGroup> CODEC = StringRepresentable.fromEnum(BeastGroup::values);

    private final String name;
    private final int color;
    private final Supplier<Item> mapItem;

    BeastGroup(String name, int color, Supplier<Item> mapItem) {
        this.name = name;
        this.color = color;
        this.mapItem = mapItem;
    }

    /** Of its map and the trail to its lairs, as {@code 0xRRGGBB}. */
    public int color() {
        return color;
    }

    /**
     * What goes into the enchanting table for a map to one of its lairs. Natural things that stand for the land, and that one gets
     * without going there first.
     */
    public Item mapItem() {
        return mapItem.get();
    }

    /** {@code group.spellbeasts.<name>} */
    public Component displayName() {
        return Component.translatable("group.spellbeasts." + name).withColor(color);
    }

    /** Where its lairs can be: {@code data/spellbeasts/tags/worldgen/biome/lairs/<name>.json}. */
    public TagKey<Biome> biomes() {
        return TagKey.create(Registries.BIOME, Spellbeasts.id("lairs/" + name));
    }

    /** Its lairs, which a map looks for: {@code data/spellbeasts/tags/worldgen/structure/lairs/<name>.json}. */
    public TagKey<Structure> lairs() {
        return TagKey.create(Registries.STRUCTURE, Spellbeasts.id("lairs/" + name));
    }

    /** The beasts that can live in its lairs. */
    public List<BeastType<?>> beasts() {
        return BeastTypes.all().stream().filter(type -> type.group() == this || type.alsoIn() == this || isVisitor(type)).<BeastType<?>>map(type -> type).toList();
    }

    /** Those that can live in one of its lairs in this biome: some of the Nether only like the soul sand. */
    public List<BeastType<?>> beastsIn(Holder<Biome> biome) {
        return beasts().stream().filter(type -> !isVisitor(type) || biome.is(Biomes.SOUL_SAND_VALLEY)).toList();
    }

    /** The spell boss that a lair in this biome holds now and then, or null. The meadows count as grassland for it. */
    public @Nullable BeastType<?> bossIn(Holder<Biome> biome) {
        BeastGroup land = this == MOUNTAIN && biome.is(Biomes.MEADOW) ? PLAINS : this;
        return BeastTypes.all().stream().filter(type -> type.bossOf().contains(land)).findFirst().orElse(null);
    }

    /** The beasts that have their lairs in this biome, above the ground and out of the water. */
    public static List<BeastType<?>> onLandIn(Holder<Biome> biome) {
        return Stream.of(PLAINS, FOREST, SWAMP, SNOW, MOUNTAIN, DESERT, JUNGLE).filter(group -> biome.is(group.biomes()))
                .<BeastType<?>>flatMap(group -> group.beastsIn(biome).stream()).toList();
    }

    /** Whether it belongs to another group, but lives in the Nether too. */
    private boolean isVisitor(BeastType<?> type) {
        return this == NETHER && type.group() != this && !type.givesInNether().isEmpty();
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
