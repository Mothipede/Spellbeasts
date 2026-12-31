package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.BookwildModule;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Drafts of what the caves of the Bookwild could look like. Builds each one as a block of rock with a cave in it and takes pictures.
 * Only runs with {@code -Pbeast=caves}. The views are read from the file {@code cave_views.txt} if {@code CAVE_VIEWS} names it.
 */
public class CavePictures implements FabricClientGameTest {
    private static final int W = 112, H = 72, L = 128;
    private static final int LOW = 4;
    private static final int X0 = 9008;

    private final BlockState[] cells = new BlockState[W * H * L];
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("caves")) {
            return;
        }
        context.runOnClient(client -> {
            client.options.renderDistance().set(10);
            client.options.simulationDistance().set(5);
            client.getWindow().setWindowed(1280, 720);
        });
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(state -> {
            state.setSeed("paper");
            state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        }).create()) {
            context.runOnClient(client -> client.gui.hud.toggle());
            world.getServer().runCommand("gamerule send_command_feedback false");
            world.getServer().runCommand("gamerule max_block_modifications 2000000");
            world.getServer().runCommand("gamemode spectator @p");
            world.getServer().runCommand("difficulty peaceful");
            String last = "";
            for (String line : views()) {
                String[] v = line.trim().split("\\s+");
                if (v.length < 7 || v[0].startsWith("#")) {
                    continue;
                }
                int z0 = switch (v[0]) { case "binding" -> 0; case "burnt" -> 400; default -> 800; };
                if (!v[0].equals(last)) {
                    last = v[0];
                    build(context, world, v[0], z0);
                }
                if (v[1].startsWith("close")) {
                    v = closeUp(v[0], v[1]);
                }
                double x = X0 + Double.parseDouble(v[2]), y = LOW + Double.parseDouble(v[3]), z = z0 + Double.parseDouble(v[4]);
                world.getServer().runCommand(String.format(Locale.ROOT, "execute in spellbeasts:bookwild run tp @p %.2f %.2f %.2f %s %s", x, y, z, v[5], v[6]));
                world.getConnection().waitForClientboundPackets();
                world.getServer().runCommand("execute in spellbeasts:bookwild run kill @e[type=!player]");
                context.waitTicks(30);
                world.getConnection().waitForChunksRender(false, 20 * 60);
                context.waitTicks(20);
                context.takeScreenshot(TestScreenshotOptions.of("caves_" + v[0] + "_" + v[1]).disableCounterPrefix().withSize(1280, 720));
            }
        }
    }

    private static List<String> views() {
        try {
            return Files.readAllLines(Path.of(System.getenv("CAVE_VIEWS")));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** Stands where the most different plants, ore and light are close by. */
    private String[] closeUp(String look, String name) {
        double best = -1;
        String[] view = null;
        for (int k = 0; k < 6000; k++) {
            int x = 6 + (int) (rnd(k, 1, 5) * (W - 12)), y = 8 + (int) (rnd(k, 2, 5) * 30), z = 12 + (int) (rnd(k, 3, 5) * (L - 24));
            if (!solid(x, y - 1, z) || !at(x, y, z).isAir() || !at(x, y + 1, z).isAir()) {
                continue;
            }
            for (int yaw = 0; yaw < 360; yaw += 30) {
                java.util.Map<Block, Integer> seen = new java.util.HashMap<>();
                double far = 0;
                for (int a = -36; a <= 36; a += 6) {
                    for (int p = -14; p <= 30; p += 4) {
                        double r = Math.toRadians(yaw + a), q = Math.toRadians(p);
                        for (double t = 1; t < 12; t += 0.5) {
                            BlockState hit = at((int) Math.floor(x + 0.5 - Math.sin(r) * Math.cos(q) * t), (int) Math.floor(y + 1.6 - Math.sin(q) * t), (int) Math.floor(z + 0.5 + Math.cos(r) * Math.cos(q) * t));
                            if (!hit.isAir()) {
                                if (t > 2) {
                                    seen.merge(hit.getBlock(), 1, Integer::sum);
                                }
                                far += t;
                                break;
                            }
                        }
                    }
                }
                double score = far / 150;
                for (var e : seen.entrySet()) {
                    String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(e.getKey()).getPath();
                    score += Math.min(e.getValue(), 4) * (id.startsWith("ore") ? 2.5 : e.getKey().defaultBlockState().canOcclude() ? 0.5 : 1);
                }
                if (score > best) {
                    best = score;
                    view = new String[] {look, name, x + 0.5 + "", y + "", z + 0.5 + "", yaw + "", "8"};
                }
            }
        }
        return view;
    }

    private void build(ClientGameTestContext context, TestSingleplayerContext world, String name, int z0) {
        java.util.Arrays.fill(cells, AIR);
        switch (name) {
            case "binding" -> binding();
            case "burnt" -> burnt();
            default -> wax();
        }
        world.getServer().runCommand(String.format(Locale.ROOT, "execute in spellbeasts:bookwild run tp @p %d 100 %d", X0 + W / 2, z0 + L / 2));
        context.waitTicks(100);
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.getLevel(BookwildModule.DIMENSION);
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int y = H - 1; y >= 0; y--) {
                for (int x = 0; x < W; x++) {
                    for (int z = 0; z < L; z++) {
                        level.setBlock(pos.set(X0 + x, LOW + y, z0 + z), cells[index(x, y, z)], Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    }
                }
            }
        });
        world.getServer().runCommand(String.format(Locale.ROOT, "execute in spellbeasts:bookwild run fillbiome %d %d %d %d %d %d spellbeasts_draft:%s",
            X0, LOW, z0, X0 + W - 1, LOW + H - 1, z0 + L - 1, name));
        context.waitTicks(100);
    }

    // ---------- the binding: a tall gorge of red leather, sewn together ----------

    private void binding() {
        BlockState leather = d("leather"), worn = d("worn_leather"), rib = d("rib"), gilt = d("gilt_rib"), glue = d("glue"), lint = d("lint");
        carve((x, y, z) -> {
            double mid = 56 + 13 * noise(z / 46.0, 0, 3.3) * 1.6;
            double up = (y - 9) / 54.0;
            if (up < 0 || up > 1) {
                return 1;
            }
            int step = Math.floorMod(z, 14);
            // Padded between the ribs, like a cushion, and a rib that stands out of the wall.
            double half = 5 + 15 * Math.sin(Math.PI * Math.pow(up, 0.8)) * (0.85 + 0.45 * noise(z / 30.0, y / 26.0, 9));
            half += step < 3 ? -2.2 : 1.6 * Math.sin(Math.PI * (step - 3) / 11.0);
            half += 1.6 * noise(x / 7.0, y / 7.0, z / 7.0);
            return Math.abs(x - mid) - half;
        }, (x, y, z) -> {
            if (Math.floorMod(z, 14) < 3) {
                return Math.floorMod(z, 14) == 1 && Math.floorMod(y, 9) == 4 ? gilt : rib;
            }
            return noise(x / 9.0, y / 5.0, z / 9.0 + 40) > 0.12 ? worn : leather;
        });
        ore("leather", leather);
        for (int z = 0; z < L; z++) {
            int step = Math.floorMod(z, 14);
            // Sewing cords that run over every rib and disappear in the leather on both sides.
            if (step == 13 || step < 4) {
                for (int y = 17; y < 58; y += 9) {
                    for (int side = -1; side <= 1; side += 2) {
                        int x = (int) (56 + 13 * noise((z - step + 1) / 46.0, 0, 3.3) * 1.6);
                        while (x > 1 && x < W - 2 && at(x, y, z).isAir()) {
                            x += side;
                        }
                        set(x - side, y, z, d(y % 18 == 8 ? "red_thread" : "thread"));
                    }
                }
            }
        }
        // Cords across the gorge that hang through.
        for (int z = 8; z < L; z += 21) {
            for (int k = 0; k < (z % 2 == 0 ? 2 : 1); k++) {
                int y = 27 + k * 13 + (int) (rnd(z, k, 1) * 8), slant = (int) (rnd(z, k, 2) * 13) - 6;
                int a = 56, b = 56;
                while (a > 1 && at(a, y, z).isAir()) {
                    a--;
                }
                while (b < W - 2 && at(b, y, z).isAir()) {
                    b++;
                }
                for (int x = a; x <= b; x++) {
                    double t = (x - a) / (double) Math.max(1, b - a);
                    int drop = (int) Math.round(Math.sin(Math.PI * t) * 3.5), zz = z + (int) Math.round(slant * t);
                    BlockState cord = d(k == 0 ? "thread" : "red_thread");
                    set(x, y - drop, zz, cord);
                    set(x, y - drop, zz + 1, cord);
                }
            }
        }
        floors((x, y, z) -> {
            if (at(x, y, z).is(d("thread").getBlock()) || at(x, y, z).is(d("red_thread").getBlock())) {
                return;
            }
            boolean low = y < 13;
            double wet = noise(x / 9.0, 0, z / 9.0);
            if (low && wet > 0.12) {
                set(x, y, z, glue);
                return;
            }
            if (low || y < 17 && rnd(x, y, z) < 0.5) {
                set(x, y, z, lint);
            }
            double r = rnd(x, z, y + 7);
            if (r < 0.10 && noise(x / 6.0, 5, z / 6.0) > -0.05) {
                set(x, y + 1, z, d("frayed_thread"));
            } else if (r > 0.975) {
                set(x, y + 1, z, d("giltcap"));
            }
        });
        ceilings((x, y, z) -> {
            if (at(x, y, z).is(d("thread").getBlock()) || at(x, y, z).is(d("red_thread").getBlock())) {
                return;
            }
            if (rnd(x, y, z) < 0.05) {
                hang(x, y - 1, z, 3 + (int) (rnd(z, x, y) * 13), "ribbon", "ribbon_tip");
            }
            // Glue that leaks through the leather, for light higher up.
            if (noise(x / 5.0, y / 5.0, z / 5.0 + 9) > 0.24) {
                set(x, y, z, glue);
            }
        });
    }

    // ---------- the burnt archive: sheets of charred paper on top of each other ----------

    private void burnt() {
        BlockState ash = d("ash");
        Shape shape = (x, y, z) -> {
            if (y < 7 || y > 56) {
                return 1;
            }
            // Every sheet is three blocks thick and torn off somewhere else.
            int sheet = y / 3;
            double open = noise(x / 34.0, sheet * 3 / 30.0, z / 34.0) * 1.5 + 0.12;
            open += 0.42 * noise(x / 13.0, sheet * 5.7, z / 13.0);
            open -= Math.pow((sheet * 3 - 30) / 30.0, 4) * 0.9;
            // The way through in the middle.
            double path = Math.abs(x - 56 - 22 * noise(z / 40.0, 8, 1) * 1.5) / 15.0;
            open += 0.75 * Math.max(0, 1 - path * path) * (y > 10 && y < 48 ? 1 : 0.2);
            return 0.22 - open;
        };
        carve(shape, (x, y, z) -> {
            double burn = noise(x / 16.0, y / 3 / 3.0, z / 16.0 + 70);
            return y % 3 == 2 && burn > 0.02 ? d("singed_page") : d("char_page");
        });
        for (int x = 1; x < W - 1; x++) {
            for (int z = 1; z < L - 1; z++) {
                for (int y = 1; y < H - 1; y++) {
                    // Fire still creeps along the edges of some sheets.
                    if (solid(x, y, z) && y % 3 == 1 && exposed(x, y, z) && noise(x / 11.0, y / 8.0, z / 11.0 + 20) > 0.06) {
                        set(x, y, z, d("ember_page"));
                    }
                }
            }
        }
        ore("char_page", d("char_page"));
        floors((x, y, z) -> {
            if (noise(x / 8.0, y / 6.0, z / 8.0) > -0.12 && !at(x, y, z).is(d("ember_page").getBlock())) {
                set(x, y, z, ash);
                double r = rnd(x, z, y);
                if (r < 0.07) {
                    set(x, y + 1, z, d("ash_fern"));
                } else if (r > 0.965) {
                    set(x, y + 1, z, d("ember_bloom"));
                }
            }
            if (Math.abs(noise(x / 13.0, y / 9.0, z / 13.0 + 50)) < 0.012) {
                set(x, y, z, d("ember_page"));
                set(x, y + 1, z, AIR);
            }
        });
        ceilings((x, y, z) -> {
            if (rnd(x, y, z) < 0.045 && noise(x / 9.0, 3, z / 9.0) > -0.1) {
                hang(x, y - 1, z, 2 + (int) (rnd(z, x, y) * 9), "cinder_vine", "cinder_tip");
            }
        });
    }

    // ---------- the wax wells: round halls of dried ink with black lakes and giant candles ----------

    private void wax() {
        BlockState ink = d("dried_ink"), wax = d("red_wax"), candle = d("candle_wax");
        int lake = 14;
        carve((x, y, z) -> {
            double a = ball(x, y, z, 50, 26, 38, 34, 27, 30), b = ball(x, y, z, 68, 28, 88, 32, 25, 30), c = ball(x, y, z, 58, 22, 62, 16, 14, 24);
            double v = Math.min(a, Math.min(b, c));
            double rough = 0.30 * noise(x / 12.0, y / 14.0, z / 12.0) + 0.12 * noise(x / 5.0, y / 7.0, z / 5.0);
            return y < 5 ? 1 : v + rough;
        }, (x, y, z) -> ink);
        for (int x = 1; x < W - 1; x++) {
            for (int z = 1; z < L - 1; z++) {
                double run = noise(x / 5.0, 0, z / 5.0 + 90);
                for (int y = 1; y < H - 1; y++) {
                    if (!solid(x, y, z) || !exposed(x, y, z)) {
                        continue;
                    }
                    // Sealing wax that ran down the walls, and lines of writing between.
                    if (run > 0.17 && y > lake + 2 + 20 * rnd(x, 0, z) - 12) {
                        set(x, y, z, wax);
                    } else if (y % 5 == 2 && noise(x / 10.0, y / 5.0, z / 10.0 + 30) > 0.04 && rnd(x, y, z) < 0.9) {
                        set(x, y, z, d("letter_ink"));
                    }
                }
            }
        }
        ore("dried_ink", ink);
        // Cones of ink from the ceiling.
        for (int k = 0; k < 60; k++) {
            int x = 14 + (int) (rnd(k, 1, 1) * 84), z = 8 + (int) (rnd(k, 2, 1) * 112);
            int top = 0;
            for (int y = 25; y < H; y++) {
                if (at(x, y - 1, z).isAir() && solid(x, y, z)) {
                    top = y;
                }
            }
            int length = 5 + (int) (rnd(k, 3, 1) * 14), wide = 1 + length / 6;
            if (top > lake + length + 8) {
                cone(x, top + 1, z, -length, wide, k % 4 == 0 ? wax : ink);
                hang(x, top - length, z, 1, "ink_drip", k % 4 == 0 ? "wax_drip" : "ink_drip");
            }
        }
        // Candles in clusters, most of them on the shores, some out of the lake.
        for (int k = 0; k < 30; k++) {
            int cx = 22 + (int) (rnd(k, 4, 2) * 70), cz = 14 + (int) (rnd(k, 5, 2) * 100);
            for (int i = 0; i < 6; i++) {
                int x = cx + (int) (rnd(k, i, 3) * 11) - 5, z = cz + (int) (rnd(k, i, 4) * 11) - 5;
                if (x < 3 || z < 3 || x > W - 4 || z > L - 4) {
                    continue;
                }
                int y = lake + 14;
                while (y > 2 && at(x, y, z).isAir()) {
                    y--;
                }
                double thick = i == 0 ? 1.5 : i == 1 ? 1.0 : 0;
                int tall = (int) ((i == 0 ? 9 : i == 1 ? 5 : 2) + rnd(k, i, 5) * (i < 2 ? 9 : 4));
                BlockState kind = rnd(k, 1, 6) < 0.6 ? wax : candle;
                if (at(x, y + tall + 3, z).isAir() && y < lake + 13) {
                    candle(x, y, z, Math.max(tall, lake + 4 - y), thick, kind);
                }
            }
        }
        for (int x = 1; x < W - 1; x++) {
            for (int z = 1; z < L - 1; z++) {
                for (int y = 1; y <= lake; y++) {
                    if (at(x, y, z).isAir()) {
                        set(x, y, z, BookwildBlocks.INK.defaultBlockState());
                    }
                }
            }
        }
        floors((x, y, z) -> {
            if (y < lake) {
                return;
            }
            double r = rnd(x, z, y);
            boolean onWax = !at(x, y, z).is(ink.getBlock());
            if (r < 0.10 && !onWax) {
                set(x, y + 1, z, d("red_quill"));
            } else if (r > 0.965 && !onWax) {
                set(x, y + 1, z, d("red_inkcap"));
            } else if (r > 0.94 && !onWax) {
                set(x, y + 1, z, BookwildBlocks.WAX_BLOOM.defaultBlockState());
            }
        });
        ceilings((x, y, z) -> {
            if (rnd(x, y, z) < 0.07) {
                hang(x, y - 1, z, 1, "ink_drip", at(x, y, z).is(wax.getBlock()) ? "wax_drip" : "ink_drip");
            }
        });
    }

    private void candle(int cx, int y0, int cz, int tall, double thick, BlockState kind) {
        int r = (int) Math.ceil(thick) + 1;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double far = Math.sqrt(dx * dx + dz * dz);
                // Wax that ran down makes a foot, and drips stop at different heights.
                int height = far <= thick ? tall : far <= thick + 1 && thick > 0 ? (int) (tall * rnd(cx + dx, cz + dz, 8) * 0.6) : 0;
                for (int y = -2; y < height; y++) {
                    if (at(cx + dx, y0 + y, cz + dz).isAir() || y < 1) {
                        set(cx + dx, y0 + y, cz + dz, kind);
                    }
                }
            }
        }
        set(cx, y0 + tall, cz, d("wick"));
    }

    private void cone(int cx, int y0, int cz, int length, double wide, BlockState kind) {
        int n = Math.abs(length), way = Integer.signum(length);
        for (int i = 0; i < n; i++) {
            double r = wide * Math.pow(1 - i / (double) n, 1.3);
            int reach = (int) Math.ceil(r);
            for (int dx = -reach; dx <= reach; dx++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    if (dx * dx + dz * dz <= r * r + 0.2) {
                        set(cx + dx, y0 + way * i, cz + dz, kind);
                    }
                }
            }
        }
    }

    private static double ball(double x, double y, double z, double cx, double cy, double cz, double rx, double ry, double rz) {
        double a = (x - cx) / rx, b = (y - cy) / ry, c = (z - cz) / rz;
        return Math.sqrt(a * a + b * b + c * c) - 1;
    }

    // ---------- helpers ----------

    private interface Shape { double at(int x, int y, int z); }

    private interface Paint { BlockState at(int x, int y, int z); }

    private interface Spot { void at(int x, int y, int z); }

    private void carve(Shape shape, Paint paint) {
        for (int x = 0; x < W; x++) {
            for (int z = 0; z < L; z++) {
                for (int y = 0; y < H; y++) {
                    boolean edge = x == 0 || z == 0 || y == 0 || x == W - 1 || z == L - 1 || y >= H - 3;
                    cells[index(x, y, z)] = edge || shape.at(x, y, z) > 0 ? paint.at(x, y, z) : AIR;
                }
            }
        }
    }

    private void ore(String stone, BlockState in) {
        BlockState ore = d("ore_" + stone);
        for (int k = 0; k < 900; k++) {
            int x = 4 + (int) (rnd(k, 1, 77) * (W - 8)), y = 6 + (int) (rnd(k, 2, 77) * 50), z = 4 + (int) (rnd(k, 3, 77) * (L - 8));
            for (int i = 0; i < 6; i++) {
                if (at(x, y, z).is(in.getBlock())) {
                    set(x, y, z, ore);
                }
                x += (int) (rnd(k, i, 78) * 3) - 1;
                y += (int) (rnd(k, i, 79) * 3) - 1;
                z += (int) (rnd(k, i, 80) * 3) - 1;
            }
        }
    }

    private void floors(Spot spot) {
        for (int x = 1; x < W - 1; x++) {
            for (int z = 1; z < L - 1; z++) {
                for (int y = 1; y < H - 4; y++) {
                    if (solid(x, y, z) && at(x, y + 1, z).isAir() && at(x, y + 2, z).isAir()) {
                        spot.at(x, y, z);
                    }
                }
            }
        }
    }

    private void ceilings(Spot spot) {
        for (int x = 1; x < W - 1; x++) {
            for (int z = 1; z < L - 1; z++) {
                for (int y = H - 4; y > 12; y--) {
                    if (solid(x, y, z) && at(x, y - 1, z).isAir() && at(x, y - 4, z).isAir()) {
                        spot.at(x, y, z);
                    }
                }
            }
        }
    }

    private void hang(int x, int y, int z, int length, String middle, String tip) {
        for (int i = 0; i < length && at(x, y - i, z).isAir(); i++) {
            set(x, y - i, z, d(i == length - 1 || !at(x, y - i - 1, z).isAir() ? tip : middle));
        }
    }

    private boolean exposed(int x, int y, int z) {
        return at(x + 1, y, z).isAir() || at(x - 1, y, z).isAir() || at(x, y, z + 1).isAir() || at(x, y, z - 1).isAir() || at(x, y - 1, z).isAir();
    }

    private boolean solid(int x, int y, int z) {
        return at(x, y, z).canOcclude();
    }

    private static BlockState d(String name) {
        return CaveDrafts.get(name);
    }

    private static int index(int x, int y, int z) {
        return (y * L + z) * W + x;
    }

    private BlockState at(int x, int y, int z) {
        return x < 0 || y < 0 || z < 0 || x >= W || y >= H || z >= L ? Blocks.STONE.defaultBlockState() : cells[index(x, y, z)];
    }

    private void set(int x, int y, int z, BlockState state) {
        if (x > 0 && y > 0 && z > 0 && x < W - 1 && y < H - 1 && z < L - 1) {
            cells[index(x, y, z)] = state;
        }
    }

    /** A random number from 0 to 1 that is always the same for the same three numbers. */
    private static double rnd(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        h = (h ^ h >>> 15) * 668265263;
        return ((h ^ h >>> 16) & 0xFFFF) / 65536.0;
    }

    /** Smooth noise, about -0.5 to 0.5. */
    private static double noise(double x, double y, double z) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y), z0 = (int) Math.floor(z);
        double sum = 0;
        double fx = x - x0, fy = y - y0, fz = z - z0;
        for (int i = 0; i < 8; i++) {
            int a = i & 1, b = i >> 1 & 1, c = i >> 2;
            sum += rnd(x0 + a, y0 + b, z0 + c) * ease(a == 0 ? 1 - fx : fx) * ease(b == 0 ? 1 - fy : fy) * ease(c == 0 ? 1 - fz : fz);
        }
        return sum - 0.5;
    }

    private static double ease(double t) {
        return t * t * (3 - 2 * t);
    }
}
