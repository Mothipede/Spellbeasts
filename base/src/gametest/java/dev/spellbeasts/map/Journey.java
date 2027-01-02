package dev.spellbeasts.map;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.binder.Binder;
import dev.spellbeasts.lair.Lairs;
import dev.spellbeasts.rune.RuneItems;
import dev.spellbeasts.rune.Runes;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.test.Gallery;
import java.util.List;
import java.util.Objects;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The whole way of a player in an ordinary new world, with one step leading to the next: camp, fragments, rune, map, trail, lair,
 * enchantment, and all of it still there after the world was closed. Every fight is a single blow, because the fights have their own
 * tests. {@code -Pbeast=journey}, or {@code -Pbeast=journey:far} for how far away everything is from where one starts. The log has
 * the numbers, in lines with JOURNEY.
 */
public final class Journey implements FabricClientGameTest {
    private static final List<String> SEEDS = List.of("moth", "beasts", "runes");

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Gallery.isAskedFor("journey")) {
            return;
        }
        if (System.getProperty("spellbeasts.beast", "").endsWith(":far")) {
            for (String seed : SEEDS) {
                try (TestSingleplayerContext world = world(context, seed)) {
                    measure(context, world.getServer(), seed);
                }
            }
            return;
        }
        TestWorldSave save;
        BlockPos lair;
        try (TestSingleplayerContext world = world(context, SEEDS.getFirst())) {
            lair = play(context, world.getServer());
            save = world.getWorldSave();
        }
        try (TestSingleplayerContext again = save.open()) {
            again.getConnection().waitForChunksDownload();
            context.waitTicks(60);
            again.getServer().runOnServer(server -> {
                ServerPlayer player = player(server);
                check(Lairs.isBeaten(player.level(), Objects.requireNonNull(Lairs.at(player.level(), lair))), "The lair is still beaten after a restart");
                check(beasts(player).isEmpty(), "No beast has moved in again");
                check(Runes.uses(player.getInventory().getItem(0)) == 2, "The rune still has two wins");
                check(player.getInventory().getItem(0).isEnchanted(), "The sword is still enchanted");
            });
        }
        Spellbeasts.LOGGER.info("JOURNEY done");
    }

    private static TestSingleplayerContext world(ClientGameTestContext context, String seed) {
        long before = System.nanoTime();
        TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> settings.setSeed(seed)).create();
        Spellbeasts.LOGGER.info("JOURNEY {}: a new world took {} ms", seed, (System.nanoTime() - before) / 1_000_000);
        return world;
    }

    /** How far it is from the first step into the world to each kind of lair, to a camp and to the hold, and how long looking for it takes. */
    private static void measure(ClientGameTestContext context, TestServerContext world, String seed) {
        for (BeastGroup group : BeastGroup.values()) {
            BlockPos from = world.computeOnServer(server -> {
                BlockPos at = player(server).blockPosition();
                return group == BeastGroup.NETHER ? new BlockPos(at.getX() / 8, 64, at.getZ() / 8) : at;
            });
            LairSearch search = world.computeOnServer(server -> {
                ServerLevel level = server.getLevel(group == BeastGroup.NETHER ? Level.NETHER : Level.OVERWORLD);
                return new LairSearch(level, from, LairSearch.FARTHEST, level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(group.lairs()), start -> true);
            });
            long begin = System.nanoTime();
            long longest = 0;
            // The land is worked out in the background, so the server has to go on between two steps.
            while (!search.isDone()) {
                longest = Math.max(longest, world.computeOnServer(server -> {
                    long before = System.nanoTime();
                    search.step(3_000_000);
                    return System.nanoTime() - before;
                }));
                context.waitTick();
            }
            StructureStart found = search.nearest();
            Spellbeasts.LOGGER.info("JOURNEY {}: {} {} blocks away, found after {} ms, longest step {} ms", seed, group.getSerializedName(),
                    found == null ? "none" : (int) Math.sqrt(Lairs.entrance(found).distSqr(from)), (System.nanoTime() - begin) / 1_000_000, longest / 1_000_000);
        }
        world.runOnServer(server -> measureOwnSearch(server, seed));
    }

    private static void measureOwnSearch(MinecraftServer server, String seed) {
        for (String name : List.of("binder_camp", "keymaster_hold")) {
            long before = System.nanoTime();
            BlockPos at = locate(server.overworld(), name, player(server).blockPosition());
            Spellbeasts.LOGGER.info("JOURNEY {}: {} {} blocks away, the game's own search took {} ms", seed, name,
                    at == null ? "none" : (int) Math.sqrt(at.distSqr(player(server).blockPosition())), (System.nanoTime() - before) / 1_000_000);
        }
    }

    private static BlockPos play(ClientGameTestContext context, TestServerContext server) {
        // The camp. Nobody there may do anything as long as nobody is hit.
        server.runCommand("gamemode survival @a");
        server.runOnServer(running -> {
            ServerPlayer player = player(running);
            player.setPermanentlyInvulnerable(true);
            BlockPos camp = Objects.requireNonNull(locate(running.overworld(), "binder_camp", player.blockPosition()), "no camp");
            goTo(player, camp.getX() + 8, camp.getZ() + 8);
        });
        context.waitTicks(200);
        server.runOnServer(running -> {
            ServerPlayer player = player(running);
            List<Binder> people = around(player, Binder.class);
            check(people.size() >= 3, people.size() + " archivists live in the camp");
            check(people.stream().allMatch(one -> one.getTarget() == null), "None of them attacks somebody who only looks around");
            check(Fixtures.has(player, "camp"), "The advancement for the camp");
            people.forEach(one -> one.hurtServer(player.level(), Fixtures.deadlyBlow(player), 10000));
        });
        context.waitTicks(40);
        server.runOnServer(running -> {
            ServerPlayer player = player(running);
            int dropped = around(player, ItemEntity.class).stream().map(ItemEntity::getItem).filter(stack -> stack.is(RuneItems.FRAGMENT)).mapToInt(ItemStack::getCount).sum();
            check(dropped >= RuneStone.NEEDED, dropped + " fragments dropped by a whole camp are enough for a rune");
            player.getInventory().clearContent();
            // One rune from the stone, as a player makes it.
            BlockPos at = player.blockPosition().above(4);
            player.level().setBlockAndUpdate(at, RuneItems.STONE.defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RuneItems.FRAGMENT, RuneStone.NEEDED));
            for (int i = 0; i < RuneStone.NEEDED; i++) {
                use(player, at);
            }
            RuneStone.at = at;
        });
        context.waitTicks(40);
        server.runOnServer(running -> {
            // The rune lies on top of it.
            player(running).teleportTo(RuneStone.at.getX() + 0.5, RuneStone.at.getY() + 1, RuneStone.at.getZ() + 0.5);
        });
        context.waitTicks(20);
        // The rune on a sword, and a map.
        server.runOnServer(running -> {
            ServerPlayer player = player(running);
            ItemStack rune = player.getInventory().getNonEquipmentItems().stream().filter(stack -> stack.is(RuneItems.RUNE)).findFirst().orElse(ItemStack.EMPTY).copy();
            check(!rune.isEmpty(), "The rune stone has given its rune to the player");
            check(Fixtures.has(player, "rune"), "The advancement for the rune");
            player.getInventory().clearContent();
            player.setExperienceLevels(5);
            AnvilMenu anvil = new AnvilMenu(1, player.getInventory(), ContainerLevelAccess.NULL);
            anvil.getSlot(0).set(new ItemStack(Items.DIAMOND_SWORD));
            anvil.getSlot(1).set(rune);
            check(anvil.getSlot(2).mayPickup(player), "Five levels are enough");
            ItemStack sword = anvil.getSlot(2).remove(1);
            anvil.getSlot(2).onTake(player, sword);
            check(player.experienceLevel == 0 && Runes.uses(sword) == 3, "The sword has a rune for five levels");
            player.getInventory().setItem(0, sword);
            player.getInventory().setSelectedSlot(1);
        });
        map(context, server);
        BlockPos entrance = server.computeOnServer(running -> {
            LairTarget target = player(running).getInventory().getItem(1).get(MapsModule.TARGET);
            check(target != null, "The map has found a lair");
            goTo(player(running), target.at().getX() - 40, target.at().getZ());
            return target.at();
        });
        context.waitTicks(200);
        server.runOnServer(running -> {
            ServerPlayer player = player(running);
            check(player.getInventory().getItem(1).has(MapsModule.TARGET), "The map is still there 40 blocks from the lair");
            player.teleportTo(entrance.getX() + 0.5, entrance.getY() + 1, entrance.getZ() + 0.5);
        });
        context.waitTicks(100);
        server.runOnServer(running -> {
            ServerPlayer player = player(running);
            check(player.getInventory().getItem(1).is(Items.FILLED_MAP), "At the entrance the map is a normal map of the land");
            check(beasts(player).size() >= 1, "Something lives in the lair");
            Spellbeasts.LOGGER.info("JOURNEY met {}", beasts(player));
            player.getInventory().setSelectedSlot(0);
            // A pack has to be beaten to the last one.
            for (int i = 0; i < 20 && !beasts(player).isEmpty(); i++) {
                beasts(player).getFirst().hurtServer(player.level(), Fixtures.deadlyBlow(player), 10000);
            }
        });
        context.waitTicks(60);
        server.runOnServer(running -> {
            ServerPlayer player = player(running);
            ItemStack sword = player.getInventory().getItem(0);
            check(Lairs.isBeaten(player.level(), Objects.requireNonNull(Lairs.at(player.level(), entrance), "no lair here")), "The lair counts as beaten");
            check(sword.isEnchanted() && Runes.uses(sword) == 2, "The sword is enchanted: " + sword.getEnchantments());
            check(Fixtures.has(player, "beast"), "The advancement for the first beast");
        });
        return entrance;
    }

    /** From a real enchanting table's menu. The plains beasts are the ones that have something for every sword. */
    private static void map(ClientGameTestContext context, TestServerContext server) {
        MapTableMenu menu = server.computeOnServer(running -> {
            ServerPlayer player = player(running);
            MapTableMenu table = new MapTableMenu(2, player.getInventory(), ContainerLevelAccess.create(player.level(), player.blockPosition()), MapStrength.ALL_SHELVES);
            table.getSlot(MapTableMenu.MAP).set(new ItemStack(Items.MAP));
            table.getSlot(MapTableMenu.LAPIS).set(new ItemStack(Items.LAPIS_LAZULI));
            table.getSlot(MapTableMenu.PLACE).set(new ItemStack(BeastGroup.PLAINS.mapItem()));
            return table;
        });
        // The search goes on a little every tick.
        for (int i = 0; i < 1200 && server.computeOnServer(running -> {
            menu.broadcastChanges();
            return menu.isLooking();
        }); i++) {
            context.waitTicks(1);
        }
        server.runOnServer(running -> {
            ServerPlayer player = player(running);
            menu.clicked(MapTableMenu.RESULT, 0, ContainerInput.PICKUP, player);
            ItemStack map = menu.getCarried().copy();
            check(LairMapItem.groupOf(map) == BeastGroup.PLAINS, "The table has made a map: " + map);
            player.getInventory().setItem(1, map);
        });
    }

    private static void use(ServerPlayer player, BlockPos at) {
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
    }

    private static List<BeastEntity> beasts(ServerPlayer player) {
        return around(player, BeastEntity.class);
    }

    private static <T extends net.minecraft.world.entity.Entity> List<T> around(ServerPlayer player, Class<T> kind) {
        return player.level().getEntitiesOfClass(kind, new AABB(player.blockPosition()).inflate(80), one -> one.isAlive());
    }

    private static void goTo(ServerPlayer player, int x, int z) {
        player.level().getChunk(x >> 4, z >> 4);
        player.teleportTo(x + 0.5, player.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 1, z + 0.5);
    }

    private static BlockPos locate(ServerLevel level, String name, BlockPos from) {
        var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, Spellbeasts.id(name)));
        var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(structure), from, 100, false);
        return found == null ? null : found.getFirst();
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private static void check(boolean isRight, String what) {
        Spellbeasts.LOGGER.info("JOURNEY {}: {}", isRight ? "ok" : "WRONG", what);
        if (!isRight) {
            throw new AssertionError(what);
        }
    }

    /** Where the rune is being made. */
    private static final class RuneStone {
        private static final int NEEDED = 4;
        private static BlockPos at;
    }
}
