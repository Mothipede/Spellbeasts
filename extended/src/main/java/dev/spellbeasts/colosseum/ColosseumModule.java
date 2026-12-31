package dev.spellbeasts.colosseum;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.spellbeasts.Spellbeasts;
import java.util.Set;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Where the boss of the bosses is fought: a half-broken colosseum on a floating rock under a black sky full of stars.
 *
 * <p>For whoever builds the fight: he sits at {@link #MIDDLE}, a player arrives at {@link #ENTRANCE} and looks north, and he
 * wakes when somebody comes closer to the middle than {@link #WAKING_DISTANCE}, which is the dark ring in the floor.
 */
public final class ColosseumModule {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, Spellbeasts.id("colosseum"));
    /** The height one stands at in the arena. */
    static final int FLOOR = 80;
    public static final Vec3 MIDDLE = new Vec3(0.5, FLOOR, 0.5);
    public static final Vec3 ENTRANCE = new Vec3(0.5, FLOOR, 75.5);
    public static final double WAKING_DISTANCE = Ground.WAKING_RING;

    /** What the arena is paved with here, to put it back after something else was in its place. */
    public static BlockState floorAt(int x, int z) {
        return Ground.at(x, -1, z).defaultBlockState();
    }

    public static void register() {
        Registry.register(BuiltInRegistries.FEATURE_TYPE, Spellbeasts.id("colosseum"), ColosseumFeature.CODEC);
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
            Commands.literal(Spellbeasts.MOD_ID)
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.literal("colosseum").executes(context -> visit(context.getSource())))));
    }

    /** {@code /spellbeasts colosseum}: goes to its entrance. */
    private static int visit(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = source.getServer().getLevel(DIMENSION);
        player.teleportTo(level, ENTRANCE.x, ENTRANCE.y, ENTRANCE.z, Set.of(), 180, 0, true);
        return 1;
    }

    private ColosseumModule() {
    }
}
