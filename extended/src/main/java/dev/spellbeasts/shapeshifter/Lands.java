package dev.spellbeasts.shapeshifter;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.bookwild.CaveSpores;
import dev.spellbeasts.colosseum.Island;
import dev.spellbeasts.item.ModItems;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.biome.Biome;
import org.jspecify.annotations.Nullable;

/**
 * The places of the Bookwild, and what belongs to each. The Shifter in an arena there turns into the beasts of its place and
 * leaves its piece of the altar. The {@link Island} beside the colosseum has the spell boss that the boss of the bosses turns into.
 *
 * <p>This is the only place that says what belongs together. To move a beast, change its line here. To swap two spell bosses, swap
 * them in {@link Island}. In the lairs of the normal world nothing changes with it. The altar saves the place of a tablet in
 * this list, so new ones come at the end.
 */
public enum Lands implements StringRepresentable {
    RED_FOREST("red_forest", BookwildModule.PAPER_FOREST, 0xD62828, Island.FOREST, "owl", "mending_stag", "mockmonkey", "switchtail", "dart_frog"),
    GOLDEN_PLAINS("golden_plains", BookwildModule.GOLDEN_PLAINS, 0xE8C547, Island.DRY, "rattlequill", "razorback", "anvilback", "scorpion"),
    /** Without the squid, because the arenas are dry. */
    BLACK_LAKES("black_lakes", BookwildModule.INK_FEN, 0x3FA7D6, Island.WATER, "riptail", "penguin", "newt", "gravemare"),
    /** Below all the others, so it has no biome. */
    CAVES("caves", null, 0x8A6BEA, Island.CAVES, "quarrymole", "leadtoad", "web_spider", "rock_beetle", "bat", "hushmoth"),
    WHITE_GROVE("white_grove", BookwildModule.BLANK_PAGE, 0xD4D4E2, Island.MOUNTAINS, "rimehare", "ice_bear", "penguin", "goldwing", "kitefox"),
    BLACK_SPIRES("black_spires", BookwildModule.BLACK_SPIRES, 0xFF7A1C, Island.NETHER, "emberwolf", "gravemare", "lava_lizard");

    /** How strong the shapes of the golden plains are. With the health and damage of the others it was by far the hardest fight. */
    private static final float GOLDEN_STRENGTH = 0.9F;
    /** The Nether has only three beasts, and one of them is the Emberwolf, which has the least health of all. */
    private static final float NETHER_STRENGTH = 1.15F;

    public static final Codec<Lands> CODEC = StringRepresentable.fromEnum(Lands::values);
    /** All the pieces: {@code data/spellbeasts/tags/item/altar_pieces.json}. */
    public static final TagKey<Item> PIECES = TagKey.create(Registries.ITEM, Spellbeasts.id("altar_pieces"));

    private final String name;
    private final @Nullable ResourceKey<Biome> biome;
    private final int color;
    private final Island island;
    private final List<String> beasts;
    private final Item piece;

    Lands(String name, @Nullable ResourceKey<Biome> biome, int color, Island island, String... beasts) {
        this.name = name;
        this.biome = biome;
        this.color = color;
        this.island = island;
        this.beasts = List.of(beasts);
        this.piece = ModItems.register("altar_piece_" + name, properties -> new Tablet(properties, color), new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant().component(DataComponents.LORE, tooltip()));
    }

    /** That it is one of six, and what a click does. */
    private static ItemLore tooltip() {
        // Without this style, such lines are purple and slanted.
        Style plain = Style.EMPTY.withColor(ChatFormatting.GRAY).withItalic(false);
        return new ItemLore(Stream.of("item.spellbeasts.altar_piece.one_of_six", "item.spellbeasts.altar_piece.leads_to_temple")
                .<Component>map(key -> Component.translatable(key).withStyle(plain)).toList());
    }

    /** Does nothing itself: calling it loads this class, and that registers the pieces. */
    static void register() {
    }

    /** The place with this biome, or null outside the Bookwild. */
    static @Nullable Lands of(Holder<Biome> biome) {
        return Arrays.stream(values()).filter(lands -> lands.biome != null && biome.is(lands.biome)).findAny().orElse(null);
    }

    /** The place that one is in there. */
    public static @Nullable Lands at(ServerLevel level, BlockPos pos) {
        if (level.dimension() != BookwildModule.DIMENSION) {
            return null;
        }
        return CaveSpores.isInCaves(level, pos) ? CAVES : of(level.getBiome(pos));
    }

    /** Whether this beast roams there. Works on both sides. */
    public boolean isHomeOf(BeastType<?> type, RegistryAccess registries) {
        if (biome == null) {
            return BeastTraits.of(type).inBookwildCaves();
        }
        return registries.lookupOrThrow(Registries.BIOME).getOrThrow(biome).is(type.biomes());
    }

    /** The place whose piece this is, or null. */
    public static @Nullable Lands ofPiece(ItemStack stack) {
        return Arrays.stream(values()).filter(lands -> stack.is(lands.piece)).findAny().orElse(null);
    }

    /** What its Shifter leaves, for the altar: {@code altar_piece_<name>}. */
    public Item piece() {
        return piece;
    }

    /** The strongest beast of these lands. The boss of the bosses turns into it. */
    public BeastType<?> spellBoss() {
        return BeastTypes.get(Spellbeasts.id(island.boss));
    }

    /** The one beside the colosseum that lives as long as the {@link #spellBoss}. */
    public Island island() {
        return island;
    }

    /** What its Shifter turns into. */
    public List<BeastType<?>> beasts() {
        return beasts.stream().<BeastType<?>>map(id -> BeastTypes.get(Spellbeasts.id(id))).toList();
    }

    /** How much health its shapes have and how hard they hit, compared with those of other lands. */
    float shapeStrength() {
        return switch (this) {
            case GOLDEN_PLAINS -> GOLDEN_STRENGTH;
            case BLACK_SPIRES -> NETHER_STRENGTH;
            default -> 1;
        };
    }

    /** As {@code 0xRRGGBB}. */
    public int color() {
        return color;
    }

    /** {@code lands.spellbeasts.<name>} */
    public Component displayName() {
        return Component.translatable("lands.spellbeasts." + name).withColor(color());
    }

    /** What its Shifter is called: {@code entity.spellbeasts.shapeshifter.<name>}. */
    public Component shifterName() {
        return Component.translatable("entity.spellbeasts.shapeshifter." + name);
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    /** A piece of the altar, with its name in the color of its stone. */
    private static final class Tablet extends Item {
        private final int color;

        private Tablet(Properties properties, int color) {
            super(properties);
            this.color = color;
        }

        @Override
        public Component getName(ItemStack stack) {
            return super.getName(stack).copy().withColor(color);
        }
    }
}
