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
            "shelf_planks", "black_bricks", "cracked_black_bricks", "smooth_black_stone", "pale_stone", "old_rune", "brass",
            "page_leaves", "crimson_leaves", "golden_leaves")) {
            cube(name);
        }
        for (String name : List.of("paper_log", "black_log", "thorny_black_log", "page_block", "petrified_bone")) {
            pillar(name);
        }
        for (String name : List.of("shelf_stairs", "black_brick_stairs", "pale_stone_stairs")) {
            tile(name, "straight").put(0, 0, 0, state(name, "facing=north"));
            tile(name, "outer corner").put(0, 0, 0, state(name, "facing=north,shape=outer_left"));
            tile(name, "inner corner").put(0, 0, 0, state(name, "facing=north,shape=inner_left"));
            tile(name, "upside down").put(0, 0, 0, state(name, "facing=north,half=top"));
        }
        tile("black_brick_slab", "lower half").put(0, 0, 0, state("black_brick_slab", "type=bottom"));
        tile("black_brick_slab", "upper half").put(0, 0, 0, state("black_brick_slab", "type=top"));
        tile("black_brick_slab", "both halves").put(0, 0, 0, state("black_brick_slab", "type=double"));

        for (String name : List.of("page_grass", "crimson_grass", "crimson_fern", "wax_bloom", "white_lily", "golden_bell", "inkcap", "ember_bloom", "poison_cap",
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
        for (int many = 1; many <= 4; many++) {
            tile("crimson_litter", many + (many == 1 ? " piece" : " pieces")).put(0, 0, 0, state("crimson_litter", "segment_amount=" + many));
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
        tile("doorway", "between two bookshelves").prop(-1, 0, 0, Blocks.BOOKSHELF.defaultBlockState()).prop(1, 0, 0, Blocks.BOOKSHELF.defaultBlockState())
            .put(0, 0, 0, state("doorway", "axis=x,half=lower")).put(0, 1, 0, state("doorway", "axis=x,half=upper")).bigger(1.2);
        tile("key_block", "empty").put(0, 0, 0, state("key_block", "lock=empty"));
        tile("key_block", "key turned").put(0, 0, 0, state("key_block", "lock=turned"));
        tile("key_block", "portal open").put(0, 0, 0, state("key_block", "lock=open"));
        tile("bookwild_portal", "one").put(0, -1, 0, state("bookwild_portal", ""));
        Tile portal = tile("bookwild_portal", "with its four key blocks");
        int[][] around = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        portal.put(0, -1, 0, state("bookwild_portal", ""));
        for (int[] side : around) {
            portal.put(side[0], -1, side[1], state("key_block", "lock=open"));
        }
        Tile way = tile("colosseum_way", "three by three");
        for (int i = 0; i < 9; i++) {
            way.put(i % 3, -1, i / 3, state("colosseum_way", ""));
        }
        altar("without tablets", 0);
        altar("three tablets", 7);
        altar("all six tablets", 63);

        for (Block lectern : ours()) {
            if (id(lectern).endsWith("_lectern")) {
                tile(id(lectern), "looks the same for all eight").put(0, 0, 0, state(id(lectern), "facing=south"));
            }
        }
        // In the order of KeyStandBlock.ELDERS.
        String[] keys = {"empty", "Old Cinder's key", "Grandmother Shell's key", "The Quiet One's key", "Long Thunder's key", "Father Fathom's key", "Slow Winter's key", "Nine Swords' key"};
        for (int key = 0; key < keys.length; key++) {
            tile("key_stand", keys[key]).put(0, 0, 0, state("key_stand", "key=" + key));
        }
        for (int number = 1; number <= 4; number++) {
            tile("storm_rod", "number " + number + ", down").put(0, 0, 0, state("storm_rod", "raised=false,number=" + number));
            tile("storm_rod", "number " + number + ", raised").put(0, 0, 0, state("storm_rod", "raised=true,number=" + number)).bigger(1.4);
        }
        for (int number = 1; number <= 4; number++) {
            tile("storm_cloud", "number " + number + ", dark").put(0, 0, 0, state("storm_cloud", "lit=false,number=" + number)).bigger(2.1).above = true;
            tile("storm_cloud", "number " + number + ", lit").put(0, 0, 0, state("storm_cloud", "lit=true,number=" + number)).bigger(2.1).above = true;
        }
        tile("scale_plate", "up").put(0, 0, 0, state("scale_plate", "sunk=false"));
        tile("scale_plate", "sunk").put(0, 0, 0, state("scale_plate", "sunk=true"));
        tile("quiet_bell", "plain").prop(0, 1, 0, Blocks.DARK_OAK_PLANKS.defaultBlockState()).put(0, 0, 0, state("quiet_bell", "silk=false"));
        tile("quiet_bell", "wrapped in silk").prop(0, 1, 0, Blocks.DARK_OAK_PLANKS.defaultBlockState()).put(0, 0, 0, state("quiet_bell", "silk=true"));
        tile("water_tank", "the only look").put(0, 0, 0, state("water_tank", ""));
        tile("ink_pool", "the only look").put(0, 0, 0, state("ink_pool", ""));

        tile("goldwing_nest", "the only look").put(0, 0, 0, state("goldwing_nest", ""));
        for (int fragments = 0; fragments <= 3; fragments++) {
            tile("rune_stone", fragments == 0 ? "empty" : fragments + (fragments == 1 ? " fragment" : " fragments")).put(0, 0, 0, state("rune_stone", "lit=false")).with("{Fragments:" + fragments + "}");
        }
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
        BlockState state = block(name).defaultBlockState();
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
            block.getStateDefinition().getPossibleStates().forEach(state -> different(state).forEach(model -> forgotten.add(id(block) + " " + model)));
        }
        for (Tile tile : tiles) {
            for (Put put : tile.puts) {
                if (put.state.is(tile.block) && !put.state.liquid()) {
                    List<String> models = different(put.state);
                    if (put.look >= 0 || models.size() == 1) {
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
