package dev.spellbeasts.binder;

import dev.spellbeasts.test.Sheet;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;

/**
 * Pictures of the parts of the fortresses, set down in an empty world. It takes a minute instead of the many that a visit to real
 * ones does, so it is what to look at while changing how they are built. Only runs when asked for: {@code -Pbeast=fortress_gallery}.
 */
public final class FortressGallery implements FabricClientGameTest {
    private static final int APART = 40;
    private static final int HEIGHT = 80;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("fortress_gallery")) {
            return;
        }
        this.context = context;
        Sheet sheet = new Sheet(context, "fortress_gallery", 640, 400);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            world.getServer().runCommand("gamerule minecraft:spawn_mobs false");
            world.getServer().runCommand("gamerule minecraft:advance_time false");
            world.getServer().runCommand("time set noon");
            world.getServer().runCommand("gamemode spectator @a");
            for (Fortress fortress : Fortress.values()) {
                int x = fortress.ordinal() * APART;
                BlockPos door = new BlockPos(x, HEIGHT, 0);
                look(door.offset(-9, 5, -12), door.offset(1, 4, 4));
                world.getServer().runCommand("fill %d %d %d %d %d %d minecraft:grass_block".formatted(x - 16, HEIGHT - 1, -18, x + 16, HEIGHT - 1, 16));
                build(new GatePiece(fortress, door, Direction.SOUTH, 4));
                look(door.offset(-9, 5, -12), door.offset(1, 4, 4));
                sheet.shoot(fortress.id() + ": gate");
                BlockPos room = new BlockPos(x, HEIGHT, APART);
                look(room, room.offset(0, 0, 5));
                RoomPiece.Kind kind = RoomPiece.Kind.values()[fortress.ordinal() % RoomPiece.Kind.values().length];
                build(new RoomPiece(fortress, kind, room, Direction.SOUTH, Direction.SOUTH));
                look(room.offset(1, 1, 0), room.offset(-1, 0, 8));
                sheet.shoot(fortress.id() + ": " + kind.name().toLowerCase(Locale.ROOT));
                look(room.offset(-1, 1, 10), room.offset(1, 0, 2));
                sheet.shoot("from the other side");
                BlockPos hall = new BlockPos(x, HEIGHT, 2 * APART);
                look(hall, hall.offset(0, 0, 5));
                build(new KeyHallPiece(fortress, hall, Direction.SOUTH));
                look(hall.offset(1, 1, 1), hall.offset(-3, 1, 14));
                sheet.shoot(fortress.id() + ": hall");
            }
        }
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
