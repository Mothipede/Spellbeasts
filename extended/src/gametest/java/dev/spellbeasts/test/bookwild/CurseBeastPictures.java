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
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
            shoot(context, world, "black_spires", List.of(GrudgeGoatModule.TYPE, GoneCatModule.TYPE));
            shoot(context, world, "golden_plains", List.of(BoneVultureModule.TYPE, PaleAdderModule.TYPE));
            shoot(context, world, "red_forest", List.of(GluttonHoundModule.TYPE, PaleAdderModule.TYPE));
            shoot(context, world, "white_grove", List.of(GoneCatModule.TYPE, GluttonHoundModule.TYPE));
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

    /** One angler calls the others, and the picture is taken from above the lake. */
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
