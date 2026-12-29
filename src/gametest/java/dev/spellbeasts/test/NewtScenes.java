package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.newt.Newt;
import dev.spellbeasts.beast.newt.NewtModule;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * What the ordinary pictures of the newt can't show: its tail comes off and grows again, a rare one throws its tails, and it
 * swims. {@code build/pictures/newt_scenes.png}, one row for each scene.
 */
public final class NewtScenes implements FabricClientGameTest {
    /** The floor that the pictures are taken on. */
    private static final int Y = 150;
    private static final String SIDE = "5 151 -1.5 facing 0.5 150.4 0";

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;

    @Override
    public void runTest(ClientGameTestContext testContext) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("newt")) {
            return;
        }
        context = testContext;
        sheet = new Sheet(context, "newt_scenes", 480, 360);
        try (TestSingleplayerContext created = context.worldBuilder().create()) {
            world = created;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("gamemode spectator @a");
            command("tp @p 0 152 6 180 0");
            context.waitTicks(40);
            command("time set noon");
            command("fill -14 149 -14 14 149 14 moss_block");
            world.getConnection().waitForChunksRender();
            List<Attack> attacks = NewtModule.TYPE.attacks();
            scene("tail off", SIDE, false, NewtScenes::hitTail, 2, 8, 30, 55);
            scene("grows back", SIDE, false, NewtScenes::hitTail, 200, 250, 290, 330);
            scene("slide", "7 152 4 facing 0.5 150 4", false, newt -> Poses.attack(newt, attacks.get(2)), 13, 19, 24, 32);
            scene("arch", "3 151 6 facing 0.5 150.6 0.5", false, newt -> Poses.attack(newt, attacks.get(3)), 14, 22, 26, 34);
            scene("rare, flail", "4 153 6 facing 0.5 150 1", true, newt -> Poses.attack(newt, attacks.get(4)), 14, 20, 26, 34);
            scene("rare, cast", "7 154 5 facing 0.5 150 5", true, newt -> Poses.attack(newt, attacks.get(5)), 16, 25, 50, 64);
            scene("rare, tails off", SIDE, true, NewtScenes::hitTail, 2, 8, 30, 55);
            command("fill -14 146 -14 14 146 14 stone");
            command("fill -13 147 -13 13 149 13 water");
            scene("swims", "4 151.5 3 facing 0.5 149.5 1", false, newt -> { }, 20, 24, 28, 32);
        }
        sheet.save();
        List<Attack> attacks = NewtModule.TYPE.attacks();
        SkinChoice.take(context, NewtModule.TYPE, 3.3, 0.85, List.of(new SkinChoice.Moment("at rest", null, 8),
                new SkinChoice.Moment("about to bite", attacks.get(0), 11), new SkinChoice.Moment("about to burst with poison", attacks.get(3), 21)));
    }

    private static void hitTail(Newt newt) {
        ServerPlayer player = newt.level().getServer().getPlayerList().getPlayers().getFirst();
        // The camera stands beside it, so the blow comes from an arrow behind it.
        Arrow arrow = new Arrow(newt.level(), player, new ItemStack(Items.ARROW), null);
        arrow.setPos(newt.position().add(0, 0.5, -1.5));
        newt.hurtServer((ServerLevel) newt.level(), player.damageSources().arrow(arrow, player), 20);
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }

    /**
     * Puts a new newt and a villager on the stage and lets it begin.
     *
     * @param camera where the feet of the camera are and where it looks, as in the command {@code tp}
     * @param ticks  when to take the pictures, counted from the beginning
     */
    private void scene(String name, String camera, boolean rare, Consumer<Newt> begin, int... ticks) {
        command("kill @e[type=!minecraft:player]");
        command("tp @p " + camera);
        // Until the old ones have fallen over, and their smoke is gone.
        context.waitTicks(60);
        command("kill @e[type=minecraft:item]");
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            Mob villager = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
            villager.removeFreeWill();
            villager.snapTo(0.5, Y, 6.5, 180, 0);
            // Without goals it carries out what it is told, and nothing else.
            Newt newt = new Newt(NewtModule.TYPE.entity(), level) {
                @Override
                protected void registerGoals() {
                    goalSelector.addGoal(0, new FloatGoal(this));
                }
            };
            newt.setBeastLevel(3);
            newt.setRare(rare);
            newt.snapTo(0.5, Y, 0.5, 0, 0);
            newt.setYHeadRot(0);
            newt.setYBodyRot(0);
            newt.setOnGround(true);
            newt.setPersistenceRequired();
            level.addFreshEntity(newt);
            level.addFreshEntity(villager);
            newt.setTarget(villager);
            begin.accept(newt);
        });
        int now = 0;
        for (int tick : ticks) {
            context.waitTicks(tick - now);
            now = tick;
            sheet.shoot(name + ", tick " + tick);
        }
    }
}
