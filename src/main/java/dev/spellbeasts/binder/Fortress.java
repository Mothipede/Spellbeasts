package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The five fortresses, named after the Elders in them. Decides the look of the Key Hall and which key its Keymaster has. */
public enum Fortress {
    OLD_CINDER(BossBarColor.RED, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CHISELED_POLISHED_BLACKSTONE, Blocks.POLISHED_BASALT, Blocks.POLISHED_BLACKSTONE),
    GRANDMOTHER_SHELL(BossBarColor.GREEN, Blocks.MOSSY_STONE_BRICKS, Blocks.CHISELED_STONE_BRICKS, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.STONE_BRICKS),
    THE_QUIET_ONE(BossBarColor.WHITE, Blocks.TUFF_BRICKS, Blocks.CHISELED_TUFF_BRICKS, Blocks.STRIPPED_PALE_OAK_LOG, Blocks.POLISHED_TUFF),
    LONG_THUNDER(BossBarColor.BLUE, Blocks.DEEPSLATE_BRICKS, Blocks.CHISELED_DEEPSLATE, Blocks.STRIPPED_SPRUCE_LOG, Blocks.POLISHED_DEEPSLATE),
    FATHER_FATHOM(BossBarColor.PURPLE, Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE, Blocks.STRIPPED_WARPED_STEM, Blocks.PRISMARINE);

    final BossBarColor barColor;
    final Block wall;
    /** For the band along the walls and the ring on the floor. */
    final Block trim;
    final Block pillar;
    final Block floor;

    Fortress(BossBarColor barColor, Block wall, Block trim, Block pillar, Block floor) {
        this.barColor = barColor;
        this.wall = wall;
        this.trim = trim;
        this.pillar = pillar;
        this.floor = floor;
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
