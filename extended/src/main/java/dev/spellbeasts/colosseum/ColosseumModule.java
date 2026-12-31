package dev.spellbeasts.colosseum;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.spellbeasts.Spellbeasts;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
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
        Islands.register();
        Sunset.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
            Commands.literal(Spellbeasts.MOD_ID)
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(command())));
    }

    /**
     * {@code /spellbeasts colosseum} goes there. {@code island <name> <percent>} hurts an island, {@code restore} brings all of them
     * back, and {@code explosion tnt} or {@code explosion own} chooses how they go.
     */
    private static LiteralArgumentBuilder<CommandSourceStack> command() {
        LiteralArgumentBuilder<CommandSourceStack> islands = Commands.literal("island");
        for (Island island : Island.values()) {
            islands.then(Commands.literal(island.name().toLowerCase(Locale.ROOT)).then(Commands.argument("percent", IntegerArgument.integer(0, 100))
                .executes(context -> change(context.getSource(), level -> Islands.setHealth(level, island, IntegerArgument.getInteger(context, "percent") / 100F)))));
        }
        return Commands.literal("colosseum").executes(context -> visit(context.getSource()))
            .then(islands)
            .then(Commands.literal("restore").executes(context -> change(context.getSource(), Islands::restore)))
            .then(Commands.literal("explosion")
                .then(Commands.literal("tnt").executes(context -> change(context.getSource(), level -> Islands.explodeLikeTnt(level, true))))
                .then(Commands.literal("own").executes(context -> change(context.getSource(), level -> Islands.explodeLikeTnt(level, false)))));
    }

    private static int change(CommandSourceStack source, Consumer<ServerLevel> change) {
        change.accept(source.getServer().getLevel(DIMENSION));
        return 1;
    }

    /** {@code /spellbeasts colosseum}: goes to its entrance. */
    private static int visit(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = source.getServer().getLevel(DIMENSION);
        player.teleportTo(level, ENTRANCE.x, ENTRANCE.y, ENTRANCE.z, Set.of(), 180, 0, true);
        return 1;
    }

    /** Nobody builds, breaks or pours anything here, whether by hand or with an item. Only in creative mode one can. */
    public static boolean isUntouchable(Level level, Player player) {
        return level.dimension() == DIMENSION && !player.isCreative();
    }

    private ColosseumModule() {
    }
}
