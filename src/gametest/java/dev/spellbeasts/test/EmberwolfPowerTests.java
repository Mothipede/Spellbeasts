package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfPower;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.power.PowerEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.Vec3;

/** What an Emberwolf does in each family of items, with the numbers of {@code docs/POWERS.md}. */
public final class EmberwolfPowerTests {

    // Melee and ranged

    @GameTest
    public void aBladeBurnsAndTheFireJumpsOnce(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_SWORD, 3);
        LivingEntity target = mob(helper, EntityTypes.HUSK, 0, 0);
        LivingEntity cow = mob(helper, EntityTypes.COW, 1, 0);
        LivingEntity near = mob(helper, EntityTypes.HUSK, 2, 0);
        LivingEntity second = mob(helper, EntityTypes.HUSK, 0, 3);
        blow(player, target, 1);
        helper.assertValueEqual(target.getRemainingFireTicks(), 120, "ticks of fire at level III");
        helper.assertFalse(near.isOnFire(), "The fire waits until the target dies");
        blow(player, target, 1000);
        helper.assertValueEqual(near.getRemainingFireTicks(), 120, "ticks of fire on the nearest hostile mob");
        helper.assertFalse(cow.isOnFire(), "A cow is no enemy");
        helper.assertFalse(second.isOnFire(), "It jumps to one mob only");
        done(helper, player);
    }

    @GameTest(maxTicks = 60)
    public void theFireAlsoJumpsWhenTheTargetBurnsToDeath(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_SWORD, 1);
        LivingEntity target = mob(helper, EntityTypes.HUSK, 0, 0);
        LivingEntity near = mob(helper, EntityTypes.HUSK, 3, 0);
        blow(player, target, 1);
        target.setHealth(0.5F);
        helper.succeedWhen(() -> {
            helper.assertFalse(target.isAlive(), "It should burn to death");
            helper.assertTrue(near.isOnFire(), "The fire should have jumped");
            helper.assertTrue(target.getLastHurtByPlayer() == player, "It is still the player's kill");
            Fixtures.leave(player);
        });
    }

    @GameTest
    public void meatIsCooked(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_SWORD, 1);
        blow(player, mob(helper, EntityTypes.COW, 0, 0), 1000);
        helper.assertValueEqual(Fixtures.count(helper, Items.BEEF), 0, "raw beef");
        helper.assertTrue(Fixtures.count(helper, Items.COOKED_BEEF) > 0, "It should drop cooked beef");
        done(helper, player);
    }

    @GameTest
    public void arrowsBurnToo(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.BOW, 5);
        LivingEntity target = mob(helper, EntityTypes.HUSK, 0, 0);
        shoot(player, target, false);
        helper.assertValueEqual(target.getRemainingFireTicks(), 180, "ticks of fire at level V");
        done(helper, player);
    }

    // Tools

    @GameTest
    public void toolsSmeltOreAndSandButNotLogs(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_PICKAXE, 4);
        mine(helper, player, Blocks.IRON_ORE);
        helper.assertValueEqual(Fixtures.count(helper, Items.IRON_INGOT), 1, "ingots");
        mine(helper, player, Blocks.SAND);
        helper.assertValueEqual(Fixtures.count(helper, Items.GLASS), 1, "glass");
        mine(helper, player, Blocks.OAK_LOG);
        helper.assertValueEqual(Fixtures.count(helper, Items.OAK_LOG), 1, "logs");
        player.setShiftKeyDown(true);
        mine(helper, player, Blocks.IRON_ORE);
        helper.assertValueEqual(Fixtures.count(helper, Items.RAW_IRON), 1, "raw iron while sneaking");
        done(helper, player);
    }

    /** 200 ores each: the limits are so wide that a working table practically never fails. */
    @GameTest
    public void smeltingChances(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.NETHERITE_PICKAXE, 1);
        for (int i = 0; i < 200; i++) {
            mine(helper, player, Blocks.IRON_ORE);
        }
        int smelted = Fixtures.count(helper, Items.IRON_INGOT);
        helper.assertTrue(smelted > 50 && smelted < 110, "At level I about 80 of 200 should be smelted, not " + smelted);
        helper.assertValueEqual(Fixtures.count(helper, Items.RAW_IRON), 200 - smelted, "raw iron");
        BeastItems.put(player.getMainHandItem(), new BoundBeast(EmberwolfModule.TYPE, 7));
        for (int i = 0; i < 200; i++) {
            mine(helper, player, Blocks.IRON_ORE);
        }
        int extra = Fixtures.count(helper, Items.IRON_INGOT) - smelted - 200;
        helper.assertTrue(extra > 40 && extra < 100, "At level VII about 70 of 200 ores should give one more, not " + extra);
        done(helper, player);
    }

    // Guard and armour

    @GameTest
    public void shieldAndRodSetAlight(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.SHIELD, 3);
        LivingEntity husk = mob(helper, EntityTypes.HUSK, 0, 0);
        PowerEvents.onGuard(player, player.getMainHandItem(), husk);
        helper.assertValueEqual(husk.getRemainingFireTicks(), 80, "ticks of fire from a shield");
        LivingEntity hooked = mob(helper, EntityTypes.HUSK, 2, 0);
        PowerEvents.onGuard(player, Fixtures.with(Items.FISHING_ROD, EmberwolfModule.TYPE, 1), hooked);
        helper.assertValueEqual(hooked.getRemainingFireTicks(), 40, "ticks of fire from a rod");
        done(helper, player);
    }

    @GameTest(maxTicks = 80)
    public void armourBurnsAttackersEveryTwoSeconds(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemSlot(EquipmentSlot.CHEST, Fixtures.with(Items.IRON_CHESTPLATE, EmberwolfModule.TYPE, 3));
        LivingEntity first = mob(helper, EntityTypes.HUSK, 2, 0);
        LivingEntity second = mob(helper, EntityTypes.HUSK, 0, 2);
        player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(first), 1);
        helper.assertValueEqual(first.getRemainingFireTicks(), 80, "ticks of fire at level III");
        // The game protects a player for a moment after each hit, so wait for that.
        helper.runAfterDelay(25, () -> {
            player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(second), 1);
            helper.assertFalse(second.isOnFire(), "Two seconds aren't over");
        });
        helper.runAfterDelay(50, () -> {
            player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(second), 1);
            helper.assertTrue(second.isOnFire(), "Two seconds are over");
            done(helper, player);
        });
    }

    @GameTest
    public void heatLiftsAnElytra(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0.5, 4, 0.5));
        player.setItemSlot(EquipmentSlot.CHEST, Fixtures.with(Items.ELYTRA, EmberwolfModule.TYPE, 1));
        BlockPos below = Fixtures.middleBlock();
        helper.setBlock(below, Blocks.CAMPFIRE);
        player.setDeltaMovement(0.5, 0, 0);
        helper.assertFalse(EmberwolfPower.lift(player), "Not while falling");
        player.startFallFlying();
        helper.assertTrue(EmberwolfPower.lift(player), "A lit campfire should lift");
        helper.assertTrue(player.getDeltaMovement().distanceTo(new Vec3(0.5, 0.08, 0)) < 1E-6, "Movement: " + player.getDeltaMovement());
        for (int i = 0; i < 20; i++) {
            EmberwolfPower.lift(player);
        }
        helper.assertTrue(Math.abs(player.getDeltaMovement().y - 0.6) < 1E-6, "Never faster than 0.6");
        helper.setBlock(below, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        helper.assertFalse(EmberwolfPower.lift(player), "This campfire is out");
        helper.setBlock(below, Blocks.LAVA);
        helper.assertTrue(EmberwolfPower.lift(player), "Lava should lift");
        helper.setBlock(below.above(), Blocks.STONE);
        helper.assertFalse(EmberwolfPower.lift(player), "Stone keeps the heat in");
        done(helper, player);
    }

    // The pair and the book

    @GameTest
    public void thunderheadExplodesOnHeavyHits(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.BOW, 3);
        withStormheron(player.getMainHandItem(), 5);
        LivingEntity golem = mob(helper, EntityTypes.IRON_GOLEM, 0, 0);
        LivingEntity husk = mob(helper, EntityTypes.HUSK, 2, 0);
        LivingEntity cow = mob(helper, EntityTypes.COW, 0, 2);
        shoot(player, golem, false);
        helper.assertValueEqual(husk.getHealth(), husk.getMaxHealth(), "health of a husk after a weak shot");
        shoot(player, golem, true);
        float left = husk.getHealth();
        float lost = husk.getMaxHealth() - left;
        // 5 at the pair's lower level, less what the husk's own skin takes off.
        helper.assertTrue(lost > 4 && lost <= 5, "The husk lost " + lost);
        helper.assertValueEqual(cow.getHealth(), cow.getMaxHealth(), "health of a cow");
        shoot(player, golem, true);
        helper.assertValueEqual(husk.getHealth(), left, "health after a second shot within 3 seconds");
        done(helper, player);
    }

    @GameTest
    public void aMaceSmashIsHeavyToo(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.MACE, 1);
        withStormheron(player.getMainHandItem(), 1);
        LivingEntity golem = mob(helper, EntityTypes.IRON_GOLEM, 0, 0);
        LivingEntity husk = mob(helper, EntityTypes.HUSK, 2, 0);
        blow(player, golem, 5);
        helper.assertValueEqual(husk.getHealth(), husk.getMaxHealth(), "health of a husk after a blow from the ground");
        player.fallDistance = 3;
        blow(player, golem, 5);
        helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "The smash should explode");
        done(helper, player);
    }

    @GameTest(maxTicks = 200)
    public void aHelperBurnsTheOwnersTarget(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(-2, 0, -2));
        ItemStack book = Fixtures.with(ModItems.BEAST_BOOK, EmberwolfModule.TYPE, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        book.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        LivingEntity husk = mob(helper, EntityTypes.HUSK, 2, 2);
        player.setLastHurtMob(husk);
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.isOnFire(), "The wolf should have set it alight");
            helper.getEntities(EmberwolfModule.TYPE.entity()).forEach(BeastEntity::discard);
            Fixtures.leave(player);
        });
    }

    // Help

    /** A player who holds this item with an Emberwolf in it. */
    private static ServerPlayer holding(GameTestHelper helper, Item item, int level) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(-3, 0, -3));
        player.setItemInHand(InteractionHand.MAIN_HAND, Fixtures.with(item, EmberwolfModule.TYPE, level));
        return player;
    }

    private static void withStormheron(ItemStack stack, int level) {
        BeastItems.put(stack, new BoundBeast(Spellbeasts.id("stormheron"), level, false));
    }

    /** A mob without a will of its own, this far from the middle. */
    private static LivingEntity mob(GameTestHelper helper, EntityType<? extends Mob> type, int x, int z) {
        return helper.spawnWithNoFreeWill(type, Fixtures.middleBlock().offset(x, 0, z));
    }

    private static void blow(ServerPlayer player, LivingEntity target, float damage) {
        // Without the game's pause between two hits.
        target.damageCooldownTime = 0;
        target.hurtServer(player.level(), player.damageSources().playerAttack(player), damage);
    }

    /** Hits the target with an arrow from the bow in the player's hand. */
    private static void shoot(ServerPlayer player, LivingEntity target, boolean fullDraw) {
        Arrow arrow = new Arrow(player.level(), player, new ItemStack(Items.ARROW), player.getMainHandItem().copy());
        arrow.setCritArrow(fullDraw);
        target.damageCooldownTime = 0;
        target.hurtServer(player.level(), player.damageSources().arrow(arrow, player), 1);
    }

    private static void mine(GameTestHelper helper, ServerPlayer player, Block block) {
        helper.setBlock(Fixtures.middleBlock(), block);
        player.gameMode.destroyBlock(helper.absolutePos(Fixtures.middleBlock()));
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        Fixtures.leave(player);
        helper.succeed();
    }
}
