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
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Rune Wilds on an ordinary evening and on a cursed night. "-Pbeast=nights" takes pictures of each land. "-Pbeast=night_film"
 * films how such a night begins, and then how a Clinger comes, ten pictures a second and with a list of the sounds for
 * {@code art/sounds/listen.py film}.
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
    /** So far round the start it looks for open land. */
    private static final int FAR = 96;
    private static final int TICKS_A_FRAME = 2;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    /** In the game's own ticks. */
    private long startedAt;
    private int frames;

    @Override
    public void runTest(ClientGameTestContext testContext) {
        boolean isFilm = Gallery.isAskedFor("night_film");
        if (!isFilm && !Gallery.isAskedFor("nights")) {
            return;
        }
        context = testContext;
        showHud(false);
        try (TestSingleplayerContext created = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(state -> {
            state.setSeed("tryout");
            state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        }).create()) {
            world = created;
            for (String rule : List.of("send_command_feedback", "advance_time", "advance_weather", "spawn_mobs", "mob_drops")) {
                run("gamerule " + rule + " false");
            }
            world.getConnection().waitForChunksRender();
            if (isFilm) {
                film();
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

    private void film() {
        context.getInput().resizeWindow(1280, 720);
        goTo("golden_plains");
        run("gamemode survival @a");
        // Where both takes begin.
        BlockPos open = world.getServer().computeOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            return openLand(player.level(), player.blockPosition());
        });
        run(String.format(Locale.ROOT, "tp @a %d.5 %d %d.5", open.getX(), open.getY(), open.getZ()));
        context.waitTicks(20);
        world.getConnection().waitForChunksRender(false, 1200);
        run("execute as @a at @s run summon marker ~ ~ ~");
        filmNightfall();
        filmHunt();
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

    private void filmHunt() {
        showHud(true);
        for (String item : List.of("armor.head with diamond_helmet", "armor.chest with diamond_chestplate", "armor.legs with diamond_leggings",
                "armor.feet with diamond_boots", "weapon.mainhand with diamond_sword")) {
            run("item replace entity @a " + item);
        }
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
            // Late, so that it gets onto their back once.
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
        run("tp @a @e[type=marker,limit=1]");
        run("execute as @a at @s run tp @s ~ ~ ~ 90 -4");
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
