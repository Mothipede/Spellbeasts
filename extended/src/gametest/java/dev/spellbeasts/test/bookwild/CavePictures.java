package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.BookwildModule;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** The caves under the Bookwild as the generator makes them, from where a player would stand. Only with "-Pbeast=caves". */
public class CavePictures implements FabricClientGameTest {
    private static final int REACH = 112;

    private record View(BlockPos feet, int yaw, double score) {
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("caves")) {
            return;
        }
        context.runOnClient(client -> {
            client.options.renderDistance().set(BookwildPictures.RENDER_DISTANCE);
            client.options.simulationDistance().set(5);
            client.options.vignette().set(false);
            client.gui.hud.toggle();
        });
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(state -> {
            state.setSeed("paper");
            state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        }).create()) {
            world.getServer().runCommand("gamerule send_command_feedback false");
            List<View> inside = new ArrayList<>(), outside = new ArrayList<>(), closeUp = new ArrayList<>();
            world.getServer().runOnServer(server -> find(server.getLevel(BookwildModule.DIMENSION), inside, outside, closeUp));
            System.out.println("CAVES inside " + inside + "\nCAVES ways in " + outside);
            for (int i = 0; i < inside.size(); i++) {
                shoot(context, world, "cave_in_" + i, inside.get(i));
            }
            for (View view : closeUp) {
                shoot(context, world, "cave_ore", view);
            }
            for (int i = 0; i < outside.size(); i++) {
                shoot(context, world, "cave_way_" + i, outside.get(i));
            }
        }
    }

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, String name, View view) {
        BookwildPictures.look(world, view.feet.getX() + 0.5, view.feet.getY() + 0.1, view.feet.getZ() + 0.5, view.yaw, view.feet.getY() > 36 ? 14 : 2);
        // The air as it looks to someone who has been there for a while.
        for (int i = 0; i < 4 && view.feet.getY() < 36; i++) {
            world.getServer().runCommand(String.format(java.util.Locale.ROOT, "execute in spellbeasts:bookwild run particle minecraft:crimson_spore %d %d %d 5 2.5 5 0 110 force", view.feet.getX(), view.feet.getY() + 2, view.feet.getZ()));
        }
        BookwildPictures.shoot(context, world, name);
    }

    /** The spots with the longest and most varied views, not close together. */
    private static void find(ServerLevel level, List<View> inside, List<View> outside, List<View> closeUp) {
        List<View> all = new ArrayList<>(), ways = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int columns = 0, open = 0;
        for (int x = -REACH; x < REACH; x += 5) {
            for (int z = -REACH; z < REACH; z += 5) {
                int land = level.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                boolean cave = false;
                for (int y = Math.min(land + 1, 60); y > 6; y--) {
                    if (!level.getBlockState(pos.set(x, y, z)).is(Blocks.CAVE_AIR) || !level.getBlockState(pos.set(x, y + 1, z)).isAir() || !level.getBlockState(pos.set(x, y - 1, z)).canOcclude()) {
                        continue;
                    }
                    boolean sky = y > land - 1;
                    cave |= !sky;
                    for (int yaw = 0; yaw < 360; yaw += 45) {
                        View view = rate(level, new BlockPos(x, y, z), yaw);
                        if (sky || y < land - 8) {
                            (sky ? ways : all).add(view);
                        }
                    }
                }
                columns++;
                open += cave ? 1 : 0;
            }
        }
        int ore = 0, pools = 0, floors = 0;
        for (BlockPos at : BlockPos.betweenClosed(-REACH, 5, -REACH, REACH - 1, 34, REACH - 1)) {
            BlockState state = level.getBlockState(at);
            if (state.is(BookwildBlocks.RUNESILVER_ORE)) {
                ore++;
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    // Two blocks in front of it, with a floor to stand on.
                    BlockPos feet = at.relative(side, 3).below();
                    if (closeUp.isEmpty() && level.getBlockState(feet).isAir() && level.getBlockState(feet.above()).isAir() && level.getBlockState(feet.below()).canOcclude()
                        && level.getBlockState(at.relative(side)).isAir() && level.getBlockState(at.relative(side, 2)).isAir()) {
                        closeUp.add(new View(feet, (int) side.getOpposite().toYRot(), 0));
                    }
                }
            } else if (at.getY() < 30 && level.getBlockState(pos.setWithOffset(at, 0, 1, 0)).is(Blocks.CAVE_AIR)) {
                pools += state.is(BookwildBlocks.INK) ? 1 : 0;
                floors += state.is(BookwildBlocks.INK) || state.canOcclude() ? 1 : 0;
            }
        }
        System.out.println("CAVES ore " + ore + " in " + 4 * REACH * REACH / 256 + " chunks, pools cover " + 100 * pools / floors + "% of the floors");
        System.out.println("CAVES open under " + 100 * open / columns + "% of the land");
        pick(all, inside, 8, 30);
        pick(ways, outside, 3, 40);
    }

    private static void pick(List<View> from, List<View> to, int count, int apart) {
        from.sort(Comparator.comparingDouble(v -> -v.score));
        for (View view : from) {
            if (to.size() < count && to.stream().allMatch(v -> v.feet.distSqr(view.feet) > apart * apart)) {
                to.add(view);
            }
        }
    }

    private static View rate(ServerLevel level, BlockPos feet, int yaw) {
        Vec3 eye = Vec3.atBottomCenterOf(feet).add(0, 1.7, 0);
        Map<Block, Integer> seen = new HashMap<>();
        double far = 0, near = 0;
        for (int a = -40; a <= 40; a += 10) {
            for (int p = -24; p <= 24; p += 8) {
                Vec3 step = Vec3.directionFromRotation(p, yaw + a);
                for (int t = 1; t <= 40; t++) {
                    BlockState hit = level.getBlockState(BlockPos.containing(eye.add(step.scale(t))));
                    if (hit.is(BookwildBlocks.INK) || hit.is(BookwildBlocks.RUNESILVER_ORE) && t < 16) {
                        // What these pictures are about.
                        far += hit.is(BookwildBlocks.INK) ? 14 : 400;
                    }
                    if (!hit.isAir() || t == 40) {
                        // From outside, the views that go down into the cave count most.
                        far += Math.min(t, 32) + (feet.getY() > 36 && eye.y + step.y * t < feet.getY() - 5 ? 40 : 0);
                        near += t < 4 ? 1 : 0;
                        seen.merge(hit.getBlock(), 1, Integer::sum);
                        break;
                    }
                }
            }
        }
        return new View(feet, yaw, far / 63 + 1.2 * seen.size() - near * 0.8);
    }
}
