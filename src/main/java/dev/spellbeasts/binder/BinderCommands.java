package dev.spellbeasts.binder;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.spellbeasts.Spellbeasts;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.StructurePiece;

/** {@code /spellbeasts camp}, {@code /spellbeasts hold} and {@code /spellbeasts key_hall <elder>}: builds one right there, for trying things out. */
public final class BinderCommands {
    /** How far a piece may reach outside its box, for example to put earth below a camp. */
    private static final int MARGIN = 8;

    static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> {
            LiteralArgumentBuilder<CommandSourceStack> hall = Commands.literal("key_hall");
            for (Fortress fortress : Fortress.values()) {
                hall.then(Commands.literal(fortress.id()).executes(context -> {
                    CommandSourceStack source = context.getSource();
                    buildHall(source.getLevel(), fortress, BlockPos.containing(source.getPosition()),
                            Direction.fromYRot(source.getRotation().y));
                    return 1;
                }));
            }
            // The game adds this to the rest of the command, which has the same name.
            dispatcher.register(Commands.literal(Spellbeasts.MOD_ID)
                    .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                    .then(hall)
                    .then(Commands.literal("camp").executes(context -> {
                        CommandSourceStack source = context.getSource();
                        buildCamp(source.getLevel(), BlockPos.containing(source.getPosition()), Direction.fromYRot(source.getRotation().y),
                                source.getLevel().getRandom().nextInt(CampPiece.LOOKS), true);
                        return 1;
                    }))
                    .then(Commands.literal("hold").executes(context -> {
                        CommandSourceStack source = context.getSource();
                        buildHold(source.getLevel(), BlockPos.containing(source.getPosition()), Direction.fromYRot(source.getRotation().y));
                        return 1;
                    })));
        });
    }

    /** Builds a camp with its people. This block is its corner with the lowest coordinates, on top of the ground. */
    public static void buildCamp(ServerLevel level, BlockPos corner, Direction ahead, int look, boolean hasCaptive) {
        build(level, new CampPiece(corner, ahead, look, hasCaptive), corner);
    }

    /** Builds the Keymaster's hold with him in it. This block is its corner with the lowest coordinates, on top of the ground. */
    public static void buildHold(ServerLevel level, BlockPos corner, Direction ahead) {
        build(level, new HoldPiece(corner, ahead), corner);
    }

    /** Builds a Key Hall with its Keymaster, see {@link KeyHallPiece}. */
    public static void buildHall(ServerLevel level, Fortress fortress, BlockPos wayIn, Direction ahead) {
        build(level, new KeyHallPiece(fortress, wayIn, ahead), wayIn);
    }

    private static void build(ServerLevel level, StructurePiece piece, BlockPos pos) {
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(),
                piece.getBoundingBox().inflatedBy(MARGIN), ChunkPos.containing(pos), pos);
    }

    private BinderCommands() {
    }
}
