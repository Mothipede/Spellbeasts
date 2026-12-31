package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.bonevulture.BoneVultureModule;
import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import dev.spellbeasts.beast.gonecat.GoneCatModule;
import dev.spellbeasts.beast.grudgegoat.GrudgeGoatModule;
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
            shoot(context, world, "black_spires", List.of(GrudgeGoatModule.TYPE, BoneVultureModule.TYPE));
            shoot(context, world, "golden_plains", List.of(GluttonHoundModule.TYPE, BoneVultureModule.TYPE));
            shoot(context, world, "red_forest", List.of(PaleAdderModule.TYPE, GrudgeGoatModule.TYPE));
            // Or nothing could be seen but eyes.
            world.getServer().runCommand("effect give @a night_vision infinite 0 true");
            shoot(context, world, "caves", List.of(ClingerModule.TYPE, PaleAdderModule.TYPE, GoneCatModule.TYPE));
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
