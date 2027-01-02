package dev.spellbeasts.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.trophy.Trophies;
import dev.spellbeasts.trophy.Trophy;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.Vec3;

/**
 * One picture of every look of every block of both mods, all taken from the same side, for going through them one by one. Only with
 * "-Pbeast=blocks", or "-Pbeast=blocks:black_log" for one block. The pictures and a list of them go to {@code build/pictures/blocks}.
 *
 * <p>It fails when a block has a look that isn't in {@link #tiles()}, so a new block can't be forgotten.
 */
public final class BlockPictures implements FabricClientGameTest {
    private static final int SIZE = 400;
    private static final int FOV = 30;
    private static final float YAW = 150;
    private static final float PITCH = 24;
    /** The first layer of air of a flat world. */
    private static final int FLOOR = -60;
    /** For what hangs in the sky. */
    private static final int HIGH = 20;
    /** The game picks a look by where a block stands. This far from the middle one that fits is searched. */
    private static final int SEARCH = 12;
    /** Without telling the neighbours, so that plants stay on concrete. */
    private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final Block GROUND = Blocks.CONCRETE.lightGray();

    /** One block in a picture. {@code look} is the number of the model it has to have, or -1 if that doesn't matter. */
    private record Put(int x, int y, int z, BlockState state, int look) {
    }

    /** One picture. {@code data} is what the block entity at the origin gets, or null. */
    private static final class Tile {
        final Block block;
        final String caption;
        final List<Put> puts = new ArrayList<>();
        Trophy trophy;
        String data;
        /** What stands there instead of a block, or null. */
        String entity;
        /** Blocks that only hold something up, and don't have to be seen whole. */
        int props;
        double bigger = 1;
        /** Seen from below, high up in the air. */
        boolean above;
        int wait = 3;

        Tile(Block block, String caption) {
            this.block = block;
            this.caption = caption;
        }

        Tile put(int x, int y, int z, BlockState state, int look) {
            puts.add(new Put(x, y, z, state, look));
            return this;
        }

        Tile put(int x, int y, int z, BlockState state) {
            return put(x, y, z, state, -1);
        }

        /** Must come before everything else. */
        Tile prop(int x, int y, int z, BlockState state) {
            props++;
            return put(x, y, z, state);
        }

        Tile with(String nbt) {
            data = nbt;
            return this;
        }

        Tile bigger(double times) {
            bigger = times;
            return this;
        }
    }

    private final List<Tile> tiles = new ArrayList<>();
    private final Map<Block, JsonObject> models = new LinkedHashMap<>();

    @Override
    public void runTest(ClientGameTestContext context) {
        String[] wanted = System.getProperty("spellbeasts.beast", "").split(":");
        if (!wanted[0].equals("blocks")) {
            return;
        }
        Set<String> only = wanted.length > 1 ? Set.of(wanted[1].split("\\+")) : Set.of();
        tiles();
        findForgotten();
        tiles.removeIf(tile -> !only.isEmpty() && !only.contains(id(tile.block)));
        context.runOnClient(client -> {
            client.options.fov().set(FOV);
            client.options.vignette().set(false);
            client.gui.hud.toggle();
        });
        Path folder = Path.of(System.getProperty("spellbeasts.pictures"), "blocks");
        JsonArray list = new JsonArray();
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            for (String command : new String[] {"gamerule spawn_mobs false", "gamerule advance_time false", "gamerule random_tick_speed 0", "gamerule block_drops false",
                "gamerule send_command_feedback false", "weather clear", "time set noon", "gamemode spectator @a",
                "fill -60 -61 -60 60 -61 60 light_gray_concrete"}) {
                world.getServer().runCommand(command);
            }
            Files.createDirectories(folder);
            for (boolean night : new boolean[] {false, true}) {
                world.getServer().runCommand("time set " + (night ? "midnight" : "noon"));
                Map<String, Integer> count = new LinkedHashMap<>();
                for (Tile tile : tiles) {
                    int number = count.merge(id(tile.block), 1, Integer::sum);
                    // One picture at night is enough to see how a block glows.
                    boolean glows = tile.puts.stream().anyMatch(put -> put.state.is(tile.block) && put.state.getLightEmission() > 0);
                    if (night && (!glows || count.containsKey(id(tile.block) + " at night"))) {
                        continue;
                    }
                    if (night) {
                        count.put(id(tile.block) + " at night", 1);
                    }
                    String file = id(tile.block) + (night ? "_night" : "_%02d".formatted(number)) + ".png";
                    Files.move(shoot(context, world, tile), folder.resolve(file), StandardCopyOption.REPLACE_EXISTING);
                    JsonObject entry = new JsonObject();
                    entry.addProperty("file", file);
                    entry.addProperty("block", id(tile.block));
                    entry.addProperty("name", Component.translatable(tile.block.getDescriptionId()).getString());
                    entry.addProperty("caption", night ? "at night" : tile.caption);
                    entry.addProperty("item", tile.block.asItem() != Items.AIR);
                    entry.addProperty("light", tile.puts.stream().filter(put -> put.state.is(tile.block)).mapToInt(put -> put.state.getLightEmission()).max().orElse(0));
                    list.add(entry);
                }
            }
            Files.writeString(folder.resolve("list.json"), list.toString());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // What there is to see

    private void tiles() {
        for (String name : List.of("paper_turf", "paper_soil", "crimson_moss", "pressed_paper", "red_wax", "white_ice", "runesilver_ore", "runesilver_block",
            "shelf_planks", "whitewood_planks", "bleached_planks", "black_bricks", "cracked_black_bricks", "smooth_black_stone", "pale_stone", "pale_stone_bricks", "cracked_pale_stone_bricks", "smooth_pale_stone", "old_rune", "brass",
            "page_leaves", "crimson_leaves", "golden_leaves")) {
            cube(name);
        }
        for (String name : List.of("paper_log", "black_log", "bleached_log", "duskwood_wood", "whitewood_wood", "bleached_wood", "stripped_duskwood_log", "stripped_whitewood_log", "stripped_bleached_log",
            "stripped_duskwood_wood", "stripped_whitewood_wood", "stripped_bleached_wood", "thorny_bleached_log", "petrified_bone")) {
            pillar(name);
        }
        for (String name : List.of("shelf_stairs", "whitewood_stairs", "bleached_stairs", "wild_rock_stairs", "black_brick_stairs", "smooth_black_stone_stairs", "pale_stone_stairs", "pale_stone_brick_stairs", "smooth_pale_stone_stairs")) {
            tile(name, "straight").put(0, 0, 0, state(name, "facing=north"));
            tile(name, "outer corner").put(0, 0, 0, state(name, "facing=north,shape=outer_left"));
            tile(name, "inner corner").put(0, 0, 0, state(name, "facing=north,shape=inner_left"));
            tile(name, "upside down").put(0, 0, 0, state(name, "facing=north,half=top"));
        }
        for (String name : List.of("duskwood_slab", "whitewood_slab", "bleached_slab", "wild_rock_slab", "black_brick_slab", "smooth_black_stone_slab", "pale_stone_slab", "pale_stone_brick_slab", "smooth_pale_stone_slab")) {
            tile(name, "lower half").put(0, 0, 0, state(name, "type=bottom"));
            tile(name, "upper half").put(0, 0, 0, state(name, "type=top"));
            tile(name, "both halves").put(0, 0, 0, state(name, "type=double"));
        }

        for (String name : List.of("page_grass", "crimson_grass", "crimson_fern", "wax_bloom", "white_lily", "golden_bell", "firecap", "ember_bloom", "poison_cap",
            "paper_sapling", "crimson_sapling", "golden_sapling")) {
            tile(name, "one").put(0, 0, 0, state(name, ""));
            if (!name.endsWith("sapling")) {
                patch(name);
            }
        }
        for (String name : List.of("tall_golden_grass", "tall_crimson_fern", "quill_reed")) {
            tile(name, "one").put(0, 0, 0, state(name, "half=lower")).put(0, 1, 0, state(name, "half=upper"));
            Tile patch = tile(name, "a patch");
            for (int i = 0; i < 9; i++) {
                patch.put(i % 3, 0, i / 3, state(name, "half=lower")).put(i % 3, 1, i / 3, state(name, "half=upper"));
            }
        }
        for (int look = 0; look < looks(block("bramble"), state("bramble", "facing=up")); look++) {
            tile("bramble", "on the ground, look " + (look + 1)).put(0, 0, 0, state("bramble", "facing=up"), look);
        }
        tile("bramble", "on the side of a log").prop(-1, 0, 0, state("black_log", "axis=z")).put(0, 0, 0, state("bramble", "facing=east"));
        tile("bramble", "under a log").prop(0, 1, 0, state("black_log", "axis=z")).put(0, 0, 0, state("bramble", "facing=down"));
        patch("bramble");
        for (String name : List.of("crimson_litter", "white_litter", "golden_litter")) {
            for (int many = 1; many <= 4; many++) {
                tile(name, many + (many == 1 ? " piece" : " pieces")).put(0, 0, 0, state(name, "segment_amount=" + many));
            }
            Tile floor = tile(name, "a patch, with the game's own brown ones");
            for (int i = 0; i < 25; i++) {
                String how = "segment_amount=" + (2 + i * 7 % 3) + ",facing=" + List.of("north", "east", "south", "west").get(i * 5 % 4);
                floor.put(i % 5, 0, i / 5, i % 3 == 1 ? changed(Blocks.LEAF_LITTER.defaultBlockState(), how) : state(name, how));
            }
        }
        for (String wood : List.of("duskwood", "whitewood", "bleached")) {
            wood(wood + "_");
        }
        for (String stone : List.of("wild_rock", "smooth_black_stone", "pale_stone", "smooth_pale_stone")) {
            buttonAndPlate(stone + "_");
        }
        for (String name : List.of("wild_rock_wall", "black_brick_wall", "smooth_black_stone_wall", "pale_stone_wall", "pale_stone_brick_wall", "smooth_pale_stone_wall")) {
            tile(name, "a post").put(0, 0, 0, state(name, ""));
            tile(name, "a piece of wall").put(0, 0, 0, state(name, "up=true,east=low")).put(1, 0, 0, state(name, "up=false,east=low,west=low")).put(2, 0, 0, state(name, "up=true,west=low"));
            tile(name, "two high").put(0, 0, 0, state(name, "up=true,east=tall")).put(1, 0, 0, state(name, "up=false,east=tall,west=tall")).put(2, 0, 0, state(name, "up=true,west=tall"))
                .put(0, 1, 0, state(name, "up=true,east=low")).put(1, 1, 0, state(name, "up=false,east=low,west=low")).put(2, 1, 0, state(name, "up=true,west=low"));
        }
        tile("red_lily_pad", "plain").prop(0, -1, 0, Blocks.WATER.defaultBlockState()).put(0, 0, 0, state("red_lily_pad", ""), 0);
        tile("red_lily_pad", "with a blossom, 1 in 8").prop(0, -1, 0, Blocks.WATER.defaultBlockState()).put(0, 0, 0, state("red_lily_pad", ""), 1);

        for (String name : List.of("crimson_strands", "golden_strands", "white_strands")) {
            BlockState leaves = state(name.replace("strands", "leaves").replace("white", "page"), "");
            tile(name, "the end").prop(0, 1, 0, leaves).put(0, 0, 0, state(name, "tip=true")).bigger(1.2);
            tile(name, "three long").prop(0, 3, 0, leaves).put(0, 2, 0, state(name, "tip=false")).put(0, 1, 0, state(name, "tip=false")).put(0, 0, 0, state(name, "tip=true"));
        }
        tile("crimson_vine", "the end").prop(0, 1, 0, state("red_wax", "")).put(0, 0, 0, state("crimson_vine", "tip=true"));
        tile("crimson_vine", "three long").prop(0, 3, 0, state("red_wax", "")).put(0, 2, 0, state("crimson_vine", "tip=false")).put(0, 1, 0, state("crimson_vine", "tip=false"))
            .put(0, 0, 0, state("crimson_vine", "tip=true"));
        tile("crimson_vine", "standing").put(0, 0, 0, state("crimson_vine", "hanging=false,tip=false")).put(0, 1, 0, state("crimson_vine", "hanging=false,tip=true"));
        for (String[] spike : new String[][] {{"red_spike", "red_wax"}, {"black_spike", "pressed_paper"}, {"white_ice_spike", "white_ice"}}) {
            String name = spike[0];
            for (String way : new String[] {"standing", "hanging"}) {
                boolean hangs = way.equals("hanging");
                for (int tall = 1; tall <= 3; tall++) {
                    Tile tile = tile(name, way + ", " + tall + " long");
                    if (hangs) {
                        tile.prop(0, tall, 0, state(spike[1], ""));
                    }
                    for (int thick = 0; thick < tall; thick++) {
                        tile.put(0, hangs ? thick : tall - 1 - thick, 0, state(name, "hanging=" + hangs + ",thick=" + thick));
                    }
                }
            }
        }

        Tile pool = tile("ink", "a pool");
        for (int i = 0; i < 9; i++) {
            pool.put(i % 3, -1, i / 3, state("ink", ""));
        }
        Tile flow = tile("ink", "flowing").put(0, 0, 0, GROUND.defaultBlockState()).put(0, 1, 0, state("ink", "")).bigger(1.5);
        flow.wait = 25;
        tile("keystone", "empty").put(0, 0, 0, state("keystone", "lock=empty"));
        String key = "{Key:{id:\"spellbeasts:rune_key\",count:1}}";
        tile("keystone", "key inside").with(key).put(0, 0, 0, state("keystone", "lock=empty")).bigger(1.3);
        tile("keystone", "key turned").with(key).put(0, 0, 0, state("keystone", "lock=turned")).bigger(1.3);
        tile("keystone", "key taken out").put(0, 0, 0, state("keystone", "lock=turned"));
        tile("keystone", "portal open").put(0, 0, 0, state("keystone", "lock=open"));
        for (boolean isOpen : new boolean[] {false, true}) {
            Tile ring = tile("bookwild_portal", isOpen ? "open" : "the ring, with the key in one of its locks");
            for (int i = 0; i < 25; i++) {
                int x = i % 5 - 2, z = i / 5 - 2, far = Math.max(Math.abs(x), Math.abs(z));
                if (far < 2 && isOpen) {
                    ring.put(x, -1, z, state("bookwild_portal", "part=" + (x + 2 + 3 * (z + 1))));
                } else if (far < 2) {
                    ring.put(x, -1, z, Blocks.AIR.defaultBlockState());
                } else {
                    ring.put(x, -1, z, x == 0 || z == 0 ? state("keystone", "facing=" + (x == 0 ? "east" : "north") + ",lock=" + (isOpen ? "open" : z == 2 ? "turned" : "empty"))
                        : (Math.abs(x) == Math.abs(z) ? Blocks.REDSTONE_BLOCK : Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState());
                }
            }
        }
        altar("without tablets", 0);
        altar("three tablets", 7);
        altar("all six tablets", 63);

        for (int fragments = 0; fragments <= 3; fragments++) {
            tile("rune_stone", fragments == 0 ? "empty" : fragments + (fragments == 1 ? " fragment" : " fragments")).put(0, 0, 0, state("rune_stone", "lit=false")).with("{Fragments:" + fragments + "}");
        }
        tile("rune_stone", "key fragments").put(0, 0, 0, state("rune_stone", "lit=false")).with("{Fragments:4,Piece:\"spellbeasts:rune_key_fragment\"}");
        tile("rune_stone", "carvings lit").put(0, 0, 0, state("rune_stone", "lit=true")).with("{Fragments:4}");
        for (boolean rare : new boolean[] {false, true}) {
            for (BeastType<?> type : BeastTypes.all()) {
                if (type.hasLairs() && !type.isBoss()) {
                    trophy("trophy", new Trophy(type.id(), rare), type, rare ? "rare " : "");
                }
            }
        }
        for (BeastType<?> type : BeastTypes.all()) {
            if (type.isBoss()) {
                trophy("boss_trophy", new Trophy(type.id(), true), type, "");
            }
        }
    }

    private void buttonAndPlate(String of) {
        for (String down : new String[] {"", "pressed"}) {
            String is = "powered=" + !down.isEmpty();
            tile(of + "button", down.isEmpty() ? "on the ground" : down).put(0, 0, 0, state(of + "button", "face=floor," + is));
            tile(of + "pressure_plate", down.isEmpty() ? "plain" : down).put(0, 0, 0, state(of + "pressure_plate", is));
        }
    }

    /** All that is made of a wood and isn't a cube, a pillar, stairs or a slab. */
    private void wood(String wood) {
        String fence = wood + "fence", gate = wood + "fence_gate", door = wood + "door", trapdoor = wood + "trapdoor", shelf = wood + "shelf";
        tile(fence, "a post").put(0, 0, 0, state(fence, ""));
        tile(fence, "a corner").put(0, 0, 0, state(fence, "east=true,south=true")).put(1, 0, 0, state(fence, "west=true")).put(0, 0, 1, state(fence, "north=true"));
        for (String open : new String[] {"closed", "open"}) {
            String is = ",open=" + open.equals("open");
            tile(gate, open).put(0, 0, 0, state(gate, "facing=south" + is));
            tile(gate, open + ", between walls").put(0, 0, 0, state(gate, "facing=south,in_wall=true" + is));
            Tile pair = tile(door, "a pair, " + open);
            for (int y = 0; y < 2; y++) {
                String half = "facing=north,half=" + (y == 0 ? "lower" : "upper") + is;
                pair.put(0, y, 0, state(door, half + ",hinge=right")).put(1, y, 0, state(door, half + ",hinge=left"));
            }
        }
        tile(trapdoor, "at the bottom").put(0, 0, 0, state(trapdoor, "facing=north,half=bottom"));
        tile(trapdoor, "at the top").put(0, 0, 0, state(trapdoor, "facing=north,half=top"));
        tile(trapdoor, "open").put(0, 0, 0, state(trapdoor, "facing=south,open=true"));
        buttonAndPlate(wood);
        String words = "{front_text:{messages:[\"\",\"Spellbeasts\",\"\",\"\"]}}", dark = words.replace("messages", "color:\"" + (wood.startsWith("duskwood") ? "white" : "black") + "\",messages");
        BlockState back = GROUND.defaultBlockState();
        for (int turn = 0; turn < 4; turn++) {
            tile(wood + "sign", turn == 0 ? "on the ground" : "turned, " + turn).with(dark).put(0, 0, 0, state(wood + "sign", "rotation=" + turn));
            tile(wood + "hanging_sign", turn == 0 ? "on chains" : "on chains, turned, " + turn).with(dark).prop(0, 1, 0, back).put(0, 0, 0, state(wood + "hanging_sign", "rotation=" + turn));
            tile(wood + "hanging_sign", turn == 0 ? "on one point" : "on one point, turned, " + turn).with(dark).prop(0, 1, 0, state(fence, "")).put(0, 0, 0, state(wood + "hanging_sign", "attached=true,rotation=" + turn));
        }
        tile(wood + "wall_sign", "on a wall").with(dark).prop(0, 0, -1, back).put(0, 0, 0, state(wood + "wall_sign", "facing=south"));
        tile(wood + "wall_hanging_sign", "on the side of a wall").with(dark).prop(-1, 0, 0, back).put(0, 0, 0, state(wood + "wall_hanging_sign", "facing=south"));
        String things = "{Items:[{Slot:0b,id:\"spellbeasts:rune\",count:1},{Slot:2b,id:\"spellbeasts:white_lily\",count:1}]}";
        tile(shelf, "with two things on it").with(things).prop(0, 0, -1, back).put(0, 0, 0, state(shelf, "facing=south"));
        tile(shelf, "powered").prop(0, 0, -1, back).put(0, 0, 0, state(shelf, "facing=south,powered=true"));
        tile(shelf, "three powered, side by side").prop(0, 0, -1, back).prop(1, 0, -1, back).prop(2, 0, -1, back).put(0, 0, 0, state(shelf, "facing=south,powered=true,side_chain=left"))
            .put(1, 0, 0, state(shelf, "facing=south,powered=true,side_chain=center")).put(2, 0, 0, state(shelf, "facing=south,powered=true,side_chain=right"));
        for (String boat : new String[] {"boat", "chest_boat"}) {
            Tile tile = tile(wood + "pressure_plate", boat.replace('_', ' ')).put(0, 0, 0, Blocks.AIR.defaultBlockState()).bigger(1.5);
            tile.entity = "spellbeasts:" + wood + boat;
            tile.wait = 8;
        }
    }

    private void cube(String name) {
        int looks = looks(block(name), state(name, ""));
        for (int look = 0; look < looks; look++) {
            tile(name, looks == 1 ? "the only look" : "look " + (look + 1)).put(0, 0, 0, state(name, ""), look);
        }
        Tile wall = tile(name, looks == 1 ? "a wall" : "a wall, mixed by the game");
        for (int i = 0; i < 27; i++) {
            wall.put(i % 3, i / 9, i / 3 % 3, state(name, ""));
        }
    }

    private void pillar(String name) {
        int looks = looks(block(name), state(name, "axis=y"));
        for (int look = 0; look < looks; look++) {
            tile(name, looks == 1 ? "standing" : "look " + (look + 1)).put(0, 0, 0, state(name, "axis=y"), look);
        }
        tile(name, "lying").put(0, 0, 0, state(name, "axis=z"));
        Tile trunk = tile(name, "a trunk");
        for (int y = 0; y < 4; y++) {
            trunk.put(0, y, 0, state(name, "axis=y"));
        }
    }

    private void patch(String name) {
        Tile patch = tile(name, "a patch");
        for (int i = 0; i < 9; i++) {
            patch.put(i % 3, 0, i / 3, state(name, ""));
        }
    }

    private void altar(String caption, int tablets) {
        Tile tile = tile("altar", caption).with("{Tablets:" + tablets + "}").put(0, 0, 0, state("altar", "facing=south,part=4"));
        tile.bigger = 2.6;
    }

    private void trophy(String name, Trophy trophy, BeastType<?> type, String rare) {
        // Turned a little towards the camera.
        Tile tile = tile(name, rare + Component.translatable(type.entity().getDescriptionId()).getString()).put(0, 0, 0, Trophies.state(trophy, 15));
        tile.trophy = trophy;
        tile.bigger = trophy.isGreat() ? 2.6 : 1.25;
        tile.wait = 8;
    }

    private Tile tile(String name, String caption) {
        Tile tile = new Tile(block(name), caption);
        tiles.add(tile);
        return tile;
    }

    // Looks

    private static List<Block> ours() {
        return BuiltInRegistries.BLOCK.stream().filter(block -> BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(Spellbeasts.MOD_ID)).toList();
    }

    private static String id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath();
    }

    private static Block block(String name) {
        return BuiltInRegistries.BLOCK.getOptional(Spellbeasts.id(name)).orElseThrow(() -> new AssertionError("No block " + name));
    }

    /** A block with some of its values changed, written like in a command: {@code "axis=x,half=top"}. */
    private static BlockState state(String name, String values) {
        return changed(block(name).defaultBlockState(), values);
    }

    private static BlockState changed(BlockState state, String values) {
        for (String value : values.isEmpty() ? new String[0] : values.split(",")) {
            String[] parts = value.split("=");
            state = with(state, state.getBlock().getStateDefinition().getProperty(parts[0]), parts[1]);
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
        return state.setValue(property, property.getValue(value).orElseThrow());
    }

    private static <T extends Comparable<T>> String value(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    /** The entries a block picks from by chance, each as a model with its weight, in the order of its file. */
    private JsonArray choices(BlockState state) {
        JsonObject file = models.computeIfAbsent(state.getBlock(), block -> {
            String path = "/assets/spellbeasts/blockstates/" + id(block) + ".json";
            try (var in = new InputStreamReader(BlockPictures.class.getResourceAsStream(path), StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(in).getAsJsonObject();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        if (file.has("multipart")) {
            // None of these uses chance: together the parts are one look.
            StringBuilder all = new StringBuilder();
            for (JsonElement part : file.getAsJsonArray("multipart")) {
                JsonElement when = part.getAsJsonObject().get("when");
                if (when == null || fits(state, when.getAsJsonObject())) {
                    all.append(part.getAsJsonObject().getAsJsonObject("apply").get("model").getAsString()).append('+');
                }
            }
            JsonObject look = new JsonObject();
            look.addProperty("model", all.toString());
            JsonArray one = new JsonArray();
            one.add(look);
            return one;
        }
        for (Map.Entry<String, JsonElement> variant : file.getAsJsonObject("variants").entrySet()) {
            JsonObject when = new JsonObject();
            Arrays.stream(variant.getKey().split(",")).filter(s -> !s.isEmpty()).map(s -> s.split("=")).forEach(s -> when.addProperty(s[0], s[1]));
            if (fits(state, when)) {
                if (variant.getValue().isJsonArray()) {
                    return variant.getValue().getAsJsonArray();
                }
                JsonArray one = new JsonArray();
                one.add(variant.getValue());
                return one;
            }
        }
        throw new AssertionError("No model for " + state);
    }

    private static boolean fits(BlockState state, JsonObject when) {
        if (when.has("AND") || when.has("OR")) {
            boolean all = when.has("AND");
            var conditions = when.getAsJsonArray(all ? "AND" : "OR").asList().stream().map(JsonElement::getAsJsonObject);
            return all ? conditions.allMatch(one -> fits(state, one)) : conditions.anyMatch(one -> fits(state, one));
        }
        return when.entrySet().stream().allMatch(entry -> Arrays.asList(entry.getValue().getAsString().split("\\|"))
            .contains(value(state, state.getBlock().getStateDefinition().getProperty(entry.getKey()))));
    }

    /** The different models in there. The same one turned round doesn't count. */
    private List<String> different(BlockState state) {
        List<String> different = new ArrayList<>();
        for (JsonElement choice : choices(state)) {
            String model = choice.getAsJsonObject().get("model").getAsString();
            if (!different.contains(model)) {
                different.add(model);
            }
        }
        return different;
    }

    /** Like the above, but what is put together from parts, like a fence, counts as its parts. */
    private List<String> parts(BlockState state) {
        return different(state).stream().flatMap(model -> Arrays.stream(model.split("\\+"))).filter(model -> !model.isEmpty()).toList();
    }

    private int looks(Block block, BlockState state) {
        return different(state).size();
    }

    /** Which look the game gives a block there, in the same way as its own renderer. */
    private JsonObject picked(BlockState state, BlockPos pos) {
        JsonArray choices = choices(state);
        int total = 0;
        for (JsonElement choice : choices) {
            total += weight(choice);
        }
        int left = RandomSource.create(state.getSeed(pos)).nextInt(total);
        for (JsonElement choice : choices) {
            left -= weight(choice);
            if (left < 0) {
                return choice.getAsJsonObject();
            }
        }
        throw new AssertionError();
    }

    private static int weight(JsonElement choice) {
        return choice.getAsJsonObject().has("weight") ? choice.getAsJsonObject().get("weight").getAsInt() : 1;
    }

    private void findForgotten() {
        Set<String> forgotten = new TreeSet<>();
        for (Block block : ours()) {
            if (block.defaultBlockState().liquid()) {
                // Drawn by the game without a model.
                continue;
            }
            block.getStateDefinition().getPossibleStates().forEach(state -> parts(state).forEach(model -> forgotten.add(id(block) + " " + model)));
        }
        for (Tile tile : tiles) {
            for (Put put : tile.puts) {
                if (put.state.is(tile.block) && !put.state.liquid()) {
                    List<String> models = different(put.state);
                    if (models.size() == 1) {
                        parts(put.state).forEach(model -> forgotten.remove(id(tile.block) + " " + model));
                    } else if (put.look >= 0) {
                        forgotten.remove(id(tile.block) + " " + models.get(Math.max(put.look, 0)));
                    }
                }
            }
        }
        if (!forgotten.isEmpty()) {
            throw new AssertionError("These looks have no picture: " + forgotten);
        }
    }

    // Taking them

    private Path shoot(ClientGameTestContext context, TestSingleplayerContext world, Tile tile) {
        BlockPos at = spot(tile).above(tile.above ? HIGH : 0);
        Map<BlockPos, BlockState> before = new LinkedHashMap<>();
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            for (Put put : tile.puts) {
                BlockPos pos = at.offset(put.x, put.y, put.z);
                before.put(pos, level.getBlockState(pos));
                level.setBlock(pos, put.state, tile.wait > 20 ? Block.UPDATE_ALL : QUIETLY);
            }
            BlockEntity entity = level.getBlockEntity(at);
            if (tile.trophy != null) {
                ItemStack item = Trophies.of(tile.trophy);
                entity.applyComponentsFromItemStack(item);
                level.sendBlockUpdated(at, entity.getBlockState(), entity.getBlockState(), 3);
            }
        });
        if (tile.entity != null) {
            world.getServer().runCommand("summon " + tile.entity + " " + (at.getX() + 0.5) + " " + at.getY() + " " + (at.getZ() + 0.5) + " {Rotation:[30f,0f],Tags:[\"pictured\"]}");
        }
        if (tile.data != null) {
            world.getServer().runCommand("data merge block " + at.getX() + " " + at.getY() + " " + at.getZ() + " " + tile.data);
        }
        Vec3 low = new Vec3(99, 99, 99), high = new Vec3(-99, -99, -99);
        for (Put put : tile.puts.subList(tile.props, tile.puts.size())) {
            low = new Vec3(Math.min(low.x, put.x), Math.min(low.y, put.y), Math.min(low.z, put.z));
            high = new Vec3(Math.max(high.x, put.x + 1), Math.max(high.y, put.y + 1), Math.max(high.z, put.z + 1));
        }
        double radius = high.subtract(low).length() / 2 * tile.bigger;
        Vec3 middle = Vec3.atLowerCornerOf(at).add(low.add(high).scale(0.5)).add(0, tile.above ? 0 : (tile.bigger - 1) / 2, 0);
        float pitch = tile.above ? -PITCH : PITCH;
        Vec3 eye = middle.subtract(Vec3.directionFromRotation(pitch, YAW).scale(radius / Math.sin(Math.toRadians(FOV / 2.0))));
        world.getServer().runCommand(String.format(Locale.ROOT, "tp @a %.3f %.3f %.3f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, YAW, pitch));
        context.waitTicks(tile.wait);
        world.getConnection().waitForClientboundPackets();
        world.getConnection().waitForChunksRender(false);
        Path picture = context.takeScreenshot(TestScreenshotOptions.of("block").withSize(SIZE, SIZE));
        world.getServer().runOnServer(server -> before.forEach((pos, state) -> server.overworld().setBlock(pos, state, QUIETLY)));
        // Also what fell out of a block that held something.
        world.getServer().runCommand("kill @e[type=!player]");
        if (tile.wait > 20) {
            world.getServer().runCommand("fill -30 -60 -30 30 -57 30 air");
        }
        return picture;
    }

    /** The place nearest to the middle where the game gives everything the look it should have, if it can be not turned round. */
    private BlockPos spot(Tile tile) {
        BlockPos turned = null;
        for (BlockPos pos : BlockPos.withinManhattan(new BlockPos(0, FLOOR, 0), SEARCH)) {
            if (pos.getY() != FLOOR) {
                continue;
            }
            boolean fits = true, isTurned = false;
            for (Put put : tile.puts) {
                if (put.look >= 0) {
                    JsonObject picked = picked(put.state, pos.offset(put.x, put.y, put.z));
                    fits &= picked.get("model").getAsString().equals(different(put.state).get(put.look));
                    isTurned |= picked.has("y");
                }
            }
            if (fits && !isTurned) {
                return pos.immutable();
            }
            if (fits && turned == null) {
                turned = pos.immutable();
            }
        }
        if (turned == null) {
            throw new AssertionError("No place for " + id(tile.block) + ", " + tile.caption);
        }
        return turned;
    }
}
