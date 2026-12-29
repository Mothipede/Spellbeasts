package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.anvilback.Anvilback;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.item.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Anvilback's fight. Unless a test says otherwise it looks along positive z and has no will of its own. */
public final class AnvilbackTests {
    private static final Attack STAMP = AnvilbackModule.TYPE.attacks().get(0);
    private static final Attack BUTT = AnvilbackModule.TYPE.attacks().get(1);
    private static final Attack BOULDER = AnvilbackModule.TYPE.attacks().get(2);

    private static final Vec3 FRONT = new Vec3(0, 0, 2);
    private static final Vec3 BACK = new Vec3(0, 0, -2);
    private static final Vec3 LEFT = new Vec3(2, 0, 0);
    private static final Vec3 RIGHT = new Vec3(-2, 0, 0);

    // The shell

    @GameTest
    public void shellHeadAndSides(GameTestHelper helper) {
        Anvilback beast = anvilback(helper, MIDDLE);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        for (Vec3 side : new Vec3[] {BACK, LEFT, RIGHT, new Vec3(1.8, 0, 0.9), new Vec3(-1.8, 0, 0.9)}) {
            assertLoses(helper, beast, 1, () -> hit(player, beast, side, 10));
        }
        // This follows a shell hit at once, so it also shows that one doesn't protect it from the next.
        assertLoses(helper, beast, 5, () -> hit(player, beast, FRONT, 10));
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void theFrontTurnsWithIt(GameTestHelper helper) {
        Anvilback beast = anvilback(helper, MIDDLE);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        // Now it looks along negative x.
        beast.setYBodyRot(90);
        assertLoses(helper, beast, 1, () -> hit(player, beast, FRONT, 10));
        assertLoses(helper, beast, 5, () -> hit(player, beast, RIGHT, 10));
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void cactusAndLavaDontSkipTheFight(GameTestHelper helper) {
        Anvilback beast = anvilback(helper, MIDDLE);
        for (DamageSource source : new DamageSource[] {beast.damageSources().cactus(), beast.damageSources().lava()}) {
            beast.damageCooldownTime = 0;
            // Both hurt every tick. Only the first of these may count.
            assertLoses(helper, beast, 0.4F, () -> {
                for (int i = 0; i < 5; i++) {
                    beast.hurtServer(helper.getLevel(), source, 4);
                }
            });
        }
        helper.succeed();
    }

    @GameTest
    public void shellWearsTheWeapon(GameTestHelper helper) {
        Anvilback beast = anvilback(helper, MIDDLE);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD, false);
        hit(player, beast, BACK, 5);
        helper.assertValueEqual(sword.getDamageValue(), 4, "extra wear from the shell");
        hit(player, beast, FRONT, 5);
        helper.assertValueEqual(sword.getDamageValue(), 4, "wear after a hit on the head");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void killCommandWorks(GameTestHelper helper) {
        Anvilback beast = anvilback(helper, MIDDLE);
        beast.kill(helper.getLevel());
        helper.assertFalse(beast.isAlive(), "The shell must not stop /kill");
        helper.succeed();
    }

    @GameTest(maxTicks = 60)
    public void arrowsFromBehindBounceOff(GameTestHelper helper) {
        Anvilback beast = anvilback(helper, MIDDLE);
        AbstractArrow arrow = shoot(helper, new Arrow(EntityTypes.ARROW, helper.getLevel()), new Vec3(0, 0.6, -3));
        helper.runAfterDelay(8, () -> {
            float lost = beast.getMaxHealth() - beast.getHealth();
            // Twice its speed of 1.5, and a tenth of that.
            assertNear(helper, lost, 0.3F, "an arrow at the shell");
            helper.assertTrue(arrow.isAlive(), "It should bounce off");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void arrowsFromTheFrontHitTheHead(GameTestHelper helper) {
        Anvilback beast = anvilback(helper, MIDDLE);
        // Off to one side, so that it strikes the corner of the hitbox. It still comes from the front.
        AbstractArrow arrow = shoot(helper, new Arrow(EntityTypes.ARROW, helper.getLevel()), new Vec3(0.7, 0.6, 3));
        helper.runAfterDelay(8, () -> {
            float lost = beast.getMaxHealth() - beast.getHealth();
            assertNear(helper, lost, 1.5F, "an arrow at the head");
            helper.assertFalse(arrow.isAlive(), "It should stick");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void tridentsFollowTheSameRule(GameTestHelper helper) {
        Anvilback beast = anvilback(helper, MIDDLE);
        shoot(helper, new ThrownTrident(EntityTypes.TRIDENT, helper.getLevel()), new Vec3(3, 0.6, 0));
        helper.runAfterDelay(15, () -> {
            assertNear(helper, beast.getMaxHealth() - beast.getHealth(), 0.8F, "a trident in the side");
            beast.setHealth(beast.getMaxHealth());
            shoot(helper, new ThrownTrident(EntityTypes.TRIDENT, helper.getLevel()), new Vec3(0, 0.6, 3));
        });
        helper.runAfterDelay(30, () -> {
            assertNear(helper, beast.getMaxHealth() - beast.getHealth(), 4, "a trident at the head");
            helper.succeed();
        });
    }

    // The belly

    @GameTest(maxTicks = 200)
    public void bellyIsBareOnlyWhileItRears(GameTestHelper helper) {
        Anvilback beast = anvilback(helper, MIDDLE);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 3, 0));
        Poses.attack(beast, STAMP);
        helper.runAfterDelay(6, () -> assertLoses(helper, beast, 5, () -> hit(player, beast, FRONT, 10)));
        helper.runAfterDelay(18, () -> assertLoses(helper, beast, 10, () -> hit(player, beast, FRONT, 10)));
        helper.runAfterDelay(30, () -> assertLoses(helper, beast, 1, () -> hit(player, beast, BACK, 10)));
        helper.runAfterDelay(40, () -> {
            assertLoses(helper, beast, 5, () -> hit(player, beast, FRONT, 10));
            helper.assertFalse(beast.isOpen(), "10 through the belly is not enough");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 200)
    public void twoGoodHitsThroughTheBellyToppleIt(GameTestHelper helper) {
        Anvilback beast = anvilback(helper, MIDDLE);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 3, 0));
        Poses.attack(beast, STAMP);
        helper.runAfterDelay(14, () -> {
            hit(player, beast, BACK, 100);
            helper.assertFalse(beast.isOpen(), "Hits on the shell must not topple it");
            assertLoses(helper, beast, 9, () -> hit(player, beast, FRONT, 9));
            helper.assertFalse(beast.isOpen(), "9 of 13");
        });
        helper.runAfterDelay(26, () -> {
            hit(player, beast, FRONT, 9.5F);
            helper.assertTrue(beast.isOpen(), "Two good hits should topple it");
        });
        // On its back it takes double damage from everywhere, and it never stamps.
        helper.runAfterDelay(50, () -> assertLoses(helper, beast, 4, () -> hit(player, beast, BACK, 2)));
        helper.runAfterDelay(100, () -> helper.assertTrue(beast.isOpen(), "It should lie there for 80 ticks"));
        helper.runAfterDelay(110, () -> {
            helper.assertFalse(beast.isOpen(), "It should be up again");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 260)
    public void stampsTwiceWhenWeak(GameTestHelper helper) {
        Anvilback beast = anvilback(helper, MIDDLE);
        beast.setHealth(20);
        Poses.attack(beast, STAMP);
        helper.runAfterDelay(STAMP.length() + 10, () -> helper.assertTrue(beast.currentAttack() == STAMP, "It should stamp again at once"));
        helper.runAfterDelay(STAMP.length() * 2 + 10, () -> {
            helper.assertTrue(beast.currentAttack() == null, "But only once");
            helper.succeed();
        });
    }

    // Its attacks

    @GameTest(maxTicks = 120)
    public void ringHitsWhoeverStandsButNotWhoeverJumps(GameTestHelper helper) {
        Fixtures.floor(helper);
        Anvilback beast = anvilback(helper, MIDDLE);
        ServerPlayer standing = Fixtures.player(helper, MIDDLE.add(3, 0, 0));
        ServerPlayer late = Fixtures.player(helper, MIDDLE.add(-3, 0, 0));
        ServerPlayer raised = Fixtures.player(helper, MIDDLE.add(0, 2, 3));
        for (ServerPlayer player : new ServerPlayer[] {standing, late, raised}) {
            player.setOnGround(true);
        }
        Poses.attack(beast, STAMP);
        // The ring is under them 6 ticks after it lands. This jump reaches the server a tick later.
        helper.runAfterDelay(STAMP.windUp() + 7, () -> late.setOnGround(false));
        helper.runAfterDelay(STAMP.windUp(), () -> assertHurt(helper, standing, false));
        helper.runAfterDelay(STAMP.windUp() + 12, () -> {
            assertHurt(helper, standing, true);
            assertHurt(helper, late, false);
            assertHurt(helper, raised, false);
            late.setOnGround(true);
        });
        helper.runAfterDelay(STAMP.length(), () -> {
            // It has gone by, so landing again is safe.
            assertHurt(helper, late, false);
            for (ServerPlayer player : new ServerPlayer[] {standing, late, raised}) {
                Fixtures.leave(player);
            }
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 120)
    public void ringClimbsAStepAndSparesARiderWhoJumps(GameTestHelper helper) {
        Fixtures.floor(helper);
        helper.setBlock(4, 2, 1, Blocks.STONE);
        helper.setBlock(1, 2, 4, Blocks.STONE_SLAB);
        Anvilback beast = anvilback(helper, MIDDLE);
        ServerPlayer onBlock = Fixtures.player(helper, new Vec3(4.5, 3, 1.5));
        ServerPlayer onSlab = Fixtures.player(helper, new Vec3(1.5, 2.5, 4.5));
        ServerPlayer rider = Fixtures.player(helper, MIDDLE.add(3, 0, 0));
        ServerPlayer sailor = Fixtures.player(helper, MIDDLE.add(0, 0, 3));
        for (ServerPlayer player : new ServerPlayer[] {onBlock, onSlab, rider, sailor}) {
            player.setOnGround(true);
        }
        Mob horse = helper.spawnWithNoFreeWill(EntityTypes.HORSE, MIDDLE.add(3, 0.8, 0));
        // It hangs in the middle of a jump.
        horse.setNoAi(true);
        horse.setNoGravity(true);
        rider.startRiding(horse, true, false);
        sailor.startRiding(helper.spawn(EntityTypes.OAK_BOAT, MIDDLE.add(0, 0, 3)), true, false);
        Poses.attack(beast, STAMP);
        helper.runAfterDelay(STAMP.length(), () -> {
            assertHurt(helper, onBlock, true);
            assertHurt(helper, onSlab, true);
            assertHurt(helper, rider, false);
            assertHurt(helper, sailor, true);
            helper.assertTrue(rider.getVehicle() == horse, "The rider should still be on the horse");
            for (ServerPlayer player : new ServerPlayer[] {onBlock, onSlab, rider, sailor}) {
                Fixtures.leave(player);
            }
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void steppingAsideDodgesTheButt(GameTestHelper helper) {
        // As far away as it still tries to ram, which is the hardest place to get out of its way.
        assertStepAside(helper, BUTT, 3.2);
    }

    @GameTest(maxTicks = 100)
    public void steppingAsideDodgesTheBoulder(GameTestHelper helper) {
        assertStepAside(helper, BOULDER, 5);
    }

    /** Someone at this distance walks sideways, no faster than a player walks, once the aim of the attack is fixed. */
    private static void assertStepAside(GameTestHelper helper, Attack attack, double distance) {
        Anvilback beast = anvilback(helper, new Vec3(4, 2, 1));
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 1 + distance));
        beast.setTarget(player);
        Poses.attack(beast, attack);
        int[] ticks = {0};
        helper.onEachTick(() -> {
            if (++ticks[0] > attack.windUp() - 6 && ticks[0] < attack.windUp() + 10) {
                player.setPos(player.position().add(4.3 / 20, 0, 0));
            }
        });
        helper.runAfterDelay(attack.length(), () -> {
            assertHurt(helper, player, false);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void buttHitsOnlyInFront(GameTestHelper helper) {
        Fixtures.floor(helper);
        Anvilback beast = anvilback(helper, MIDDLE);
        ServerPlayer front = Fixtures.player(helper, MIDDLE.add(FRONT));
        ServerPlayer side = Fixtures.player(helper, MIDDLE.add(LEFT));
        Poses.attack(beast, BUTT);
        helper.runAfterDelay(BUTT.windUp() - 2, () -> assertHurt(helper, front, false));
        helper.runAfterDelay(BUTT.length(), () -> {
            assertHurt(helper, front, true);
            assertHurt(helper, side, false);
            Fixtures.leave(front);
            Fixtures.leave(side);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void boulderRollsStraight(GameTestHelper helper) {
        Fixtures.floor(helper);
        Anvilback beast = anvilback(helper, new Vec3(4, 2, 1));
        ServerPlayer ahead = Fixtures.player(helper, new Vec3(4, 2, 6.5));
        ServerPlayer aside = Fixtures.player(helper, new Vec3(5.5, 2, 5));
        Poses.attack(beast, BOULDER);
        helper.runAfterDelay(BOULDER.windUp() - 1, () -> {
            helper.assertValueEqual(helper.getEntities(AnvilbackModule.BOULDER).size(), 1, "boulders");
            assertHurt(helper, ahead, false);
        });
        helper.runAfterDelay(BOULDER.windUp() + 14, () -> {
            assertHurt(helper, ahead, true);
            assertHurt(helper, aside, false);
            helper.assertTrue(helper.getEntities(AnvilbackModule.BOULDER).isEmpty(), "It should break when it hits someone");
            Fixtures.leave(ahead);
            Fixtures.leave(aside);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void boulderClimbsAStepAndBreaksAtAWall(GameTestHelper helper) {
        Fixtures.floor(helper);
        for (int x = 0; x < 8; x++) {
            helper.setBlock(x, 2, 4, Blocks.STONE);
            helper.setBlock(x, 2, 5, Blocks.STONE);
            helper.setBlock(x, 2, 6, Blocks.STONE);
            helper.setBlock(x, 3, 6, Blocks.STONE);
            helper.setBlock(x, 4, 6, Blocks.STONE);
        }
        Anvilback beast = anvilback(helper, new Vec3(4, 2, 1));
        Poses.attack(beast, BOULDER);
        boolean[] climbed = {false};
        helper.onEachTick(() -> helper.getEntities(AnvilbackModule.BOULDER).forEach(
                boulder -> climbed[0] |= helper.relativeVec(boulder.position()).y > 2.9));
        helper.runAfterDelay(BOULDER.windUp() + 14, () -> {
            helper.assertTrue(climbed[0], "It should roll up a step");
            helper.assertTrue(helper.getEntities(AnvilbackModule.BOULDER).isEmpty(), "It should break at the wall");
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(4, 3, 6));
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 400)
    public void fightsByItself(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(2, 0, 2));
        player.setOnGround(true);
        BeastEntity beast = helper.spawn(AnvilbackModule.TYPE.entity(), MIDDLE.add(-1, 0, -1));
        beast.setBeastLevel(1);
        beast.setTarget(player);
        helper.succeedWhen(() -> {
            assertHurt(helper, player, true);
            Fixtures.leave(player);
        });
    }

    @GameTest(maxTicks = 500)
    public void waitsBetweenStamps(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(1, 0, 1));
        BeastEntity beast = helper.spawn(AnvilbackModule.TYPE.entity(), MIDDLE.add(-1, 0, -1));
        beast.setBeastLevel(1);
        beast.setTarget(player);
        long[] endedAt = {-1};
        boolean[] stamping = {false};
        helper.onEachTick(() -> {
            // Kept alive, however often it is hit.
            player.setHealth(player.getMaxHealth());
            boolean stamps = beast.currentAttack() == STAMP;
            long now = helper.getTick();
            if (stamps && !stamping[0] && endedAt[0] >= 0) {
                helper.assertTrue(now - endedAt[0] >= 90, "It stamped again after " + (now - endedAt[0]));
                Fixtures.leave(player);
                helper.succeed();
            } else if (!stamps && stamping[0]) {
                endedAt[0] = now;
            }
            stamping[0] = stamps;
        });
    }

    // What it leaves, and how it helps

    @GameTest
    public void coldKillLeavesIronAndEssence(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Anvilback beast = anvilback(helper, MIDDLE);
        Fixtures.kill(player, beast);
        helper.assertTrue(Fixtures.count(helper, Items.IRON_INGOT) > 0, "iron is missing");
        helper.assertTrue(Fixtures.count(helper, ModItems.BEAST_ESSENCE) >= 4, "essence is missing");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void lootingBringsMore(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD, false);
        int kills = 60;
        killMany(player, helper, kills);
        int iron = Fixtures.count(helper, Items.IRON_INGOT);
        int scutes = Fixtures.count(helper, Items.TURTLE_SCUTE);
        // 1 to 3 iron and 0 to 2 scutes each. The limits are over 5 standard deviations from the averages, 120 and 60.
        helper.assertValueInBetween(85, iron, 155, "iron from " + kills);
        helper.assertValueInBetween(25, scutes, 95, "scutes from " + kills);
        sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), 3);
        killMany(player, helper, kills);
        // Looting III adds 1.5 of each on average, so 90.
        helper.assertValueInBetween(155, Fixtures.count(helper, Items.IRON_INGOT) - iron, 265, "iron with looting");
        helper.assertValueInBetween(95, Fixtures.count(helper, Items.TURTLE_SCUTE) - scutes, 205, "scutes with looting");
        Fixtures.leave(player);
        helper.succeed();
    }

    private static void killMany(ServerPlayer player, GameTestHelper helper, int kills) {
        for (int i = 0; i < kills; i++) {
            Fixtures.kill(player, anvilback(helper, MIDDLE));
        }
    }

    @GameTest(maxTicks = 60)
    public void helperDrawsEveryoneAndTakesLittle(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack book = Fixtures.with(ModItems.BEAST_BOOK, AnvilbackModule.TYPE, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        book.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        Anvilback beast = helper.getEntities(AnvilbackModule.TYPE.entity()).getFirst();
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, MIDDLE.add(3, 0, 3));
        Mob brute = helper.spawnWithNoFreeWill(EntityTypes.PIGLIN_BRUTE, MIDDLE.add(-3, 0, 3));
        Mob wild = Fixtures.beast(helper, EmberwolfModule.TYPE, 3, MIDDLE.add(3, 0, -3));
        husk.setTarget(player);
        wild.setTarget(player);
        brute.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, player);
        assertLoses(helper, beast, 3, () -> beast.hurtServer(helper.getLevel(), husk.damageSources().mobAttack(husk), 10));
        // Some look for a target of their own once more, so it can take two pulls.
        helper.succeedWhen(() -> {
            for (Mob mob : new Mob[] {husk, brute, wild}) {
                helper.assertTrue(mob.getTarget() == beast, mob.getType() + " should go for the Anvilback");
            }
            Fixtures.leave(player);
        });
    }

    @GameTest(maxTicks = 200)
    public void helperHoldsAPiglinBrute(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack book = Fixtures.with(ModItems.BEAST_BOOK, AnvilbackModule.TYPE, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        book.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        Anvilback beast = helper.getEntities(AnvilbackModule.TYPE.entity()).getFirst();
        // This one thinks for itself, and would rather have the player.
        Mob brute = helper.spawn(EntityTypes.PIGLIN_BRUTE, MIDDLE.add(-3, 0, 3));
        int[] held = {0};
        helper.onEachTick(() -> held[0] = brute.getTarget() == beast ? held[0] + 1 : 0);
        helper.succeedWhen(() -> {
            helper.assertTrue(held[0] >= 40, "The brute should stay on the Anvilback for 40 ticks, not " + held[0]);
            Fixtures.leave(player);
        });
    }

    // Tools for these tests

    /**
     * At level III, looking along positive z. Without goals it carries out attacks but starts none, never turns to a player,
     * and doesn't grow with the players of the tests next door.
     */
    private static Anvilback anvilback(GameTestHelper helper, Vec3 at) {
        Fixtures.floor(helper);
        Anvilback beast = new Anvilback(AnvilbackModule.TYPE.entity(), helper.getLevel()) {
            @Override
            protected void registerGoals() {
            }
        };
        beast.setBeastLevel(3);
        beast.snapTo(helper.absoluteVec(at), 0, 0);
        beast.setYHeadRot(0);
        beast.setYBodyRot(0);
        helper.getLevel().addFreshEntity(beast);
        return beast;
    }

    /** Hits it with the main hand from this side, then moves the player back. */
    private static void hit(ServerPlayer player, Anvilback beast, Vec3 from, float damage) {
        Vec3 before = player.position();
        player.setPos(beast.position().add(from));
        beast.hurtServer(player.level(), player.damageSources().playerAttack(player), damage);
        player.setPos(before);
    }

    private static <T extends AbstractArrow> T shoot(GameTestHelper helper, T projectile, Vec3 from) {
        projectile.setPos(helper.absoluteVec(MIDDLE.add(from)));
        projectile.shoot(-from.x, 0, -from.z, 1.5F, 0);
        helper.getLevel().addFreshEntity(projectile);
        return projectile;
    }

    private static void assertLoses(GameTestHelper helper, BeastEntity beast, float expected, Runnable hit) {
        float before = beast.getHealth();
        hit.run();
        assertNear(helper, before - beast.getHealth(), expected, "health lost");
    }

    private static void assertNear(GameTestHelper helper, float value, float expected, String name) {
        helper.assertTrue(Math.abs(value - expected) < 0.01F, name + ": expected " + expected + ", got " + value);
    }

    private static void assertHurt(GameTestHelper helper, ServerPlayer player, boolean hurt) {
        helper.assertValueEqual(player.getHealth() < player.getMaxHealth(), hurt, "player is hurt");
    }
}
