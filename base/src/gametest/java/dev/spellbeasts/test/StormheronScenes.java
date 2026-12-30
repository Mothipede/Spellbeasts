package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.stormheron.Stormheron;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.lightning.BoltRing;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Pictures of the Stormheron's rings where they are hardest to see, as a player who stands behind the target sees them.
 * A cow is the target. The last picture shows its sparks in a mined wall. Written to {@code build/pictures/stormheron_scenes.png}.
 */
public final class StormheronScenes implements FabricClientGameTest {
    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;
    /** Where the player stands and looks, as the end of a {@code tp} command. */
    private String camera = "1.5 -58.6 6 facing 0 -60 0";

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("stormheron")) {
            return;
        }
        this.context = context;
        sheet = new Sheet(context, "stormheron_scenes", 480, 270);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("gamerule minecraft:advance_time false");
            command("gamerule minecraft:advance_weather false");
            command("gamemode spectator @a");
            command("time set noon");
            command("fill -12 -61 -14 12 -61 8 sand");
            String atTheHeron = "2.5 -58.6 -3.5 facing -2 -58.5 -8.5";
            rare("call_cage", 5, "its rods catch the charge", atTheHeron);
            rare("call_march", 34, "the row begins", atTheHeron);
            rare("dive", 38, "comes down and throws off the rest", "5.5 -58 2.5 facing 0.5 -59.5 0");
            scene("sand", "call");
            scene("steps", "call_triple");
            command("fill -12 -61 -14 12 -61 8 grass_block");
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    // Half of it is as high as a player.
                    command("setblock " + x + " -60 " + z + ((x + z) % 2 == 0 ? " short_grass" : " tall_grass"));
                }
            }
            scene("grass", "call");
            command("time set midnight");
            command("weather thunder");
            context.waitTicks(100);
            scene("rainy night", "call");
            command("weather clear");
            context.waitTicks(100);
            command("time set noon");
            command("fill -4 -60 -4 4 -60 4 air");
            for (int step = 0; step < 4; step++) {
                command("fill " + (step - 1) + " " + (step - 60) + " -4 4 " + (step - 60) + " 4 grass_block");
            }
            String behindThePrey = camera;
            camera = "-4 -55 6 facing 0.5 -58 0.5";
            scene("slope", "call");
            camera = behindThePrey;
            command("fill -4 -60 -4 4 -57 4 air");
            command("fill -4 -61 -4 4 -61 4 water");
            scene("water", "call");
            command("fill -4 -61 -4 4 -61 4 grass_block");
            command("setblock 3 -60 1 lightning_rod");
            scene("rod", "call");
            command("setblock 3 -60 1 air");
            // Three blocks deep, seen by someone at the bottom.
            command("fill -6 -60 -6 6 -58 6 glass");
            command("fill -5 -60 -5 5 -58 5 water");
            camera = "3.5 -60 3.5 facing 0.5 -58 0.5";
            scene("under water", "call");
            command("fill -6 -60 -6 6 -58 6 air");
            command("fill -4 -61 -4 4 -61 4 stone");
            oreSparks();
            command("fill -4 -60 -4 4 -57 4 air");
            command("fill -4 -61 -9 4 -61 4 grass_block");
            command("fill -4 -60 -9 4 -60 4 short_grass");
            command("gamemode spectator @a");
            inside("day");
            command("time set midnight");
            inside("night");
        }
        sheet.save();
    }

    /** Mines an ore out of a wall. Another one is hidden behind the stone to the right of it, so the sparks belong on the right. */
    private void oreSparks() {
        command("fill -4 -60 -3 4 -57 0 stone");
        command("setblock 0 -59 0 iron_ore");
        command("setblock 2 -59 -1 iron_ore");
        command("gamemode survival @a");
        // Aimed from the feet, so this is as far below the ore as the feet are below the eyes.
        command("tp @p -0.6 -60 2.8 facing 0.5 -60.12 0.5");
        context.waitTicks(20);
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            player.setItemInHand(InteractionHand.MAIN_HAND, Fixtures.with(Items.IRON_PICKAXE, StormheronModule.TYPE, 3));
            player.gameMode.destroyBlock(new BlockPos(0, -59, 0));
        });
        context.waitTicks(12);
        sheet.shoot("ore sparks");
    }

    /** A rare one from nearer by, so many ticks into its attack. */
    private void rare(String attackName, int tick, String what, String from) {
        command("tp @p " + from);
        begin(attackName, false);
        world.getServer().runOnServer(server -> server.overworld().getEntities(StormheronModule.TYPE.entity(), heron -> true).getFirst().setRare(true));
        context.waitTicks(tick);
        sheet.shoot("rare: " + what);
        clear();
    }

    /** The prey in the middle, the heron ten blocks behind it, and the camera on this side. */
    private void scene(String place, String attackName) {
        command("tp @p " + camera);
        Attack attack = begin(attackName, false);
        // Early on, standing still, in the last half second, and just after the bolt.
        context.waitTicks(10);
        sheet.shoot(place + ", follows");
        context.waitTicks(attack.windUp() - 21);
        sheet.shoot(place + ", stands still");
        waitForWhite();
        sheet.shoot(place + ", last half second");
        context.waitTicks(9);
        sheet.shoot(place + ", bolt");
        clear();
    }

    /** What someone in the middle sees without a ring, before it turns white, and after, with a creeper 8 blocks away. */
    private void inside(String place) {
        for (int pitch : new int[] {0, 25}) {
            command("tp @p 0.5 -60 0.5 180 " + pitch);
            command("summon creeper 0.5 -60 -7.5 {NoAI:1b}");
            context.waitTicks(20);
            sheet.shoot(place + ", no ring, " + pitch + " degrees down");
            begin("call", true);
            context.waitTicks(16);
            sheet.shoot(place + ", inside, " + pitch + " degrees down");
            waitForWhite();
            sheet.shoot(place + ", inside, last half second, " + pitch + " degrees down");
            clear();
        }
    }

    /** Until the ring has been white for 5 ticks. Asks the ring itself, because the client runs a few ticks behind. */
    private void waitForWhite() {
        context.waitFor(client -> {
            for (Entity entity : client.level.entitiesForRendering()) {
                if (entity instanceof BoltRing ring && ring.left(ring.tickCount) <= 5) {
                    return true;
                }
            }
            return false;
        });
    }

    private void clear() {
        command("kill @e[type=!player]");
        // Until the smoke of the dead is gone.
        context.waitTicks(60);
    }

    /** Lets a heron attack a cow in the middle, which can be invisible, to look out from where it stands. */
    private Attack begin(String attackName, boolean invisible) {
        Attack attack = StormheronModule.TYPE.attacks().stream().filter(a -> a.name().equals(attackName)).findFirst().orElseThrow();
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
            cow.snapTo(0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0), 0.5, 200, 0);
            cow.removeFreeWill();
            cow.setNoAi(true);
            if (invisible) {
                cow.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 200, 0, false, false));
            }
            // It stays where it is, but the three steps think that it walks to the right.
            cow.setDeltaMovement(0.2, 0, 0);
            level.addFreshEntity(cow);
            Stormheron heron = StormheronModule.TYPE.entity().create(level, EntitySpawnReason.COMMAND);
            heron.snapTo(-2.5, -60, -9.5, 0, 0);
            heron.removeFreeWill();
            heron.setPersistenceRequired();
            heron.setBeastLevel(3);
            heron.setTarget(cow);
            level.addFreshEntity(heron);
            Poses.attack(heron, attack);
        });
        return attack;
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }
}
