package dev.spellbeasts.test.bookwild;

import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Draft blocks for {@link CavePictures}. They are only in the tests and never in the mod. */
public final class CaveDrafts implements ModInitializer {
    static final String ID = "spellbeasts_draft";
    private static final Map<String, Block> BLOCKS = new LinkedHashMap<>();

    @Override
    public void onInitialize() {
        for (String name : "leather worn_leather rib gilt_rib thread red_thread lint char_page singed_page ash dried_ink red_wax candle_wax".split(" ")) {
            add(name, 0, true);
        }
        add("glue", 13, true);
        add("ember_page", 12, true);
        add("letter_ink", 6, true);
        for (String stone : "leather char_page dried_ink".split(" ")) {
            add("ore_" + stone, 5, true);
        }
        for (String name : "ribbon ribbon_tip frayed_thread ash_fern cinder_vine ink_drip wax_drip red_quill".split(" ")) {
            add(name, 0, false);
        }
        add("giltcap", 11, false);
        add("ember_bloom", 11, false);
        add("cinder_tip", 10, false);
        add("wick", 15, false);
        add("red_inkcap", 8, false);
    }

    static BlockState get(String name) {
        return BLOCKS.get(name).defaultBlockState();
    }

    private static void add(String name, int light, boolean full) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(ID, name));
        BlockBehaviour.Properties p = BlockBehaviour.Properties.of().strength(1).lightLevel(state -> light).setId(key);
        BLOCKS.put(name, Registry.register(BuiltInRegistries.BLOCK, key, new Block(full ? p : p.noCollision().noOcclusion())));
    }
}
