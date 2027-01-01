package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.bookwild.BookwildModule;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Rune Wilds on an ordinary evening and on a cursed night. "-Pbeast=nights" takes pictures of each land. "-Pbeast=night_film"
 * films how such a night begins, and then how a Clinger comes, ten pictures a second and with a list of the sounds for
 * {@code art/sounds/listen.py film}. "-Pbeast=clinger_film" films a Clinger's fight by day, from the side and then through the
 * player's eyes.
 */
public final class NightPictures implements FabricClientGameTest {
    private static final List<String> LANDS = List.of("black_spires", "red_forest", "white_grove", "golden_plains");
    /** Longer than the sky takes to change its colour. */
    private static final int UNTIL_THE_SKY_HAS_CHANGED = 180;

    /** When the first cursed night begins. */
    private static final int BEGINS = 4 * 24000 + 12000;
    /** So many ticks are filmed before it. */
    private static final int BEFORE = 30;
    private static final int FILM_OF_NIGHTFALL = 240;
    private static final int FILM_OF_A_HUNT = 300;
    private static final int FILM_FROM_THE_SIDE = 260;
    /** So far to each side the stage of the fight is flat. */
    private static final int STAGE = 18;
    /** So far round the start it looks for open land. */
    private static final int FAR = 96;
    private static final int TICKS_A_FRAME = 2;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    /** In the game's own ticks. */
    private long startedAt;
    private int frames;
    /** Where both takes begin. */
    private BlockPos open;

    @Override
    public void runTest(ClientGameTestContext testContext) {
        boolean isFilm = Gallery.isAskedFor("night_film");
        boolean isFight = Gallery.isAskedFor("clinger_film");
        if (!isFilm && !isFight && !Gallery.isAskedFor("nights")) {
            return;
        }
        context = testContext;
        showHud(false);
        try (TestSingleplayerContext created = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(state -> {
            state.setSeed("tryout");
            state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        }).create()) {
            world = created;
            for (String rule : List.of("send_command_feedback", "advance_time", "advance_weather", "spawn_mobs", "mob_drops", "show_advancement_messages")) {
                run("gamerule " + rule + " false");
            }
            world.getConnection().waitForChunksRender();
            if (isFilm) {
                prepareFilm();
                filmNightfall();
                filmHunt();
            } else if (isFight) {
                run("time set 2000");
                prepareFilm();
                clearStage();
                dress();
                filmFromTheSide();
                filmThroughTheirEyes();
            } else {
                run("time set 6000");
                LANDS.forEach(land -> shoot(land, "before"));
                run("time set " + (BEGINS + 2000));
                LANDS.forEach(land -> shoot(land, "cursed"));
            }
        }
    }

    private void run(String command) {
        world.getServer().runCommand(command);
    }

    private void shoot(String land, String name) {
        goTo(land);
        // Towards the sun, over the treetops.
        run("execute as @a at @s run tp @s ~ ~14 ~ 90 6");
        context.waitTicks(UNTIL_THE_SKY_HAS_CHANGED);
        context.takeScreenshot(TestScreenshotOptions.of(land + "_" + name).disableCounterPrefix());
    }

    private void goTo(String land) {
        run("execute as @a run spellbeasts rune_wilds " + land);
        context.waitFor(client -> client.level != null && client.level.dimension() == BookwildModule.DIMENSION, 20 * 90);
        context.waitTicks(40);
        world.getConnection().waitForChunksRender(false, 20 * 60);
    }

    // The film

    private void prepareFilm() {
        context.getInput().resizeWindow(1280, 720);
        goTo("golden_plains");
        run("gamemode survival @a");
        open = world.getServer().computeOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            return openLand(player.level(), player.blockPosition());
        });
        lookWest();
        context.waitTicks(20);
        world.getConnection().waitForChunksRender(false, 1200);
    }

    private void filmNightfall() {
        run("time set " + (BEGINS - BEFORE));
        lookWest();
        run("gamerule advance_time true");
        SoundLog sounds = new SoundLog(context);
        startFilm();
        while (filmed() < FILM_OF_NIGHTFALL) {
            sounds.tick(filmed());
            takeFrame("begins");
        }
        sounds.save(context, "night_begins");
    }

    private void dress() {
        for (String item : List.of("armor.head with diamond_helmet", "armor.chest with diamond_chestplate", "armor.legs with diamond_leggings",
                "armor.feet with diamond_boots", "weapon.mainhand with diamond_sword")) {
            run("item replace entity @a " + item);
        }
    }

    /** Flat ground with nothing on it, so that nothing hides the fight. */
    private void clearStage() {
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.getPlayerList().getPlayers().getFirst().level();
            BlockState ground = level.getBlockState(open.below());
            BlockPos.betweenClosed(open.offset(-STAGE, 0, -STAGE), open.offset(STAGE, 12, STAGE))
                    .forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS));
            BlockPos.betweenClosed(open.offset(-STAGE, -2, -STAGE), open.offset(STAGE, -1, STAGE))
                    .forEach(pos -> level.setBlock(pos, ground, Block.UPDATE_CLIENTS));
        });
        context.waitTicks(20);
    }

    /** It fights a husk that only stands there. */
    private void filmFromTheSide() {
        run("gamemode spectator @a");
        run(String.format(Locale.ROOT, "execute in spellbeasts:bookwild run tp @a %d.5 %.1f %d.5 180 10", open.getX(), open.getY() + 0.1, open.getZ() + 6));
        context.waitTicks(20);
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.getPlayerList().getPlayers().getFirst().level();
            Mob husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
            husk.snapTo(open.getX() + 3.5, groundAt(level, open.getX() + 3, open.getZ()), open.getZ() + 0.5, 90, 0);
            husk.setNoAi(true);
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            husk.setHealth(1000);
            level.addFreshEntity(husk);
            BeastEntity clinger = ClingerModule.TYPE.entity().create(level, EntitySpawnReason.COMMAND);
            clinger.snapTo(open.getX() - 8.5, groundAt(level, open.getX() - 9, open.getZ()), open.getZ() + 0.5, 270, 0);
            level.addFreshEntity(clinger);
            clinger.setTarget(husk);
        });
        SoundLog sounds = new SoundLog(context);
        startFilm();
        while (filmed() < FILM_FROM_THE_SIDE) {
            sounds.tick(filmed());
            world.getServer().runOnServer(server -> {
                ServerLevel level = server.getPlayerList().getPlayers().getFirst().level();
                Mob husk = level.getEntities(EntityTypes.HUSK, each -> true).getFirst();
                level.getEntities(EntityTypeTest.forClass(BeastEntity.class), each -> true).forEach(beast -> beast.setTarget(husk));
            });
            takeFrame("side");
        }
        sounds.save(context, "night_side");
        run("kill @e[type=!player]");
        context.waitTicks(30);
    }

    /** It comes from the front, and they fight back only later. */
    private void filmThroughTheirEyes() {
        run("gamemode survival @a");
        lookWest();
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.getPlayerList().getPlayers().getFirst().level();
            BeastEntity clinger = ClingerModule.TYPE.entity().create(level, EntitySpawnReason.COMMAND);
            clinger.snapTo(open.getX() - 15.5, groundAt(level, open.getX() - 16, open.getZ()), open.getZ() + 0.5, 270, 0);
            level.addFreshEntity(clinger);
        });
        filmHunt();
    }

    private static int groundAt(ServerLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    private void filmHunt() {
        dress();
        showHud(true);
        run("gamerule spawn_mobs true");
        for (int i = 0; i < 300 && !world.getServer().computeOnServer(server -> hunter(server.getPlayerList().getPlayers().getFirst()) != null); i++) {
            context.waitTicks(5);
        }
        // Nobody else, so that one sees it well.
        run("gamerule spawn_mobs false");
        lookWest();
        SoundLog sounds = new SoundLog(context);
        startFilm();
        int nextBlow = 0;
        while (filmed() < FILM_OF_A_HUNT) {
            sounds.tick(filmed());
            Vec3 at = world.getServer().computeOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                player.setHealth(Math.max(player.getHealth(), 8));
                BeastEntity hunter = hunter(player);
                return hunter == null ? null : hunter.getBoundingBox().getCenter();
            });
            // Late, so that it does all it can do before.
            if (at != null && filmed() > 130 && context.computeOnClient(client -> turnTo(client.player, at)) < 3.5 && filmed() >= nextBlow) {
                nextBlow = filmed() + 14;
                context.getInput().pressKey(options -> options.keyAttack);
            }
            takeFrame("clinger");
        }
        sounds.save(context, "night_clinger");
    }

    /** The place near there with the most flat ground round it. */
    private static BlockPos openLand(ServerLevel level, BlockPos near) {
        BlockPos best = near;
        int most = -1;
        for (int x = -FAR; x <= FAR; x += 16) {
            for (int z = -FAR; z <= FAR; z += 16) {
                BlockPos here = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, near.offset(x, 0, z));
                int flat = 0;
                for (int i = 0; i < 169; i++) {
                    BlockPos there = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, here.offset((i % 13 - 6) * 5, 0, (i / 13 - 6) * 5));
                    if (Math.abs(there.getY() - here.getY()) < 3) {
                        flat++;
                    }
                }
                if (flat > most && level.getBlockState(here.below()).is(BlockTags.DIRT)) {
                    most = flat;
                    best = here;
                }
            }
        }
        return best;
    }

    private void showHud(boolean isShown) {
        context.runOnClient(client -> {
            if (client.gui.hud.isHidden() == isShown) {
                client.gui.hud.toggle();
            }
        });
    }

    private static @Nullable BeastEntity hunter(ServerPlayer player) {
        return player.level().getEntities(EntityTypeTest.forClass(BeastEntity.class), beast -> beast.beastType() == ClingerModule.TYPE).stream().findFirst().orElse(null);
    }

    /** Turns the view a little towards there, and returns how far away it is. */
    private static double turnTo(LocalPlayer player, Vec3 at) {
        Vec3 to = at.subtract(player.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
        player.setYRot(player.getYRot() + Math.clamp(Mth.wrapDegrees(yaw - player.getYRot()) * 0.15F, -6, 6));
        player.setXRot(player.getXRot() + (pitch - player.getXRot()) * 0.15F);
        return to.length();
    }

    private void lookWest() {
        run(String.format(Locale.ROOT, "execute in spellbeasts:bookwild run tp @a %d.5 %d %d.5 90 -4", open.getX(), open.getY(), open.getZ()));
        context.waitTicks(10);
    }

    private void startFilm() {
        frames = 0;
        startedAt = gameTime();
    }

    /** How many ticks of the film have passed. By the game's own clock, because a picture takes a tick or two itself. */
    private int filmed() {
        return (int) (gameTime() - startedAt);
    }

    private long gameTime() {
        return context.computeOnClient(client -> client.level.getGameTime());
    }

    /** Takes the next picture when it is time for it. */
    private void takeFrame(String name) {
        if (filmed() >= TICKS_A_FRAME * frames) {
            context.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, "night_%s_%03d", name, frames)).disableCounterPrefix());
            frames++;
        } else {
            context.waitTick();
        }
    }
}
