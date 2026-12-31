package dev.spellbeasts.test;

import com.mojang.authlib.GameProfile;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.ExtendedPoses;
import dev.spellbeasts.beast.Hunts;
import dev.spellbeasts.beast.Tracks;
import dev.spellbeasts.beast.emberwolf.Emberwolf;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.quarrymole.QuarrymoleModule;
import dev.spellbeasts.beast.rimehare.Rimehare;
import dev.spellbeasts.beast.riptail.Riptail;
import dev.spellbeasts.config.ExtendedConfig;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.util.Daytime;
import dev.spellbeasts.util.ModStats;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/**
 * Beasts that appear by themselves, the tracks to them, and the command. A test that needs a time of day has an
 * environment for it, because all tests that run together share one clock, and that usually stands still. Where it runs, it
 * starts in the morning, so that a test can wait for something without missing the dusk.
 */
public final class HuntTests {
    /** The first tick of the beasts' night. */
    private static final int DUSK = 12000;
    /** Tracks are renewed every second. */
    private static final int SOON = 25;
    /** Everybody who has stepped on a print, once for each time the event came. */
    private static final List<ServerPlayer> STEPPED_ON_PRINTS = new ArrayList<>();

    static {
        Tracks.PRINT_FOUND.register((hunter, beast) -> STEPPED_ON_PRINTS.add(hunter));
    }

    @GameTest(maxTicks = 1200)
    public void surfaceSpotsAreFreeAndFarEnough(GameTestHelper helper) {
        Field field = new Field(helper, 0, 6);
        ServerPlayer player = field.player(0, 0);
        helper.startSequence().thenWaitUntil(field::assertReady).thenExecute(() -> {
            for (int i = 0; i < 20; i++) {
                BlockPos pos = Hunts.surfaceNear(player, 40, 80);
                helper.assertTrue(pos != null, "No spot on an empty field");
                double distance = Math.sqrt(pos.distToCenterSqr(player.getX(), pos.getY(), player.getZ()));
                helper.assertTrue(distance > 39 && distance < 81, "A spot " + distance + " blocks away");
                helper.assertTrue(helper.getLevel().isEmptyBlock(pos), "Not free");
                helper.assertFalse(helper.getLevel().isEmptyBlock(pos.below()), "Nothing to stand on");
            }
            field.close(player);
        }).thenSucceed();
    }

    /** The clock can be stopped, slowed down and sped up. Every dusk still brings exactly one hunt. */
    @GameTest(environment = "spellbeasts_test:evening", maxTicks = 1200)
    public void oneHuntEachDusk(GameTestHelper helper) {
        Field field = new Field(helper, 1, 6);
        ServerPlayer player = field.player(0, 0);
        double usualRate = ExtendedConfig.get().spawnRate;
        BeastEntity[] neighbour = new BeastEntity[1];
        int[] hunts = new int[1];
        helper.onEachTick(() -> field.beasts().stream().filter(beast -> beast != neighbour[0]).forEach(beast -> {
            hunts[0]++;
            beast.discard();
        }));
        // Checked at the end, so that a failure can't leave the clock or the settings changed for the other tests.
        List<String> found = new ArrayList<>();
        Runnable night = () -> Fixtures.run(player, "time set " + (DUSK - 3));
        field.morning(player);
        GameTestSequence sequence = helper.startSequence().thenIdle(2).thenWaitUntil(() -> {
            field.assertReady();
            helper.assertTrue(helper.getLevel().getGameTime() % 3600 < 3000, "The roll every 3 minutes would get in the way");
        }).thenExecute(() -> {
            // Makes every roll a hunt.
            ExtendedConfig.get().spawnRate = 20;
            Fixtures.run(player, "time pause");
            Fixtures.run(player, "time set " + DUSK);
        }).thenExecuteAfter(10, () -> {
            found.add("standing still " + hunts[0]);
            hunts[0] = 0;
            Fixtures.run(player, "time resume");
            Fixtures.run(player, "time rate 0.1");
            Fixtures.run(player, "time set " + (DUSK - 1));
        }).thenExecuteAfter(30, () -> {
            found.add("slow " + hunts[0]);
            hunts[0] = 0;
            // 300 ticks at once never meet the first tick of the night.
            Fixtures.run(player, "time rate 300");
            Fixtures.run(player, "time set " + (DUSK - 1000));
        }).thenExecuteAfter(10, () -> {
            found.add("fast " + hunts[0]);
            hunts[0] = 0;
            Fixtures.run(player, "time rate 1");
        });
        for (String kind : List.of("one that never leaves", "one in a minecart", "a cave beast", "a wild one")) {
            sequence.thenExecute(() -> {
                neighbour[0] = field.beast(kind.equals("a cave beast") ? QuarrymoleModule.TYPE : EmberwolfModule.TYPE, 9, 0);
                if (kind.equals("one that never leaves")) {
                    neighbour[0].setPersistenceRequired();
                } else if (kind.equals("one in a minecart")) {
                    Entity cart = EntityTypes.MINECART.create(helper.getLevel(), EntitySpawnReason.LOAD);
                    cart.snapTo(neighbour[0].position());
                    helper.getLevel().addFreshEntity(cart);
                    // Forced, as by the command "ride". By itself a beast gets into nothing.
                    neighbour[0].startRiding(cart, true, false);
                }
                night.run();
            }).thenIdle(10).thenExecute(() -> {
                found.add("beside " + kind + " " + hunts[0]);
                hunts[0] = 0;
                neighbour[0].discard();
            });
        }
        sequence.thenExecute(() -> {
            ExtendedConfig.get().spawnRate = usualRate;
            field.close(player);
            helper.assertValueEqual(String.join(", ", found), "standing still 1, slow 1, fast 1, beside one that never leaves 1, "
                    + "beside one in a minecart 1, beside a cave beast 1, beside a wild one 0", "hunts");
        }).thenSucceed();
    }

    /** The whole chain: dusk comes, a beast comes by itself, and whoever walks from print to print finds it. */
    @GameTest(environment = "spellbeasts_test:dusk", maxTicks = 1200)
    public void tracksLeadFromThePlayerToTheBeast(GameTestHelper helper) {
        Field field = new Field(helper, 2, 7);
        ServerPlayer player = field.player(0, 0);
        field.morning(player);
        // Beasts don't attack what can't be hurt, and that would end the tracks.
        player.setPermanentlyInvulnerable(true);
        double usualRate = ExtendedConfig.get().spawnRate;
        BeastEntity[] found = new BeastEntity[1];
        helper.startSequence().thenWaitUntil(field::assertReady).thenExecute(() -> {
            helper.assertTrue(field.beasts().isEmpty(), "A beast by day");
            ExtendedConfig.get().spawnRate = 20;
            Fixtures.run(player, "time set " + (DUSK - 5));
        }).thenIdle(7).thenExecute(() -> {
            ExtendedConfig.get().spawnRate = usualRate;
            found[0] = field.beasts().stream().filter(BeastEntity::holdsPower).findFirst().orElse(null);
            helper.assertTrue(found[0] != null, "No beast came at dusk");
            helper.assertTrue(helper.getLevel().getBiome(found[0].blockPosition()).is(found[0].beastType().biomes()), "The wrong biome");
            double distance = found[0].distanceTo(player);
            helper.assertTrue(distance > 38 && distance < 82, "It came " + distance + " blocks away");
        }).thenWaitUntil(() -> {
            List<ClientboundLevelParticlesPacket> prints = Fixtures.prints(player);
            helper.assertFalse(prints.isEmpty(), "No tracks");
            double start = position(prints.getFirst()).distanceTo(player.position());
            helper.assertTrue(start > 4 && start < 9, "The tracks begin " + start + " blocks away");
            Vec3 way = found[0].position().subtract(player.position()).normalize();
            helper.assertTrue(new Vec3(prints.getFirst().xDist(), 0, prints.getFirst().zDist()).dot(way) > 0.95, "They point elsewhere");
            helper.assertFalse(STEPPED_ON_PRINTS.contains(player), "Not on a print yet");
        }).thenWaitUntil(() -> {
            // Goes to the farthest print in sight, again and again.
            List<ClientboundLevelParticlesPacket> prints = Fixtures.prints(player);
            if (!prints.isEmpty()) {
                player.setPos(position(prints.getLast()));
            }
            helper.assertTrue(player.distanceTo(found[0]) < 4, "The tracks end " + player.distanceTo(found[0]) + " blocks from the beast");
        }).thenExecute(() -> {
            helper.assertValueEqual(STEPPED_ON_PRINTS.stream().filter(player::equals).count(), 1L, "times the event came");
            found[0].discard();
            field.close(player);
        }).thenSucceed();
    }

    /** Each new player gets an easy beast in each of the first three nights. Without luck: here no other roll ever succeeds. */
    @GameTest(environment = "spellbeasts_test:first_nights", maxTicks = 3000)
    public void firstNightsSurelyBringABeast(GameTestHelper helper) {
        Field field = new Field(helper, 8, 7);
        ServerPlayer player = field.player(0, 0);
        ServerPlayer friend = field.player(4, 0);
        ServerPlayer hunter = field.player(-4, 0);
        field.morning(player);
        hunter.awardStat(ModStats.BEASTS_CAUGHT);
        List.of(player, friend, hunter).forEach(it -> it.setPermanentlyInvulnerable(true));
        double usualRate = ExtendedConfig.get().spawnRate;
        List<String> found = new ArrayList<>();
        GameTestSequence sequence = helper.startSequence().thenWaitUntil(() -> {
            field.assertReady();
            helper.assertTrue(helper.getLevel().getGameTime() % 3600 < 3000, "The roll every 3 minutes would get in the way");
        }).thenExecute(() -> ExtendedConfig.get().spawnRate = 1.0E-9);
        for (int night = 0; night < 4; night++) {
            String time = "time set " + (night * 24000 + DUSK - 3);
            sequence.thenExecute(() -> Fixtures.run(player, time)).thenIdle(10).thenExecute(() -> {
                List<BeastEntity> beasts = field.beasts();
                found.add(beasts.stream().filter(BeastEntity::holdsPower).count() + "");
                beasts.forEach(beast -> helper.assertValueEqual(beast.beastLevel(), 1, "level"));
                // Counted by their leaders, not by their places: the packs of both players may stand side by side.
                List<BeastEntity> wolves = beasts.stream().filter(Emberwolf.class::isInstance).toList();
                helper.assertValueEqual((long) wolves.size(), 2 * wolves.stream().filter(BeastEntity::holdsPower).count(), "Emberwolves, two for each leader");
            });
            if (night == 0) {
                sequence.thenIdle(1260).thenExecute(() -> assertCalled(helper, player, field.beasts()));
            }
            sequence.thenExecute(() -> field.beasts().forEach(BeastEntity::discard));
        }
        sequence.thenExecute(() -> {
            ExtendedConfig.get().spawnRate = usualRate;
            field.close(player, friend, hunter);
            helper.assertValueEqual(String.join(" ", found), "2 2 2 0", "beasts for two new players and a hunter, each night");
        }).thenSucceed();
    }

    /** A minute after it came, a first beast is heard twice, from its direction. */
    private static void assertCalled(GameTestHelper helper, ServerPlayer player, List<BeastEntity> beasts) {
        // Nothing else is this loud. The beasts are too far away to be heard by themselves.
        List<ClientboundSoundPacket> calls = Fixtures.take(player, ClientboundSoundPacket.class).stream()
                .filter(sound -> sound.getVolume() == 2).toList();
        helper.assertValueEqual(calls.size(), 2, "calls");
        for (ClientboundSoundPacket call : calls) {
            Vec3 from = new Vec3(call.getX(), call.getY(), call.getZ()).subtract(player.getEyePosition());
            helper.assertTrue(from.length() < 13, "Too far away to hear");
            helper.assertTrue(beasts.stream().anyMatch(beast -> beast.position().subtract(player.position()).normalize()
                    .dot(from.normalize()) > 0.9), "It came from nowhere");
        }
    }

    /** A beast that can't come down is no hunt. */
    @GameTest(maxTicks = 1200)
    public void beastsDontAppearOnPillars(GameTestHelper helper) {
        Field field = new Field(helper, 9, 6);
        ServerPlayer player = field.player(0, 0);
        helper.startSequence().thenWaitUntil(field::assertReady).thenExecute(() -> {
            for (int x = 0; x < 88; x += 2) {
                for (int z = -88; z < 88; z += 2) {
                    helper.getLevel().setBlockAndUpdate(field.at(x, z).above(5), Blocks.STONE.defaultBlockState());
                }
            }
            for (int i = 0; i < 60; i++) {
                BlockPos pos = Hunts.surfaceNear(player, 40, 80);
                helper.assertTrue(pos != null, "No spot, though half of the field is free");
                helper.assertValueEqual(pos.getY(), field.at(0, 0).getY(), "height");
            }
            field.close(player);
        }).thenSucceed();
    }

    @GameTest(environment = "spellbeasts_test:night", maxTicks = 1200)
    public void nobodyFindsABeastBesideThem(GameTestHelper helper) {
        Field field = new Field(helper, 3, 6);
        ServerPlayer player = field.player(0, 0);
        ServerPlayer other = field.player(60, 0);
        helper.startSequence().thenWaitUntil(field::assertReady).thenExecute(() -> {
            for (BeastEntity beast : field.hunts(player, 30)) {
                helper.assertTrue(beast.distanceTo(other) > 38, "Only " + beast.distanceTo(other) + " blocks from somebody else");
            }
            field.close(player, other);
        }).thenSucceed();
    }

    @GameTest(environment = "spellbeasts_test:night", maxTicks = 1200)
    public void beastsStayOutOfTheLight(GameTestHelper helper) {
        Field field = new Field(helper, 4, 6);
        ServerPlayer player = field.player(0, 0);
        helper.startSequence().thenWaitUntil(field::assertReady).thenExecute(() -> {
            // Lights half of the plains.
            for (int x = 0; x <= 88; x += 8) {
                for (int z = -88; z <= -4; z += 8) {
                    helper.getLevel().setBlockAndUpdate(field.at(x, z), Blocks.LIGHT.defaultBlockState());
                }
            }
        }).thenWaitUntil(() -> {
            // Light is worked out in the background, chunk by chunk.
            for (int x = 0; x <= 88; x += 8) {
                for (int z = -84; z < -8; z += 8) {
                    helper.assertTrue(helper.getLevel().getBrightness(LightLayer.BLOCK, field.at(x, z)) > 7, "Still dark");
                }
            }
        }).thenExecute(() -> {
            for (BeastEntity beast : field.hunts(player, 30)) {
                int light = helper.getLevel().getBrightness(LightLayer.BLOCK, beast.blockPosition());
                helper.assertTrue(light <= 7, "It came in light " + light);
            }
            field.close(player);
        }).thenSucceed();
    }

    /** A player under a high roof counts as in a cave. The shade of trees outside is still no place for a cave beast. */
    @GameTest(maxTicks = 1200)
    public void caveBeastsDontComeUnderTrees(GameTestHelper helper) {
        Field field = new Field(helper, 5, 4);
        ServerPlayer player = field.player(0, 0);
        ServerLevel level = helper.getLevel();
        helper.startSequence().thenWaitUntil(field::assertReady).thenExecute(() -> {
            BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            BlockPos.betweenClosed(field.at(-42, -42).above(4), field.at(42, 42).above(4)).forEach(pos -> level.setBlockAndUpdate(pos, leaves));
            BlockPos.betweenClosed(field.at(-3, -3).above(12), field.at(3, 3).above(12))
                    .forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
            // Brings the Quarrymole.
            for (int i = 0; i < 24; i++) {
                PlayerBlockBreakEvents.AFTER.invoker().afterBlockBreak(level, player, field.at(0, 0), Blocks.STONE.defaultBlockState(), null);
            }
        }).thenIdle(20).thenWaitUntil(() -> Fixtures.assertInTime(helper, !level.canSeeSky(field.at(30, 0)), "There should be shade")).thenExecute(() -> {
            for (int i = 0; i < 10; i++) {
                BeastEntity beast = Hunts.start(player);
                helper.assertTrue(beast == null, "It came out under the trees");
            }
            field.close(player);
        }).thenSucceed();
    }

    @GameTest(environment = "spellbeasts_test:night", maxTicks = 1200)
    public void theRimehareComesToSnowyLandAtNight(GameTestHelper helper) {
        Field field = new Field(helper, 11, 6);
        field.fill(Biomes.SNOWY_PLAINS, -96);
        ServerPlayer player = field.player(0, 0);
        helper.startSequence().thenWaitUntil(field::assertReady).thenExecute(() -> {
            // The Emberwolf lives here too, so not every one is a hare.
            helper.assertTrue(field.hunts(player, 40).stream().anyMatch(Rimehare.class::isInstance), "No Rimehare in 40 hunts");
            field.close(player);
        }).thenSucceed();
    }

    /** On the water itself, where nothing else comes. */
    @GameTest(environment = "spellbeasts_test:night", maxTicks = 1200)
    public void theRiptailComesToOpenWaterAtNight(GameTestHelper helper) {
        Field field = new Field(helper, 13, 6);
        field.fill(Biomes.OCEAN, -96);
        ServerPlayer player = field.player(0, 0);
        helper.startSequence().thenWaitUntil(field::assertReady).thenExecute(() ->
            BlockPos.betweenClosed(field.at(-90, -90).below(), field.at(90, 90).below())
                    .forEach(pos -> helper.getLevel().setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS))
        ).thenExecuteAfter(5, () -> {
            for (BeastEntity beast : field.hunts(player, 20)) {
                helper.assertTrue(beast instanceof Riptail, "Something that can't swim came");
                helper.assertValueEqual(beast.blockPosition().getY(), field.at(0, 0).getY(), "height");
            }
            field.close(player);
        }).thenSucceed();
    }

    /** In the morning, and though it isn't a beast of the caves. */
    @GameTest(maxTicks = 1200)
    public void theRimehareComesToIceCavesByDay(GameTestHelper helper) {
        Field field = new Field(helper, 12, 4);
        field.fill(Biomes.ICE_CAVES, -64);
        ServerPlayer player = field.player(0, 0);
        helper.startSequence().thenWaitUntil(field::assertReady).thenExecute(() ->
            BlockPos.betweenClosed(field.at(-45, -45).above(12), field.at(45, 45).above(12))
                    .forEach(pos -> helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()))
        ).thenExecuteAfter(20, () -> {
            helper.assertTrue(field.hunts(player, 10).stream().allMatch(Rimehare.class::isInstance), "Something else came");
            field.close(player);
        }).thenSucceed();
    }

    @GameTest(maxTicks = 1200)
    public void tracksLieOnTopOfWhatIsThere(GameTestHelper helper) {
        Field field = new Field(helper, 6, 2);
        ServerPlayer player = field.player(0, 0);
        ServerLevel level = helper.getLevel();
        // Side by side on the way, each four blocks long.
        List<BlockState> covers = List.of(Blocks.SNOW.defaultBlockState(), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3),
                Blocks.MOSS_CARPET.defaultBlockState(), Blocks.STONE_SLAB.defaultBlockState());
        List<Double> heights = List.of(0.125, 0.375, 0.0625, 0.5);
        helper.startSequence().thenWaitUntil(field::assertReady).thenExecute(() -> {
            for (int x = 8; x < 24; x++) {
                for (int z = -1; z <= 1; z++) {
                    level.setBlockAndUpdate(field.at(x, z), covers.get(x / 4 - 2));
                }
            }
            BeastEntity beast = field.beast(26, 0);
            beast.setPersistenceRequired();
            ExtendedPoses.tracks(beast, player);
        }).thenExecuteAfter(SOON, () -> {
            List<ClientboundLevelParticlesPacket> prints = Fixtures.prints(player);
            boolean[] seen = new boolean[covers.size()];
            for (ClientboundLevelParticlesPacket print : prints) {
                int cover = ((int) Math.floor(print.x()) - field.at(0, 0).getX()) / 4 - 2;
                // The first prints lie before the covers, the last ones behind them.
                if (cover >= 0 && cover < covers.size()) {
                    seen[cover] = true;
                    double height = print.y() - field.at(0, 0).getY();
                    helper.assertTrue(Math.abs(height - heights.get(cover) - 0.02) < 0.001, "A print " + height + " high on " + covers.get(cover));
                }
                helper.assertTrue(print.overrideLimiter(), "The Particles setting would hide it");
            }
            helper.assertTrue(seen[0] && seen[1] && seen[2] && seen[3], "No print on one of them");
            field.close(player);
        }).thenSucceed();
    }

    /** Nothing that happens to the hunter or the beast ends the tracks for good, as long as both are there. */
    @GameTest(maxTicks = 1200)
    public void tracksComeBack(GameTestHelper helper) {
        Field field = new Field(helper, 7, 5);
        GameProfile profile = new GameProfile(UUID.randomUUID(), "hunter");
        ServerLevel level = helper.getLevel();
        ServerPlayer first = Fixtures.player(level, field.middle(0, 0), profile);
        ServerPlayer friend = field.player(0, 20);
        BeastEntity[] beast = {field.beast(20, 0)};
        ServerPlayer[] second = new ServerPlayer[1];
        helper.startSequence().thenWaitUntil(field::assertReady).thenExecute(() -> {
            beast[0].setPersistenceRequired();
            ExtendedPoses.tracks(beast[0], first);
        }).thenExecuteAfter(SOON, () -> {
            helper.assertFalse(Fixtures.prints(first).isEmpty(), "No tracks to begin with");
            helper.assertFalse(Fixtures.prints(friend).isEmpty(), "Whoever is with the hunter should see them too");
            beast[0].setTarget(friend);
        }).thenExecuteAfter(SOON, () -> Fixtures.prints(first)).thenExecuteAfter(SOON, () -> {
            helper.assertTrue(Fixtures.prints(first).isEmpty(), "Tracks to a beast that is fighting");
            beast[0].setTarget(null);
        }).thenExecuteAfter(SOON, () -> {
            helper.assertFalse(Fixtures.prints(first).isEmpty(), "None after it had a target");
            level.getServer().getPlayerList().respawn(first, false, Entity.RemovalReason.KILLED).setPos(field.middle(0, 0));
            Fixtures.prints(first);
        }).thenExecuteAfter(SOON, () -> {
            // The new player object still has the old connection.
            helper.assertFalse(Fixtures.prints(first).isEmpty(), "None after a death");
            Fixtures.leave(level.getServer().getPlayerList().getPlayer(profile.id()));
            second[0] = Fixtures.player(level, field.middle(0, 0), profile);
        }).thenExecuteAfter(SOON, () -> {
            helper.assertFalse(Fixtures.prints(second[0]).isEmpty(), "None after a new login");
            second[0].setPos(field.middle(-40, 0));
            Fixtures.prints(second[0]);
        }).thenExecuteAfter(SOON, () -> {
            helper.assertFalse(Fixtures.prints(second[0]).isEmpty(), "None after a walk out of sight");
            // What happens to it when its chunk is unloaded and loaded again.
            TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            beast[0].saveWithoutId(saved);
            beast[0].discard();
            beast[0] = EmberwolfModule.TYPE.entity().create(level, EntitySpawnReason.LOAD);
            beast[0].load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved.buildResult()));
            level.addFreshEntity(beast[0]);
            Fixtures.prints(second[0]);
        }).thenExecuteAfter(SOON, () -> {
            helper.assertFalse(Fixtures.prints(second[0]).isEmpty(), "None after the beast was loaded again");
            field.close(second[0], friend);
        }).thenSucceed();
    }

    /** The leader dies to a cold weapon, another wolf takes its place, and the tracks go on to that one. */
    @GameTest(maxTicks = 1200)
    public void tracksLeadToTheHeir(GameTestHelper helper) {
        Field field = new Field(helper, 10, 5);
        ServerPlayer player = field.player(0, 0);
        player.setPermanentlyInvulnerable(true);
        BeastEntity[] leader = new BeastEntity[1];
        helper.startSequence().thenWaitUntil(field::assertReady).thenExecute(() -> {
            leader[0] = EmberwolfModule.TYPE.entity().spawn(helper.getLevel(), field.at(20, 0), EntitySpawnReason.NATURAL);
            ExtendedPoses.tracks(leader[0], player);
        }).thenIdle(5).thenExecute(() -> Fixtures.kill(player, leader[0])).thenExecuteAfter(SOON, () -> {
            // Those still under way when it died.
            Fixtures.prints(player);
            // Whoever was hit runs at the player, and then there are none.
            field.beasts().forEach(beast -> beast.setTarget(null));
        }).thenExecuteAfter(SOON, () -> {
            helper.assertTrue(field.beasts().stream().anyMatch(beast -> beast != leader[0] && beast.holdsPower()), "No heir");
            helper.assertFalse(Fixtures.prints(player).isEmpty(), "The tracks ended with the old leader");
            field.close(player);
        }).thenSucceed();
    }

    private static Vec3 position(ClientboundLevelParticlesPacket print) {
        return new Vec3(print.x(), print.y(), print.z());
    }

    /**
     * A flat piece of the test world for one test alone, because hunts need more room than a test normally has. Plains to
     * the east and desert to the west, with different beasts.
     */
    static final class Field {
        private final GameTestHelper helper;
        private final ServerLevel level;
        private final BlockPos middle;
        private final int chunks;

        /** @param chunks how far it reaches in each direction */
        Field(GameTestHelper helper, int number, int chunks) {
            this.helper = helper;
            this.level = helper.getLevel();
            this.chunks = chunks;
            // The test world stays for the next run, but each run has its tests elsewhere, so nobody has been here before. The
            // ground ends at 3.
            ChunkPos chunk = ChunkPos.containing(helper.absolutePos(BlockPos.ZERO));
            middle = new BlockPos(chunk.getMinBlockX() + number * 512, 4, chunk.getMinBlockZ() + 2048);
            // A chunk only comes to life once those around it are there. Waiting for them could take longer than the test may.
            for (int x = -chunks - 2; x < chunks + 2; x++) {
                for (int z = -chunks - 2; z < chunks + 2; z++) {
                    level.getChunk((middle.getX() >> 4) + x, (middle.getZ() >> 4) + z);
                }
            }
            force(true);
            fill(Biomes.PLAINS, 0);
        }

        /** Makes this the biome from here to the eastern edge. */
        private void fill(ResourceKey<Biome> key, int fromX) {
            Holder<Biome> biome = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key);
            for (int x = fromX; x < chunks * 16; x += 16) {
                for (int z = -chunks * 16; z < chunks * 16; z += 16) {
                    FillBiomeCommand.fill(level, middle.offset(x, -4, z), middle.offset(x + 15, 12, z + 15), biome);
                }
            }
        }

        private void force(boolean loaded) {
            for (int x = -chunks; x < chunks; x++) {
                for (int z = -chunks; z < chunks; z++) {
                    level.setChunkForced((middle.getX() >> 4) + x, (middle.getZ() >> 4) + z, loaded);
                }
            }
        }

        /** Chunks take a moment until something can live in them. The rain of the test before stops slowly, and Emberwolves stay away from it. */
        void assertReady() {
            helper.assertFalse(level.isRaining(), "Still raining");
            int edge = chunks * 16 - 1;
            // Every chunk, because a hunt looks for its spot only once.
            boolean isLoaded = ChunkPos.rangeClosed(ChunkPos.containing(at(-edge, -edge)), ChunkPos.containing(at(edge, edge)))
                    .allMatch(chunk -> level.isPositionEntityTicking(chunk.getWorldPosition()));
            Fixtures.assertInTime(helper, isLoaded, "Not loaded yet");
        }

        /** The clock may have run on into the night while the land of the test was loaded. The hunts have to see a day before the dusk. */
        void morning(ServerPlayer player) {
            Fixtures.run(player, "time set 1000");
        }

        /** The block on the ground, this far from the middle. */
        BlockPos at(int x, int z) {
            return middle.offset(x, 0, z);
        }

        Vec3 middle(int x, int z) {
            return Vec3.atBottomCenterOf(at(x, z));
        }

        ServerPlayer player(int x, int z) {
            return Fixtures.player(level, middle(x, z), new GameProfile(UUID.randomUUID(), "tester"));
        }

        /** An Emberwolf that stands still. */
        private BeastEntity beast(int x, int z) {
            return beast(EmberwolfModule.TYPE, x, z);
        }

        private BeastEntity beast(BeastType<?> type, int x, int z) {
            BeastEntity beast = type.entity().create(level, EntitySpawnReason.LOAD);
            beast.setNoAi(true);
            beast.setBeastLevel(3);
            beast.snapTo(middle(x, z));
            level.addFreshEntity(beast);
            return beast;
        }

        List<BeastEntity> beasts() {
            return level.getEntitiesOfClass(BeastEntity.class, new AABB(middle).inflate(chunks * 16));
        }

        /** Starts many hunts for this player. The beasts are already gone again; it is only about where they came. */
        private List<BeastEntity> hunts(ServerPlayer player, int count) {
            return Stream.generate(() -> Hunts.start(player)).limit(count).peek(beast -> {
                helper.assertTrue(beast != null, "No beast came");
                beast.discard();
            }).toList();
        }

        /** Lets go of its players and chunks. */
        void close(ServerPlayer... players) {
            beasts().forEach(BeastEntity::discard);
            for (ServerPlayer player : players) {
                Fixtures.leave(player);
            }
            force(false);
        }
    }

    /** Only the pale garden, which has its own fright, and the oceans have none. */
    @GameTest
    public void everyLandHasABeast(GameTestHelper helper) {
        helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(BiomeTags.IS_OVERWORLD).forEach(biome -> {
            boolean lived = BeastTypes.all().stream()
                    .anyMatch(type -> BeastTraits.of(type).spawns() != null && !BeastTraits.of(type).underground() && biome.is(type.biomes()));
            boolean land = !biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_CAVE) && !biome.is(Biomes.PALE_GARDEN);
            helper.assertTrue(lived || !land, "No beast lives in " + biome.getRegisteredName());
        });
        helper.succeed();
    }

    @GameTest
    public void timesOfDay(GameTestHelper helper) {
        long now = helper.getLevel().getDefaultClockTime() % 24000;
        helper.assertTrue(Daytime.isBetween(helper.getLevel(), (int) now, (int) now + 1), "Now is now");
        helper.assertFalse(Daytime.isBetween(helper.getLevel(), (int) now + 1, (int) now), "All day but now");
        helper.succeed();
    }

    @GameTest
    public void commandIsOnlyForOperators(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.level().getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack(), "spellbeasts give emberwolf");
        helper.assertValueEqual(player.getInventory().countItem(ExtendedItems.BEAST_BOOK), 0, "books");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void commandSummonsHeatsAndGives(GameTestHelper helper) {
        Fixtures.floor(helper);
        // At the edge, because the beast comes six blocks ahead, and outside the test the world may not be loaded.
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, -3));
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD);
        Fixtures.run(player, "spellbeasts heat");
        helper.assertTrue(BeastItems.isHot(player.getMainHandItem(), helper.getLevel()), "heat");
        Fixtures.run(player, "spellbeasts give emberwolf 4");
        helper.assertValueEqual(BeastItems.beasts(sword).getFirst().level(), 4, "level in the sword");
        player.getInventory().setItem(player.getInventory().getSelectedSlot(), ItemStack.EMPTY);
        Fixtures.run(player, "spellbeasts give emberwolf");
        helper.assertValueEqual(player.getInventory().countItem(ExtendedItems.BEAST_BOOK), 1, "books");
        Fixtures.run(player, "spellbeasts summon emberwolf 5");
        BeastEntity beast = helper.getLevel().getEntitiesOfClass(BeastEntity.class, player.getBoundingBox().inflate(9)).getFirst();
        helper.assertValueEqual(beast.beastLevel(), 5, "level of the summoned beast");
        beast.discard();
        Fixtures.run(player, "spellbeasts kit");
        helper.assertValueEqual(player.getInventory().countItem(Items.CAMPFIRE), 4, "campfires");
        Fixtures.leave(player);
        helper.succeed();
    }
}
