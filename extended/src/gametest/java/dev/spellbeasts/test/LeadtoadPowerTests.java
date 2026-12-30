package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.leadtoad.LeadtoadModule;
import dev.spellbeasts.power.PowerEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What the Leadtoad does in items. At level III unless a test says otherwise. */
public final class LeadtoadPowerTests {
    /** Top of the column that the shaft goes through. The player stands on it. */
    private static final BlockPos TOP = new BlockPos(4, 6, 4);

    // Melee and ranged

    @GameTest
    public void aHitDragsEnemiesIntoAPile(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holding(helper, Items.IRON_SWORD, 3);
        Mob target = mob(helper, EntityTypes.RAVAGER, 0, 0);
        Mob husk = mob(helper, EntityTypes.HUSK, 3, 0);
        Mob far = mob(helper, EntityTypes.HUSK, 3, 3.5);
        Mob cow = mob(helper, EntityTypes.COW, 0, 3);
        BeastEntity wolf = Fixtures.beast(helper, EmberwolfModule.TYPE, 3, MIDDLE.add(-3, 0, 0));
        wolf.setTarget(player);
        target.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
        // From 3 blocks away to 1, and a wild beast a third of that.
        assertSpeed(helper, husk, -2 / 7.0);
        assertSpeed(helper, wolf, 2 / 21.0);
        assertSpeed(helper, far, 0);
        assertSpeed(helper, cow, 0);
        husk.setDeltaMovement(Vec3.ZERO);
        target.damageCooldownTime = 0;
        target.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
        assertSpeed(helper, husk, 0);
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Real, charged blows with a mace by a player who has fallen this far. */
    @GameTest
    public void aSmashIsHeavierWithEveryBlock(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, -2));
        Mob golem = mob(helper, EntityTypes.IRON_GOLEM, 0, 0);
        ItemStack plain = new ItemStack(Items.MACE);
        ItemStack heavy = ExtendedFixtures.with(Items.MACE, LeadtoadModule.TYPE, 3);
        assertMore(helper, smash(player, golem, plain, 0), smash(player, golem, heavy, 0), 0, "from the ground");
        assertMore(helper, smash(player, golem, plain, 4), smash(player, golem, heavy, 4), 3.6F, "after 4 blocks");
        assertMore(helper, smash(player, golem, plain, 30), smash(player, golem, heavy, 30), 20, "after 30 blocks, at the limit");
        for (ItemStack mace : new ItemStack[] {plain, heavy}) {
            mace.enchant(player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.DENSITY), 5);
        }
        assertMore(helper, smash(player, golem, plain, 4), smash(player, golem, heavy, 4), 3.6F, "on top of Density");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Strikes the golem out of a fall and returns what it lost. */
    private static float smash(ServerPlayer player, Mob golem, ItemStack mace, double fallen) {
        player.setItemInHand(InteractionHand.MAIN_HAND, mace);
        // A blow needs time to charge after the last one, and the most with a mace.
        Fixtures.tick(player, 60);
        golem.damageCooldownTime = 0;
        golem.setHealth(golem.getMaxHealth());
        player.fallDistance = fallen;
        player.attack(golem);
        return golem.getMaxHealth() - golem.getHealth();
    }

    private static void assertMore(GameTestHelper helper, float plain, float heavy, float expected, String when) {
        helper.assertTrue(plain > 0 && Math.abs(heavy - plain - expected) < 0.01F,
                "Smash " + when + ": " + plain + " without a toad and " + heavy + " with one, expected " + expected + " more");
    }

    @GameTest(maxTicks = 25)
    public void anArrowBringsDownWhatFlies(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holding(helper, Items.BOW, 3);
        Mob blaze = helper.spawnWithNoFreeWill(EntityTypes.BLAZE, MIDDLE.add(0, 4, 0));
        // It hangs in the air by itself.
        blaze.setNoGravity(true);
        helper.runAfterDelay(3, () -> {
            helper.assertFalse(blaze.onGround(), "It should fly");
            Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), player.getMainHandItem());
            blaze.hurtServer(helper.getLevel(), player.damageSources().arrow(arrow, player), 1);
        });
        // It may struggle upwards to get above the player, so it takes 8 to 14 ticks. By itself it would stay up.
        helper.succeedWhen(() -> {
            // Without gravity the game doesn't notice that it stands on the ground.
            double height = helper.relativeVec(blaze.position()).y - MIDDLE.y;
            helper.assertTrue(height < 0.1, "It should be down, but is " + height + " blocks up");
            Fixtures.leave(player);
        });
    }

    // Guard

    @GameTest
    public void aBlockedCreatureIsSlammedDown(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holding(helper, Items.SHIELD, 3);
        Mob attacker = angryGolem(helper, player, 0, 0);
        Mob beside = angryGolem(helper, player, 1.6, 0);
        Mob far = angryGolem(helper, player, 0, 3.4);
        PowerEvents.onGuard(player, player.getMainHandItem(), attacker);
        assertLost(helper, attacker, 4);
        assertLost(helper, beside, 4);
        assertLost(helper, far, 0);
        helper.assertTrue(attacker.getDeltaMovement().y < -0.5, "It should be pressed down");
        beside.damageCooldownTime = 0;
        PowerEvents.onGuard(player, player.getMainHandItem(), beside);
        assertLost(helper, beside, 4);
        Fixtures.leave(player);
        helper.succeed();
    }

    // Tools

    @GameTest
    public void sneakingAndUsingSinksAShaft(GameTestHelper helper) {
        ServerPlayer player = digger(helper, 2);
        InteractionResult result = use(helper, player, TOP);
        helper.assertTrue(result.consumesAction(), "It should count as a use");
        assertColumn(helper, 2);
        Vec3 at = helper.relativeVec(player.position());
        helper.assertTrue(Math.abs(at.x - 4.5) < 0.001 && Math.abs(at.z - 4.5) < 0.001, "The player should stand over the middle, not at " + at);
        // The way down, all at once.
        player.setPos(helper.absoluteVec(new Vec3(4.5, 3, 4.5)));
        player.causeFallDamage(30, 1, player.damageSources().fall());
        helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health after the fall");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void aShaftStopsAboveLavaAndCaves(GameTestHelper helper) {
        // 4 blocks deep at most, which break at once.
        ServerPlayer player = digger(helper, 2);
        helper.setBlock(TOP.below(2).east(), Blocks.LAVA);
        use(helper, player, TOP);
        assertColumn(helper, 4);
        fill(helper);
        helper.setBlock(TOP.below(3), Blocks.AIR);
        stand(helper, player);
        use(helper, player, TOP);
        helper.assertBlockPresent(Blocks.STONE, TOP.below(2));
        helper.assertBlockPresent(Blocks.AIR, TOP.below());
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void aShaftStopsAtWhatMustStay(GameTestHelper helper) {
        ServerPlayer player = digger(helper, 2);
        for (Block block : new Block[] {Blocks.CHEST, Blocks.BEDROCK, Blocks.OBSIDIAN}) {
            fill(helper);
            helper.setBlock(TOP.below(2), block);
            stand(helper, player);
            use(helper, player, TOP);
            helper.assertBlockPresent(block, TOP.below(2));
            helper.assertBlockPresent(Blocks.AIR, TOP.below());
        }
        // Loose gravel over a hole.
        fill(helper);
        helper.setBlock(TOP.below(3), Blocks.AIR);
        helper.setBlock(TOP.below(2), Blocks.GRAVEL);
        stand(helper, player);
        use(helper, player, TOP);
        helper.assertBlockPresent(Blocks.STONE, TOP.below());
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void noShaftWithoutSneakingBesideThePlayerOrWithABlockToPlace(GameTestHelper helper) {
        ServerPlayer player = digger(helper, 2);
        player.setShiftKeyDown(false);
        use(helper, player, TOP);
        assertColumn(helper, 6);
        player.setShiftKeyDown(true);
        use(helper, player, TOP.east());
        helper.assertBlockPresent(Blocks.STONE, TOP.east());
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
        use(helper, player, TOP);
        assertColumn(helper, 6);
        Fixtures.leave(player);
        helper.succeed();
    }

    // Armour

    @GameTest(maxTicks = 80)
    public void sneakingInTheAirPoundsTheGround(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 3, 0));
        player.setItemSlot(EquipmentSlot.CHEST, ExtendedFixtures.with(Items.LEATHER_CHESTPLATE, LeadtoadModule.TYPE, 3));
        Mob near = angryGolem(helper, player, 2.5, 0);
        Mob far = angryGolem(helper, player, 0, 3.4);
        player.setOnGround(true);
        sneak(player);
        helper.assertTrue(player.getDeltaMovement().y > -1, "Not from the ground");
        player.setOnGround(false);
        sneak(player);
        helper.assertTrue(player.getDeltaMovement().y < -1, "It should pull the player down");
        player.setDeltaMovement(Vec3.ZERO);
        sneak(player);
        helper.assertTrue(player.getDeltaMovement().y > -1, "Only once in the air");
        player.setPos(helper.absoluteVec(MIDDLE));
        player.causeFallDamage(30, 1, player.damageSources().fall());
        helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health after the drop");
        player.setOnGround(true);
        helper.runAfterDelay(2, () -> {
            assertLost(helper, near, 3);
            assertLost(helper, far, 0);
            // Too soon.
            player.setOnGround(false);
            sneak(player);
            helper.assertTrue(player.getDeltaMovement().y > -1, "It should rest");
        });
        helper.runAfterDelay(45, () -> {
            sneak(player);
            helper.assertTrue(player.getDeltaMovement().y < -1, "It should work again");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void noPoundAboveLava(GameTestHelper helper) {
        Fixtures.floor(helper);
        helper.setBlock(4, 1, 4, Blocks.LAVA);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4.5, 5, 4.5));
        player.setItemSlot(EquipmentSlot.CHEST, ExtendedFixtures.with(Items.LEATHER_CHESTPLATE, LeadtoadModule.TYPE, 3));
        player.setOnGround(false);
        sneak(player);
        helper.assertTrue(player.getDeltaMovement().y > -1, "It must not pull the player into lava");
        helper.setBlock(4, 1, 4, Blocks.STONE);
        sneak(player);
        helper.assertTrue(player.getDeltaMovement().y < -1, "That should not have cost the pause");
        Fixtures.leave(player);
        helper.succeed();
    }

    // Tools for these tests

    /** Lets go of the sneak key and presses it, as a client reports it. */
    private static void sneak(ServerPlayer player) {
        for (boolean down : new boolean[] {false, true}) {
            player.connection.handlePlayerInput(new ServerboundPlayerInputPacket(new Input(false, false, false, false, false, down, false)));
        }
    }

    private static ServerPlayer holding(GameTestHelper helper, Item item, int level) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, -2));
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(item, LeadtoadModule.TYPE, level));
        return player;
    }

    private static Mob mob(GameTestHelper helper, EntityType<? extends Mob> type, double x, double z) {
        Mob mob = helper.spawnWithNoFreeWill(type, MIDDLE.add(x, 0, z));
        mob.setOnGround(true);
        return mob;
    }

    /** An enemy without armour. */
    private static Mob angryGolem(GameTestHelper helper, ServerPlayer player, double x, double z) {
        Mob golem = mob(helper, EntityTypes.IRON_GOLEM, x, z);
        golem.setTarget(player);
        return golem;
    }

    /** A sneaking player with a pickaxe on a block of stone, 3 x 3 wide. */
    private static ServerPlayer digger(GameTestHelper helper, int level) {
        fill(helper);
        ServerPlayer player = holding(helper, Items.IRON_PICKAXE, level);
        player.setShiftKeyDown(true);
        stand(helper, player);
        return player;
    }

    private static void stand(GameTestHelper helper, ServerPlayer player) {
        player.setPos(helper.absoluteVec(new Vec3(4.3, TOP.getY() + 1, 4.3)));
        player.setOnGround(true);
    }

    private static void fill(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(TOP.offset(-1, 1 - TOP.getY(), -1), TOP.offset(1, 0, 1))) {
            helper.setBlock(pos.immutable(), Blocks.STONE);
        }
    }

    /** Uses the player's main hand on the top of this block, as the game does it. */
    private static InteractionResult use(GameTestHelper helper, ServerPlayer player, BlockPos block) {
        BlockPos pos = helper.absolutePos(block);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
        return player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    /** Checks that the middle still reaches exactly this high. */
    private static void assertColumn(GameTestHelper helper, int height) {
        for (int y = 1; y <= TOP.getY(); y++) {
            helper.assertBlockPresent(y <= height ? Blocks.STONE : Blocks.AIR, TOP.atY(y));
        }
    }

    /** Speed along x. */
    private static void assertSpeed(GameTestHelper helper, Mob mob, double expected) {
        double speed = mob.getDeltaMovement().x;
        helper.assertTrue(Math.abs(speed - expected) < 0.05, mob.getType() + ": expected " + expected + ", got " + speed);
    }

    private static void assertLost(GameTestHelper helper, Mob mob, float expected) {
        float lost = mob.getMaxHealth() - mob.getHealth();
        helper.assertTrue(Math.abs(lost - expected) < 0.01F, mob.getType() + " should have lost " + expected + ", not " + lost);
    }
}
