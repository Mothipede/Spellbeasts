package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.bloatleech.BloatLeechModule;
import dev.spellbeasts.beast.bonevulture.BoneVultureModule;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import dev.spellbeasts.beast.gonecat.GoneCatModule;
import dev.spellbeasts.beast.graverat.GraveRatModule;
import dev.spellbeasts.beast.grudgegoat.GrudgeGoatModule;
import dev.spellbeasts.beast.hornsnail.HornSnailModule;
import dev.spellbeasts.beast.lureangler.LureAnglerModule;
import dev.spellbeasts.beast.paleadder.PaleAdderModule;
import java.util.List;
import java.util.Set;
import java.util.stream.StreamSupport;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The curse beasts where they roam: those of the land and those of the caves. Only with "-Pbeast=curse_beasts". */
public class CurseBeastPictures implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("curse_beasts")) {
            return;
        }
        context.runOnClient(client -> {
            client.options.renderDistance().set(BookwildPictures.RENDER_DISTANCE);
            if (!client.gui.hud.isHidden()) {
                client.gui.hud.toggle();
            }
        });
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(state -> {
            state.setSeed("tryout");
            state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        }).create()) {
            world.getServer().runCommand("gamerule send_command_feedback false");
            shoot(context, world, "black_spires", List.of(GrudgeGoatModule.TYPE, GoneCatModule.TYPE, BoneVultureModule.TYPE));
            shoot(context, world, "golden_plains", List.of(BoneVultureModule.TYPE, PaleAdderModule.TYPE, GluttonHoundModule.TYPE));
            shoot(context, world, "red_forest", List.of(GluttonHoundModule.TYPE, PaleAdderModule.TYPE, GrudgeGoatModule.TYPE));
            shoot(context, world, "white_grove", List.of(GoneCatModule.TYPE, GluttonHoundModule.TYPE, GrudgeGoatModule.TYPE));
            shootAttacks(context, world);
            shootLake(context, world);
            // Or nothing could be seen but eyes.
            world.getServer().runCommand("effect give @a night_vision infinite 0 true");
            shoot(context, world, "caves", List.of(BloatLeechModule.TYPE, GraveRatModule.TYPE, HornSnailModule.TYPE));
            shootDrinkingLeech(context, world);
        }
    }

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, String place, List<BeastType<?>> beasts) {
        world.getServer().runCommand("execute as @a at @s run spellbeasts bookwild " + place);
        context.waitTicks(100);
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            float turn = moveToFlatGround(player);
            for (int i = 0; i < beasts.size(); i++) {
                stand(player, beasts.get(i), place(player, turn, 5.5, (i - (beasts.size() - 1) / 2.0) * 2.8), turn);
            }
        });
        context.waitTicks(30);
        BookwildPictures.shoot(context, world, "curse_beasts_" + place);
        world.getServer().runCommand("execute in spellbeasts:bookwild run kill @e[type=!player]");
    }

    /** An attack to look at: so far from its victim, and so many ticks after it began. */
    private record Scene(BeastType<?> type, String attack, double distance, int... ticks) {
    }

    private static final List<Scene> SCENES = List.of(
            new Scene(GrudgeGoatModule.TYPE, "rear", 3.5, 16, 26), new Scene(GrudgeGoatModule.TYPE, "juggle", 2.2, 14, 32),
            new Scene(PaleAdderModule.TYPE, "spit", 6, 14, 21), new Scene(PaleAdderModule.TYPE, "fangs", 4.5, 19, 31, 35),
            new Scene(BoneVultureModule.TYPE, "bones", 5, 20, 40), new Scene(GoneCatModule.TYPE, "hiss", 3, 14, 36),
            new Scene(BloatLeechModule.TYPE, "burst", 4, 22, 29), new Scene(GraveRatModule.TYPE, "knot", 3, 16, 24),
            new Scene(HornSnailModule.TYPE, "slide", 6, 22, 33),
            new Scene(GluttonHoundModule.TYPE, "inhale", 5, 40), new Scene(GluttonHoundModule.TYPE, "belly_flop", 4, 24),
            new Scene(BoneVultureModule.TYPE, "drop", 4, 23, 33), new Scene(GoneCatModule.TYPE, "pounce", 5, 14, 19),
            new Scene(BloatLeechModule.TYPE, "latch", 4, 15, 19), new Scene(GraveRatModule.TYPE, "gnaw", 6, 20),
            new Scene(HornSnailModule.TYPE, "whirl", 4, 30, 40));

    /** The new attacks from the side, against somebody who just stands there. */
    private static void shootAttacks(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runCommand("execute as @a at @s run spellbeasts bookwild golden_plains");
        context.waitTicks(100);
        float[] turn = {0};
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            turn[0] = moveToFlatGround(player);
            // The high grass would hide the small ones.
            for (BlockPos pos : BlockPos.betweenClosed(player.blockPosition().offset(-12, 0, -12), player.blockPosition().offset(12, 2, 12))) {
                if (player.level().getBlockState(pos).getCollisionShape(player.level(), pos).isEmpty()) {
                    player.level().setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        });
        for (Scene scene : SCENES) {
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                LivingEntity victim = EntityTypes.MANNEQUIN.spawn(player.level(), BlockPos.containing(place(player, turn[0], 5, scene.distance() / 2)), EntitySpawnReason.COMMAND);
                victim.setYRot(turn[0] - 90);
                victim.setYBodyRot(turn[0] - 90);
                victim.setYHeadRot(turn[0] - 90);
                BeastEntity beast = scene.type().entity().spawn(player.level(), BlockPos.containing(place(player, turn[0], 5, -scene.distance() / 2)), EntitySpawnReason.COMMAND);
                beast.setTarget(victim);
                beast.setYRot(turn[0] + 90);
                beast.setYBodyRot(turn[0] + 90);
                beast.setYHeadRot(turn[0] + 90);
                Poses.attack(beast, scene.type().attacks().stream().filter(attack -> attack.name().equals(scene.attack())).findFirst().orElseThrow());
            });
            int waited = 0;
            for (int tick : scene.ticks()) {
                context.waitTicks(tick - waited);
                waited = tick;
                context.takeScreenshot("bookwild_curse_beasts_" + scene.type().id().getPath() + "_" + scene.attack() + "_" + tick);
            }
            // Not killed, or they would lie in the next picture.
            world.getServer().runOnServer(server -> StreamSupport.stream(server.getPlayerList().getPlayers().getFirst().level().getAllEntities().spliterator(), false)
                    .filter(entity -> !(entity instanceof ServerPlayer)).toList().forEach(Entity::discard));
            context.waitTicks(20);
        }
    }

    /** One angler calls the others, and the picture is taken from above the lake, where nothing gives them away. */
    private static void shootLake(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runCommand("execute as @a at @s run spellbeasts bookwild black_lakes");
        context.waitTicks(100);
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            ServerLevel level = player.level();
            BlockPos lake = BlockPos.betweenClosedStream(player.blockPosition().offset(-48, -6, -48), player.blockPosition().offset(48, 2, 48))
                .map(BlockPos::immutable).filter(pos -> level.getBlockState(pos.above()).isAir()
                && BlockPos.betweenClosedStream(pos.offset(-4, -2, -4), pos.offset(4, 0, 4)).allMatch(around -> !level.getFluidState(around).isEmpty())).findFirst().orElseThrow();
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(level, lake.getX() + 0.5, lake.getY() + 2, lake.getZ() - 5.5, Set.of(), 0, 14, true);
            LureAnglerModule.TYPE.entity().spawn(level, lake.below(), EntitySpawnReason.NATURAL);
        });
        context.waitTicks(60);
        BookwildPictures.shoot(context, world, "curse_beasts_black_lakes");
        // Now from inside the oil, with one right in front of the face and two more a little farther away.
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            ServerLevel level = player.level();
            List<? extends LivingEntity> anglers = level.getEntities(LureAnglerModule.TYPE.entity(), Entity::isAlive);
            LivingEntity first = anglers.getFirst();
            player.teleportTo(level, first.getX(), first.getY() - 1, first.getZ(), Set.of(), 0, 0, true);
            double[][] places = {{0.2, 1.8}, {-1.4, 2.3}, {1.6, 2.6}};
            for (int i = 0; i < places.length; i++) {
                Mob angler = (Mob) anglers.get(i);
                angler.setNoAi(true);
                angler.snapTo(player.getX() + places[i][0], player.getY() + 0.9, player.getZ() + places[i][1], 180, 0);
                angler.setYBodyRot(180);
                angler.setYHeadRot(180);
            }
        });
        // Spectators see right through the oil.
        world.getServer().runCommand("gamemode creative @a");
        context.waitTicks(10);
        context.takeScreenshot("bookwild_curse_beasts_in_the_oil");
        world.getServer().runOnServer(server -> {
            BeastEntity angler = server.getPlayerList().getPlayers().getFirst().level().getEntities(LureAnglerModule.TYPE.entity(), Entity::isAlive).getFirst();
            Poses.attack(angler, LureAnglerModule.TYPE.attacks().stream().filter(attack -> attack.name().equals("stare")).findFirst().orElseThrow());
        });
        context.waitTicks(24);
        context.takeScreenshot("bookwild_curse_beasts_stare");
        world.getServer().runCommand("gamemode spectator @a");
        world.getServer().runCommand("execute in spellbeasts:bookwild run kill @e[type=!player]");
    }

    /** On the back of somebody who stands still in the caves. */
    private static void shootDrinkingLeech(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            float turn = player.getYRot();
            LivingEntity victim = EntityTypes.MANNEQUIN.spawn(player.level(), BlockPos.containing(place(player, turn, 3, 0)), EntitySpawnReason.COMMAND);
            victim.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            victim.setYRot(turn + 60);
            victim.setYBodyRot(turn + 60);
            victim.setYHeadRot(turn + 60);
            BeastEntity leech = BloatLeechModule.TYPE.entity().spawn(player.level(), BlockPos.containing(place(player, turn, 3, -4)), EntitySpawnReason.COMMAND);
            leech.setTarget(victim);
            Poses.attack(leech, BloatLeechModule.TYPE.attacks().getFirst());
        });
        context.waitTicks(50);
        BookwildPictures.shoot(context, world, "curse_beasts_drinking_leech");
        world.getServer().runCommand("execute in spellbeasts:bookwild run kill @e[type=!player]");
    }

    private static Vec3 place(ServerPlayer player, float turn, double ahead, double aside) {
        Vec3 way = Vec3.directionFromRotation(0, turn);
        return player.position().add(way.scale(ahead)).add(-way.z * aside, 0, way.x * aside);
    }

    /** Goes where most of the ground in front is dry, free and as high as underfoot, and looks there. */
    private static float moveToFlatGround(ServerPlayer player) {
        Vec3 start = player.position(), best = start;
        float bestTurn = 0;
        int most = -1;
        for (int x = -32; x <= 32; x += 4) {
            for (int z = -32; z <= 32; z += 4) {
                for (int y = -4; y <= 4; y++) {
                    Vec3 spot = start.add(x, y, z);
                    if (!isFreeGround(player.level(), BlockPos.containing(spot))) {
                        continue;
                    }
                    player.setPos(spot);
                    for (int turn = 0; turn < 360; turn += 30) {
                        int flat = 0;
                        for (int ahead = 1; ahead <= 9; ahead++) {
                            for (int aside = -4; aside <= 4; aside++) {
                                flat += isFreeGround(player.level(), BlockPos.containing(place(player, turn, ahead, aside))) ? 1 : 0;
                            }
                        }
                        if (flat > most) {
                            most = flat;
                            best = spot;
                            bestTurn = turn;
                        }
                    }
                }
            }
        }
        player.teleportTo(player.level(), best.x, best.y, best.z, Set.of(), bestTurn, 8, true);
        return bestTurn;
    }

    private static boolean isFreeGround(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir() && level.getBlockState(pos.above(2)).isAir()
            && level.getBlockState(pos.below()).canOcclude();
    }

    /** On the ground at this spot, still, and turned a little past the player. */
    private static void stand(ServerPlayer player, BeastType<?> type, Vec3 spot, float view) {
        ServerLevel level = player.level();
        BlockPos pos = BlockPos.containing(spot).above(2);
        while (!level.getBlockState(pos.below()).canOcclude() && pos.getY() > player.getY() - 6) {
            pos = pos.below();
        }
        BeastEntity beast = type.entity().spawn(level, pos, EntitySpawnReason.COMMAND);
        float turn = view + 180 + 30;
        beast.setNoAi(true);
        beast.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1000, 4, false, false));
        beast.setYRot(turn);
        beast.setYBodyRot(turn);
        beast.setYHeadRot(turn);
    }
}
