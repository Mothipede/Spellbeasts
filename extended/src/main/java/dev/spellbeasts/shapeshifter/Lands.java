package dev.spellbeasts.shapeshifter;

import static dev.spellbeasts.beast.BeastGroup.*;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.squid.SquidModule;
import dev.spellbeasts.colosseum.Island;
import dev.spellbeasts.item.ModItems;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/**
 * The groups of lands in the Bookwild. Each has a shapeshifter, who turns into the beasts of its lands and leaves a piece of the
 * altar, and one spell boss, which the boss of the bosses turns into while an island of its own floats beside the colosseum.
 *
 * <p>This is the only place that says what belongs together. To move a land or a spell boss, change its line here. In the
 * lairs of the normal world nothing changes with it.
 */
public enum Lands implements StringRepresentable {
    GREEN("green", "FOREST", "mother_shell", FOREST, JUNGLE, PLAINS),
    DRY("dry", "DRY", "nine_blades", DESERT, SNOW),
    WATER("water", "WATER", "stormheron", BeastGroup.WATER, SWAMP),
    CAVES("caves", "CAVES", "thousandshard", BeastGroup.CAVES, DEEP_CAVES),
    HIGHLANDS("highlands", "MOUNTAINS", "quiet_one", MOUNTAIN),
    NETHER("nether", "NETHER", "cinder", BeastGroup.NETHER);

    public static final Codec<Lands> CODEC = StringRepresentable.fromEnum(Lands::values);
    /** All the pieces: {@code data/spellbeasts/tags/item/altar_pieces.json}. */
    public static final TagKey<Item> PIECES = TagKey.create(Registries.ITEM, Spellbeasts.id("altar_pieces"));

    private final String name;
    private final String island;
    private final String spellBoss;
    private final List<BeastGroup> groups;
    private final Item piece;

    Lands(String name, String island, String spellBoss, BeastGroup... groups) {
        this.name = name;
        this.island = island;
        this.spellBoss = spellBoss;
        this.groups = List.of(groups);
        this.piece = ModItems.register("altar_piece_" + name, Item::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    }

    /** What its shapeshifter leaves, for the altar: {@code altar_piece_<name>}. */
    public Item piece() {
        return piece;
    }

    /** The strongest beast of these lands. The boss of the bosses turns into it. */
    public BeastType<?> spellBoss() {
        return BeastTypes.get(Spellbeasts.id(spellBoss));
    }

    /** The one beside the colosseum that lives as long as the {@link #spellBoss}. Empty until it is built. */
    public Optional<Island> island() {
        return Arrays.stream(Island.values()).filter(one -> one.name().equals(island)).findAny();
    }

    /** What its shapeshifter turns into. The squid stays out of it, because the arenas are dry. */
    public List<BeastType<?>> beasts() {
        return groups.stream().flatMap(group -> group.beasts().stream()).filter(type -> type != SquidModule.TYPE).distinct().<BeastType<?>>map(type -> type).toList();
    }

    /** As {@code 0xRRGGBB}. */
    public int color() {
        return groups.getFirst().color();
    }

    /** {@code lands.spellbeasts.<name>} */
    public Component displayName() {
        return Component.translatable("lands.spellbeasts." + name).withColor(color());
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
