package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import dev.spellbeasts.beast.gonecat.GoneCatModule;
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
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The same place on an ordinary night and on a cursed one. "-Pbeast=nights" takes pictures at nightfall and at midnight.
 * "-Pbeast=night_film" films nightfall on both, and then how the Glutton Hound and the Omen Cat come, ten pictures a second and with
 * a list of the sounds for {@code art/sounds/listen.py film}.
 */
public final class NightPictures implements FabricClientGameTest {
    private static final int NIGHTFALL = 13100;
    private static final int MIDNIGHT = 18000;
    /** Longer than the sky takes to change its colour. */
    private static final int UNTIL_THE_SKY_HAS_CHANGED = 130;

    /** When a cursed night begins. */
    private static final int BEGINS = 12000;
    /** So many ticks are filmed before it. */
    private static final int BEFORE = 30;
    private static final int FILM_OF_NIGHTFALL = 180;
    private static final int FILM_OF_A_HUNT = 300;
    /** So far round the start it looks for open land. */
    private static final int FAR = 160;
    private static final int TICKS_A_FRAME = 2;
    private static final String CURSE = "execute as @a run spellbeasts cursednight";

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
                return;
            }
            // Westwards, where the sun has gone down.
            run("execute as @a at @s run tp @s ~ ~8 ~ 90 2");
            shootBothHours("ordinary");
            run(CURSE);
            shootBothHours("cursed");
        }
    }

    private void run(String command) {
        world.getServer().runCommand(command);
    }

    // Pictures

    private void shootBothHours(String night) {
        shoot(NIGHTFALL, night + "_nightfall");
        shoot(MIDNIGHT, night + "_midnight");
    }

    private void shoot(int time, String name) {
        run("time set " + time);
        context.waitTicks(UNTIL_THE_SKY_HAS_CHANGED);
        context.takeScreenshot(name);
    }

    // The film

    private void film() {
        context.getInput().resizeWindow(1280, 720);
        run("gamemode survival @a");
        // Where every take begins.
        BlockPos open = world.getServer().computeOnServer(server -> openLand(server.overworld(), server.getPlayerList().getPlayers().getFirst().blockPosition()));
        run(String.format(Locale.ROOT, "tp @a %d.5 %d %d.5", open.getX(), open.getY(), open.getZ()));
        context.waitTicks(20);
        world.getConnection().waitForChunksRender(true, 1200);
        run("execute as @a at @s run summon marker ~ ~ ~");
        filmNightfall("ordinary", false);
        filmNightfall("cursed", true);
        showHud(true);
        for (String item : List.of("armor.head with diamond_helmet", "armor.chest with diamond_chestplate", "armor.legs with diamond_leggings",
                "armor.feet with diamond_boots", "weapon.mainhand with diamond_sword")) {
            run("item replace entity @a " + item);
        }
        filmHunt("hound", GluttonHoundModule.TYPE);
        filmHunt("cat", GoneCatModule.TYPE);
    }

    private void filmNightfall(String name, boolean isCursed) {
        run("time set " + (BEGINS - BEFORE));
        run("gamerule advance_time true");
        lookWest();
        SoundLog sounds = new SoundLog(context);
        boolean isWaiting = isCursed;
        startFilm();
        while (filmed() < FILM_OF_NIGHTFALL) {
            sounds.tick(filmed());
            if (isWaiting && filmed() > BEFORE) {
                isWaiting = false;
                run(CURSE);
            }
            takeFrame(name);
        }
        sounds.save(context, "night_" + name);
        run("gamerule advance_time false");
        endTheNight();
    }

    /** In the dark. Which of the two comes is up to chance, so it tries until it is the right one. */
    private void filmHunt(String name, BeastType<?> wanted) {
        run("time set " + MIDNIGHT);
        do {
            endTheNight();
            lookWest();
            run(CURSE);
        } while (!hasCome(wanted));
        SoundLog sounds = new SoundLog(context);
        startFilm();
        int nextBlow = 0;
        while (filmed() < FILM_OF_A_HUNT) {
            sounds.tick(filmed());
            Vec3 at = world.getServer().computeOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                player.setHealth(Math.max(player.getHealth(), 8));
                BeastEntity hunter = hunter(player, wanted);
                return hunter == null ? null : hunter.getBoundingBox().getCenter();
            });
            if (at != null && filmed() > 30 && context.computeOnClient(client -> turnTo(client.player, at)) < 3.5 && filmed() >= nextBlow) {
                nextBlow = filmed() + 14;
                context.getInput().pressKey(options -> options.keyAttack);
            }
            takeFrame(name);
        }
        sounds.save(context, "night_" + name);
    }

    /** It looks for a place once a second, and doesn't always find one. */
    private boolean hasCome(BeastType<?> wanted) {
        for (int i = 0; i < 20; i++) {
            context.waitTicks(5);
            if (world.getServer().computeOnServer(server -> hunter(server.getPlayerList().getPlayers().getFirst(), wanted) != null)) {
                return true;
            }
        }
        return false;
    }

    /** The place near there with the most grass round it that is about as high. */
    private static BlockPos openLand(ServerLevel level, BlockPos near) {
        BlockPos best = near;
        int most = -1;
        for (int x = -FAR; x <= FAR; x += 16) {
            for (int z = -FAR; z <= FAR; z += 16) {
                BlockPos here = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, near.offset(x, 0, z));
                int grass = 0;
                for (int i = 0; i < 169; i++) {
                    BlockPos there = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, here.offset((i % 13 - 6) * 5, 0, (i / 13 - 6) * 5));
                    if (Math.abs(there.getY() - here.getY()) < 3 && level.getBlockState(there.below()).is(Blocks.GRASS_BLOCK)) {
                        grass++;
                    }
                }
                if (grass > most && level.getBlockState(here.below()).is(Blocks.GRASS_BLOCK)) {
                    most = grass;
                    best = here;
                }
            }
        }
        System.out.println("NIGHTS " + most + " of 169 round " + best);
        return best;
    }

    private void showHud(boolean isShown) {
        context.runOnClient(client -> {
            if (client.gui.hud.isHidden() == isShown) {
                client.gui.hud.toggle();
            }
        });
    }

    private static @Nullable BeastEntity hunter(ServerPlayer player, BeastType<?> type) {
        return player.level().getEntities(EntityTypeTest.forClass(BeastEntity.class), beast -> beast.beastType() == type).stream().findFirst().orElse(null);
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

    private void endTheNight() {
        run("kill @e[type=!player,type=!marker]");
        run("effect clear @a");
        run("effect give @a instant_health 1 9");
        // Until the last bell has faded, and the sky is as it was.
        context.waitTicks(UNTIL_THE_SKY_HAS_CHANGED);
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
