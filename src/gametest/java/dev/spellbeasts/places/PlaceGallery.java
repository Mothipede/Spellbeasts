package dev.spellbeasts.places;

import dev.spellbeasts.places.PlaceStructure.Kind;
import dev.spellbeasts.test.Sheet;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;

/** Like {@link dev.spellbeasts.binder.FortressGallery}, for every look of the small places: {@code -Pbeast=place_gallery}. */
public final class PlaceGallery implements FabricClientGameTest {
    private static final int APART = 40;
    private static final int HEIGHT = 80;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("place_gallery")) {
            return;
        }
        this.context = context;
        Sheet sheet = new Sheet(context, "place_gallery", 640, 400);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            world.getServer().runCommand("gamerule minecraft:spawn_mobs false");
            world.getServer().runCommand("gamerule minecraft:advance_time false");
            world.getServer().runCommand("time set noon");
            world.getServer().runCommand("gamemode spectator @a");
            for (Kind kind : Kind.values()) {
                for (int look = 0; look < PlacePiece.LOOKS; look++) {
                    BlockPos corner = new BlockPos(look * APART + 1, HEIGHT, kind.ordinal() * APART + 1);
                    BlockPos middle = corner.offset(6, 2, 6);
                    look(corner.offset(-5, 8, -8), middle);
                    for (String layer : new String[] {"-3 stone", "-1 grass_block"}) {
                        int y = HEIGHT + Integer.parseInt(layer.split(" ")[0]);
                        world.getServer().runCommand("fill %d %d %d %d %d %d minecraft:%s".formatted(corner.getX() - 8, y, corner.getZ() - 8,
                                corner.getX() + 20, y + (y == HEIGHT - 3 ? 1 : 0), corner.getZ() + 20, layer.split(" ")[1]));
                    }
                    build(kind.maker.make(corner, Direction.SOUTH, look));
                    look(corner.offset(-4, 6, -5), middle);
                    sheet.shoot(kind.getSerializedName() + " " + look);
                    look(corner.offset(-6, 3, 9), middle);
                    sheet.shoot("from the side");
                }
            }        }
        sheet.save();
    }

    /** Everything at once, as if the world were a single chunk. */
    private void build(StructurePiece piece) {
        world.getServer().runOnServer(server -> piece.postProcess(server.overworld(), null, null, RandomSource.create(1),
                BoundingBox.infinite(), ChunkPos.containing(piece.getBoundingBox().getCenter()), piece.getBoundingBox().getCenter()));
    }

    private void look(BlockPos from, BlockPos to) {
        world.getServer().runCommand("tp @p %d.5 %d %d.5 facing %d.5 %d %d.5".formatted(from.getX(), from.getY(), from.getZ(), to.getX(), to.getY() + 1, to.getZ())
                .replace("-0.5", "0.5"));
        context.waitTicks(10);
        world.getConnection().waitForChunksRender();
        context.waitTicks(10);
    }
}