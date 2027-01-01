package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The fortresses, named after the Elders in them. Decides the look of all but the arena, and which key its Keymaster has. */
public enum Fortress {
    OLD_CINDER(BossBarColor.RED, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CHISELED_POLISHED_BLACKSTONE, Blocks.POLISHED_BASALT, Blocks.POLISHED_BLACKSTONE,
            Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_WALL,
            List.of(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.BLACKSTONE)),
    GRANDMOTHER_SHELL(BossBarColor.GREEN, Blocks.MOSSY_STONE_BRICKS, Blocks.CHISELED_STONE_BRICKS, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.STONE_BRICKS,
            Blocks.MOSSY_STONE_BRICK_STAIRS, Blocks.MOSSY_STONE_BRICK_WALL,
            List.of(Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE)),
    THE_QUIET_ONE(BossBarColor.WHITE, Blocks.TUFF_BRICKS, Blocks.CHISELED_TUFF_BRICKS, Blocks.STRIPPED_PALE_OAK_LOG, Blocks.POLISHED_TUFF,
            Blocks.TUFF_BRICK_STAIRS, Blocks.TUFF_BRICK_WALL,
            List.of(Blocks.TUFF, Blocks.TUFF, Blocks.POLISHED_TUFF)),
    LONG_THUNDER(BossBarColor.BLUE, Blocks.DEEPSLATE_BRICKS, Blocks.CHISELED_DEEPSLATE, Blocks.STRIPPED_SPRUCE_LOG, Blocks.POLISHED_DEEPSLATE,
            Blocks.DEEPSLATE_BRICK_STAIRS, Blocks.DEEPSLATE_BRICK_WALL,
            List.of(Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES, Blocks.COBBLED_DEEPSLATE)),
    FATHER_FATHOM(BossBarColor.PURPLE, Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE, Blocks.STRIPPED_WARPED_STEM, Blocks.PRISMARINE,
            Blocks.PRISMARINE_BRICK_STAIRS, Blocks.PRISMARINE_WALL,
            List.of(Blocks.PRISMARINE, Blocks.PRISMARINE, Blocks.DARK_PRISMARINE)),
    NINE_SWORDS(BossBarColor.RED, Blocks.MUD_BRICKS, Blocks.CHISELED_STONE_BRICKS, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.PACKED_MUD,
            Blocks.MUD_BRICK_STAIRS, Blocks.MUD_BRICK_WALL,
            List.of(Blocks.PACKED_MUD, Blocks.PACKED_MUD, Blocks.ROOTED_DIRT)),
    SLOW_WINTER(BossBarColor.WHITE, Blocks.POLISHED_ANDESITE, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_LOG, Blocks.ANDESITE,
            Blocks.POLISHED_ANDESITE_STAIRS, Blocks.ANDESITE_WALL,
            List.of(Blocks.ANDESITE, Blocks.SNOW_BLOCK, Blocks.SNOW_BLOCK));

    final BossBarColor barColor;
    final Block wall;
    /** For the band along the walls and the ring on the floor. */
    final Block trim;
    final Block pillar;
    final Block floor;
    final Block stairs;
    /** The narrow kind of wall, for posts and stumps. */
    final Block post;
    /** What the walls and floors look like where they are old. */
    final List<Block> worn;

    Fortress(BossBarColor barColor, Block wall, Block trim, Block pillar, Block floor, Block stairs, Block post, List<Block> worn) {
        this.barColor = barColor;
        this.wall = wall;
        this.trim = trim;
        this.pillar = pillar;
        this.floor = floor;
        this.stairs = stairs;
        this.post = post;
        this.worn = worn;
    }

    /** The id of the Elder, for example {@code old_cinder}. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The key that opens its arena. The bosses register it. */
    Item key() {
        return BuiltInRegistries.ITEM.getValue(Spellbeasts.id(id() + "_key"));
    }

    static Fortress byId(String id) {
        for (Fortress fortress : values()) {
            if (fortress.id().equals(id)) {
                return fortress;
            }
        }
        return OLD_CINDER;
    }
}
