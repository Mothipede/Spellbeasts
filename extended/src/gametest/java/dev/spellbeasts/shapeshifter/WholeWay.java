package dev.spellbeasts.shapeshifter;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.colosseum.ColosseumModule;
import dev.spellbeasts.gate.GateModule;
import dev.spellbeasts.runesilver.LastLevel;
import dev.spellbeasts.test.bookwild.BookwildPictures;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Extended from start to end in one world, with the commands from the guide: the portal, an arena, the altar, the colosseum, The
 * Founder and home again. The fights are won by the test. Says "WAY ok" after each step. Only with "-Pbeast=whole_way".
 */
public final class WholeWay implements FabricClientGameTest {
    /** Half seconds until a step has failed. */
    private static final int PATIENCE = 240;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("whole_way")) {
            return;
        }
        this.context = context;
        context.runOnClient(client -> client.options.renderDistance().set(10));
        try (TestSingleplayerContext singleplayer = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(state -> {
            state.setSeed("tryout");
            state.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
        }).create()) {
            world = singleplayer;
            world.getServer().runCommand("gamerule send_command_feedback false");
            world.getServer().runCommand("effect give @a resistance infinite 4 true");
            world.getServer().runCommand("give @a spellbeasts:runesilver_sword");
            portal();
            arena();
            altar();
            founder();
            home();
            System.out.println("WAY done");
        }
    }

    private void portal() {
        world.getServer().runCommand("tp @p ~ ~ ~ 0 0");
        say("portal open");
        BlockPos hole = find(GateModule.PORTAL, 8, 6);
        goTo(Vec3.atBottomCenterOf(hole).add(0, 1.5, 0));
        waitFor("through the portal into the Bookwild", player -> isIn(player, BookwildModule.DIMENSION));
        picture("1_other_end");
    }

    private void arena() {
        say("bookwild arena");
        waitFor("a shapeshifter in the arena", player -> nearest(player).isPresent());
        picture("2_arena");
        onServer(player -> nearest(player).ifPresent(one -> player.teleportTo(one.getX() + 4, one.getY(), one.getZ())));
        beatShapes("the shapeshifter beaten");
        waitFor("its piece in the pocket", player -> {
            player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(40), item -> item.getItem().is(Lands.PIECES)).stream().findFirst()
                .ifPresent(item -> player.teleportTo(item.getX(), item.getY(), item.getZ()));
            return player.getInventory().contains(stack -> stack.is(Lands.PIECES));
        });
    }

    private void altar() {
        // Five more arenas would be five times the same.
        say("altar pieces");
        say("altar");
        context.waitTicks(60);
        List<BlockPos> stands = all(GateModule.ALTAR_STAND);
        check("six stands around the altar", stands.size() == Lands.values().length);
        for (int i = 0; i < stands.size(); i++) {
            BlockPos stand = stands.get(i);
            ItemStack piece = new ItemStack(Lands.values()[i].piece());
            goTo(Vec3.atBottomCenterOf(stand).add(0, 1, 1.5));
            onServer(player -> {
                int slot = player.getInventory().findSlotMatchingItem(piece);
                player.getInventory().setSelectedSlot(0);
                ItemStack before = player.getInventory().getItem(0);
                player.getInventory().setItem(0, player.getInventory().getItem(slot));
                player.getInventory().setItem(slot, before);
                player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(stand), Direction.UP, stand, false));
            });
        }
        context.waitTicks(60);
        picture("3_altar_open");
        BlockPos way = find(GateModule.COLOSSEUM_WAY, 20, 8);
        goTo(Vec3.atBottomCenterOf(way).add(0, 1.5, 0));
        waitFor("through the altar into the colosseum", player -> isIn(player, ColosseumModule.DIMENSION));
    }

    private void founder() {
        waitFor("The Founder waits", player -> nearest(player).isPresent());
        picture("4_colosseum");
        goTo(new Vec3(0.5, 80.5, 6.5));
        beatShapes("The Founder beaten");
        waitFor("runesilver's max potential unlocked", LastLevel::has);
        waitFor("the way back open", player -> player.level().getBlockState(BlockPos.containing(0.5, 80, 0.5)).is(GateModule.COLOSSEUM_WAY) || player.level().getBlockState(BlockPos.containing(0.5, 79, 0.5)).is(GateModule.COLOSSEUM_WAY));
        picture("5_way_back");
    }

    private void home() {
        goTo(new Vec3(0.5, 81, 0.5));
        waitFor("back in the Bookwild", player -> isIn(player, BookwildModule.DIMENSION));
        say("bookwild");
        waitFor("home in the normal world", player -> isIn(player, Level.OVERWORLD));
        picture("6_home");
    }

    /** Kills every shape it takes, and then itself, until nothing is left. */
    private void beatShapes(String what) {
        waitFor(what, player -> {
            Optional<Shapeshifter> one = nearest(player);
            one.ifPresent(shapeshifter -> {
                BeastEntity shape = shapeshifter.shape();
                BeastEntity victim = shape != null ? shape : shapeshifter;
                if (shape == null && !shapeshifter.isOpen() && !shapeshifter.isAlive()) {
                    return;
                }
                victim.hurtServer(player.level(), player.damageSources().playerAttack(player), shape != null ? 10000 : 60);
            });
            return one.isEmpty();
        });
    }

    private static Optional<Shapeshifter> nearest(ServerPlayer player) {
        return player.level().getEntitiesOfClass(Shapeshifter.class, player.getBoundingBox().inflate(120), Shapeshifter::isAlive).stream()
            .min(Comparator.comparingDouble(player::distanceToSqr));
    }

    private static boolean isIn(ServerPlayer player, ResourceKey<Level> dimension) {
        return player.level().dimension() == dimension;
    }

    private BlockPos find(Block block, int wide, int high) {
        return around(block, wide, high).stream().findFirst().orElseThrow(() -> new AssertionError("WAY no " + block + " near"));
    }

    private List<BlockPos> all(Block block) {
        return around(block, 24, 8);
    }

    private List<BlockPos> around(Block block, int wide, int high) {
        return world.getServer().computeOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            BlockPos at = player.blockPosition();
            return BlockPos.betweenClosedStream(at.offset(-wide, -high, -wide), at.offset(wide, high, wide)).filter(pos -> player.level().getBlockState(pos).is(block))
                .map(BlockPos::immutable).sorted(Comparator.comparingDouble(at::distSqr)).toList();
        });
    }

    private void waitFor(String what, Predicate<ServerPlayer> isTrue) {
        for (int i = 0; i < PATIENCE; i++) {
            if (world.getServer().computeOnServer(server -> isTrue.test(server.getPlayerList().getPlayers().getFirst()))) {
                System.out.println("WAY ok: " + what);
                return;
            }
            context.waitTicks(10);
        }
        onServer(player -> System.out.println("WAY at " + player.position() + " in " + player.level().dimension() + " near " + nearest(player)));
        throw new AssertionError("WAY failed: " + what);
    }

    private static void check(String what, boolean isTrue) {
        if (!isTrue) {
            throw new AssertionError("WAY failed: " + what);
        }
        System.out.println("WAY ok: " + what);
    }

    private void say(String command) {
        world.getServer().runCommand("execute as @p at @s run spellbeasts " + command);
        context.waitTicks(20);
    }

    private void goTo(Vec3 place) {
        onServer(player -> player.teleportTo(place.x, place.y, place.z));
        context.waitTicks(10);
    }

    private void onServer(Consumer<ServerPlayer> what) {
        world.getServer().runOnServer(server -> what.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void picture(String name) {
        context.waitTicks(30);
        BookwildPictures.shoot(context, world, String.format(Locale.ROOT, "way_%s", name));
    }
}
