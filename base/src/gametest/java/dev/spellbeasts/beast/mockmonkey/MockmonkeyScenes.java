package dev.spellbeasts.beast.mockmonkey;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.test.Sheet;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Pictures of what the shared ones can't show, seen by the player: the hop, the wobble and the fall after a real jump,
 * the drop, the leap and the swing at the player, the arrows out of the back of a rare one, three stones at once, the caught arrow, the thrown sword after a real click, and the ghost shots. Written to
 * {@code build/pictures/mockmonkey_scenes.png}.
 */
public final class MockmonkeyScenes implements FabricClientGameTest {
    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;
    /** The troop of this scene. Only the server's thread touches it. */
    private final List<Mockmonkey> troop = new ArrayList<>();

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("mockmonkey")) {
            return;
        }
        this.context = context;
        sheet = new Sheet(context, "mockmonkey_scenes", 480, 360);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("gamerule minecraft:advance_time false");
            command("time set noon");
            command("gamemode survival @a");
            command("effect give @a minecraft:regeneration infinite 10 true");
            command("effect give @a minecraft:resistance infinite 3 true");
            look(40);
            fall();
            look(70);
            drop();
            pounce(false);
            pounce(true);
            swing();
            hopOnVine();
            look(40);
            barrage();
            look(50);
            three();
            look(40);
            arrow();
            look(70);
            thrownSword();
            ghosts();
        }
        sheet.save();
    }

    /** It hops, and the player jumps while it wobbles. */
    private void fall() {
        trees();
        stand("0.5 -60 -1.5 0 -25");
        spawn(new Vec3(-2.5, -56, 6.5));
        await(Mockmonkey.HOP);
        shots("hop", 3, 8, 11);
        await(Mockmonkey.WOBBLE);
        shots("wobble", 5);
        context.getInput().holdKeyFor(options -> options.keyJump, 2);
        await(Mockmonkey.SLIP);
        shots("slip", 3, 8, 11);
        shots("open", 5, 20);
        clear();
    }

    /** It hangs over the player and lets go. */
    private void drop() {
        command("fill -2 -55 0 2 -55 4 jungle_log");
        stand("0.5 -60 1.6 0 -55");
        spawn(new Vec3(0.5, -54, 2.4));
        await(Mockmonkey.DROP);
        shots("drop", 3, 12, 14, 15, 17);
        clear();
    }

    /** Down from its tree, claws first; a rare one with both fists. */
    private void pounce(boolean rare) {
        trees();
        stand("0.5 -60 -1.5 0 -20");
        spawn(new Vec3(0.5, -56, 6.5));
        Attack leap = rare ? Mockmonkey.SLAM : Mockmonkey.POUNCE;
        world.getServer().runOnServer(server -> {
            troop.getFirst().setRare(rare);
            Poses.attack(troop.getFirst(), leap);
        });
        shots(rare ? "slam, rare" : "pounce", 12, leap.windUp() + 4, leap.windUp() + 8, leap.windUp() + 13);
        clear();
    }

    /** Under a roof of leaves it goes from tree to tree on a liana. */
    private void hopOnVine() {
        trees();
        command("fill -8 -50 2 8 -50 14 jungle_leaves[persistent=true]");
        stand("0.5 -60 -1.5 0 -25");
        spawn(new Vec3(-2.5, -56, 6.5));
        await(Mockmonkey.HOP);
        shots("hop on a liana", 4, 7, 9, 12);
        command("fill -8 -50 2 8 -50 14 air");
        clear();
    }

    /** On its liana, seen by the player and from the side. */
    private void swing() {
        for (boolean fromTheSide : new boolean[] {false, true}) {
            trees();
            command("fill -4 -50 -4 4 -50 4 jungle_leaves[persistent=true]");
            stand("0.5 -60 -1.5 0 -25");
            spawn(new Vec3(0.5, -56, 6.5));
            world.getServer().runOnServer(server -> Poses.attack(troop.getFirst(), Mockmonkey.SWING));
            if (fromTheSide) {
                int now = 0;
                for (int tick : new int[] {12, 17, 21, 25, 30, 38}) {
                    context.waitTicks(tick - now);
                    now = tick;
                    // Only the camera: the aim is fixed by then.
                    if (tick == 12) {
                        command("gamemode spectator @p");
                        command("tp @p 9.5 -57.5 1.5 90 0");
                        context.waitTicks(1);
                        now++;
                    }
                    sheet.shoot("swing from the side, tick " + tick);
                }
                command("gamemode survival @p");
            } else {
                shots("swing", 6, 13, 18, 21, 24, 30, 40);
            }
            command("fill -4 -50 -4 4 -50 4 air");
            clear();
        }
    }

    /** A rare one tears the arrows out of its back and throws them. */
    private void barrage() {
        trees();
        stand("0.5 -60 -1.5 0 -20");
        spawn(new Vec3(0.5, -56, 6.5));
        world.getServer().runOnServer(server -> {
            troop.getFirst().setRare(true);
            Poses.attack(troop.getFirst(), Mockmonkey.BARRAGE);
        });
        shots("barrage, rare", 2, 10, 18, 25, 28, 40, 50);
        clear();
    }

    private void three() {
        trees();
        stand("0.5 -60 -1.5 0 -20");
        spawn(new Vec3(-5.5, -56, 7.5), new Vec3(0.5, -56, 9.5), new Vec3(5.5, -56, 7.5));
        context.waitTicks(60);
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(15);
        sheet.shoot("they sneak too");
        context.getInput().releaseKey(options -> options.keyShift);
        await(Mockmonkey.THREE);
        shots("three", 6, 18, 24, 28, 32);
        clear();
    }

    private void arrow() {
        trees();
        stand("0.5 -60 -1.5 0 -20");
        spawn(new Vec3(0.5, -56, 6.5));
        world.getServer().runOnServer(server -> {
            ServerPlayer player = player(server);
            Arrow arrow = new Arrow(player.level(), player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            // It only catches with its hands free, so it may not hop just now.
            Poses.attack(troop.getFirst(), Mockmonkey.RAGE);
            Poses.idle(troop.getFirst());
            Vec3 way = troop.getFirst().getBoundingBox().getCenter().subtract(arrow.position());
            arrow.shoot(way.x, way.y, way.z, 2.5F, 0);
            player.level().addFreshEntity(arrow);
        });
        await(Mockmonkey.CATCH);
        shots("catch", 3, 11, 16, 20);
        clear();
    }

    /** With the real keys, so that this also tests what the client sends. */
    private void thrownSword() {
        stand("0.5 -60 -4.5 0 5");
        give(Fixtures.with(Items.IRON_SWORD, MockmonkeyModule.TYPE, 7));
        command("summon cow 0.5 -60 6 {NoAI:1b,Health:10f}");
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(30);
        context.getInput().pressKey(options -> options.keyAttack);
        shots("thrown sword", 3, 6, 10, 20, 27);
        context.getInput().releaseKey(options -> options.keyShift);
        boolean thrown = world.getServer().computeOnServer(server -> {
            ServerPlayer player = player(server);
            return player.getCooldowns().isOnCooldown(player.getMainHandItem());
        });
        if (!thrown) {
            throw new AssertionError("The click didn't throw the sword");
        }
        clear();
    }

    private void ghosts() {
        stand("0.5 -60 -4.5 0 -5");
        give(Fixtures.with(Items.BOW, MockmonkeyModule.TYPE, 7));
        context.waitTicks(20);
        world.getServer().runOnServer(server -> {
            ServerPlayer player = player(server);
            // Slower than a real shot, to have them in the picture.
            Projectile.spawnProjectile(new Arrow(player.level(), player, new ItemStack(Items.ARROW), player.getMainHandItem()), player.level(),
                    new ItemStack(Items.ARROW), shot -> shot.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 1, 0));
        });
        shots("ghost shots", 3, 6);
        clear();
    }

    // Help

    private void trees() {
        for (int x = -6; x <= 5; x += 3) {
            for (int z = 6; z <= 12; z += 3) {
                command("fill " + x + " -57 " + z + " " + (x + 1) + " -57 " + (z + 1) + " jungle_leaves[persistent=true]");
            }
        }
    }

    /** The usual view is 70 degrees. A narrower one brings the small monkeys closer. */
    private void look(int degrees) {
        context.runOnClient(minecraft -> minecraft.options.fov().set(degrees));
    }

    /** @param at the end of a {@code tp} command */
    private void stand(String at) {
        command("tp @p " + at);
        context.waitTicks(10);
    }

    private void give(ItemStack stack) {
        world.getServer().runOnServer(server -> player(server).setItemInHand(InteractionHand.MAIN_HAND, stack));
    }

    /** Monkeys of level III that are after the player. */
    private void spawn(Vec3... places) {
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            for (Vec3 at : places) {
                Mockmonkey monkey = MockmonkeyModule.TYPE.entity().create(level, EntitySpawnReason.COMMAND);
                monkey.snapTo(at.x, at.y, at.z, 180, 0);
                monkey.setYBodyRot(180);
                monkey.setYHeadRot(180);
                monkey.setPersistenceRequired();
                monkey.setBeastLevel(3);
                level.addFreshEntity(monkey);
                monkey.setTarget(player(server));
                troop.add(monkey);
            }
        });
    }

    /** Waits until one of them begins this. */
    private void await(Attack attack) {
        world.getServer().waitFor(server -> troop.stream().anyMatch(monkey -> monkey.currentAttack() == attack), 1600);
    }

    /** Turns the player to the monkey, if this scene has just one. */
    private void follow() {
        boolean hasMonkey = world.getServer().computeOnServer(server -> troop.size() == 1);
        if (hasMonkey) {
            command("rotate @p facing entity @e[type=spellbeasts:mockmonkey,limit=1]");
        }
    }

    /** Takes one picture at each of these ticks from now on. */
    private void shots(String label, int... ticks) {
        int now = 0;
        for (int tick : ticks) {
            for (; now < tick; now++) {
                follow();
                context.waitTicks(1);
            }
            sheet.shoot(label + ", tick " + tick);
        }
    }

    private void clear() {
        world.getServer().runOnServer(server -> troop.clear());
        command("kill @e[type=!player]");
        command("clear @a");
        command("fill -8 -60 -2 8 -52 14 air");
        context.waitTicks(20);
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }
}
