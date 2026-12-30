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

/** {@code /spellbeasts key_hall <elder>}: builds one right there, for trying things out. */
public final class FortressCommands {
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
                    .then(hall));
        });
    }

    /** Builds a Key Hall with its Keymaster, see {@link KeyHallPiece}. */
    public static void buildHall(ServerLevel level, Fortress fortress, BlockPos wayIn, Direction ahead) {
        BinderCommands.build(level, new KeyHallPiece(fortress, wayIn, ahead), wayIn);
    }

    private FortressCommands() {
    }
}
