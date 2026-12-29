package dev.spellbeasts.test;

import static dev.spellbeasts.test.Arena.CENTRE;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.clinger.Clinger;
import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.ModItems;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

/** The Clinger's fight and power, as {@code docs/FIGHTS.md} and {@code docs/POWERS.md} describe them. */
public final class ClingerTests {
    private static final Attack DROP = Arena.attack(ClingerModule.TYPE, "drop");
    private static final Attack LEAP = Arena.attack(ClingerModule.TYPE, "leap");
    private static final Attack ARM_LASH = Arena.attack(ClingerModule.TYPE, "arm_lash");
    private static final Attack CLING = Arena.attack(ClingerModule.TYPE, "cling");

    // The fight

    /** Leaps, holds on, squeezes six times, and lets go after 200 ticks. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 300)
    public void leapsHoldsOnAndSqueezes(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Clinger clinger = Arena.hunter(helper, ClingerModule.TYPE, player, CENTRE.add(0, 0, -6));
        Poses.attack(clinger, LEAP);
        long start = helper.getTick();
        int[] hits = {0};
        int[] held = {0};
        helper.onEachTick(() -> {
            if (player.getHealth() < 20) {
                hits[0]++;
                helper.assertValueEqual(player.getHealth(), 17.5F, "health after one hit");
                helper.assertTrue(helper.getTick() - start >= LEAP.windUp(), "It hit during the wind-up");
                player.setHealth(20);
                // The game protects whoever was just hurt, and this player's own clock doesn't run.
                player.damageCooldownTime = 0;
            }
            if (clinger.host() == player && clinger.currentAttack() == CLING) {
                held[0]++;
                helper.assertTrue(held[0] < 2 || clinger.position().distanceTo(player.position()) < 0.7, "It should be on the back");
            }
        });
        helper.runAfterDelay(290, () -> {
            helper.assertValueEqual(hits[0], 7, "hits: the leap and six squeezes");
            helper.assertTrue(Math.abs(held[0] - CLING.length()) <= 2, "It held on for " + held[0] + " ticks and not 200");
            helper.assertTrue(clinger.host() == null || helper.getTick() - start > 270, "It should have let go");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void onlyOthersCanHitItWhileItHoldsOn(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        ServerPlayer friend = Fixtures.player(helper, CENTRE.add(-5, 0, 0));
        Clinger clinger = clingTo(helper, player);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(clinger.host() == player, "It should hold the player");
            clinger.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 5);
            helper.assertValueEqual(clinger.getHealth(), clinger.getMaxHealth(), "health after the host's blow");
            clinger.hurtServer(helper.getLevel(), friend.damageSources().playerAttack(friend), 5);
            helper.assertTrue(clinger.getHealth() < clinger.getMaxHealth(), "A friend's blow should count");
            helper.assertTrue(clinger.host() == player, "It holds on when it is hit");
            Fixtures.leave(player);
            Fixtures.leave(friend);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 120)
    public void aWallKnocksItOff(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Clinger clinger = clingTo(helper, player);
        helper.runAfterDelay(36, () -> {
            // What the player's own game reports when it runs against a wall.
            player.horizontalCollision = true;
            player.setOnGround(true);
        });
        helper.runAfterDelay(39, () -> {
            helper.assertTrue(clinger.host() == player, "Brushing along a wall isn't enough");
            player.setOnGround(false);
        });
        helper.runAfterDelay(42, () -> {
            helper.assertTrue(clinger.host() == null && clinger.isOpen(), "It should be off and open");
            helper.assertFalse(clinger.noPhysics, "It must not fall through the floor");
        });
        helper.runAfterDelay(90, () -> helper.assertTrue(clinger.isOpen(), "It should still be open"));
        helper.runAfterDelay(104, () -> {
            helper.assertFalse(clinger.isOpen(), "60 ticks should be over");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void waterKnocksItOff(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Clinger clinger = clingTo(helper, player);
        // Only a player who ticks notices the water.
        helper.onEachTick(() -> {
            if (helper.getTick() > 36 && !player.isRemoved()) {
                player.doTick();
            }
        });
        helper.runAfterDelay(36, () -> helper.setBlock(BlockPos.containing(CENTRE), Blocks.WATER));
        helper.runAfterDelay(42, () -> {
            helper.assertTrue(clinger.host() == null && clinger.isOpen(), "It should be off and open");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Whatever takes the host away, it must not stay a ghost without gravity that nobody can push. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void letsGoOfWhoLogsOutOrDies(GameTestHelper helper) {
        ServerPlayer leaves = Arena.enter(helper);
        ServerPlayer dies = Fixtures.player(helper, CENTRE.add(8, 0, 0));
        Clinger first = clingTo(helper, leaves);
        Clinger second = clingTo(helper, dies);
        helper.runAfterDelay(36, () -> {
            helper.assertTrue(first.host() == leaves && second.host() == dies, "Both should be held");
            Fixtures.leave(leaves);
            dies.kill(helper.getLevel());
        });
        helper.runAfterDelay(40, () -> {
            for (Clinger clinger : List.of(first, second)) {
                helper.assertTrue(clinger.host() == null && clinger.currentAttack() != CLING, "It should have let go");
                helper.assertFalse(clinger.noPhysics || clinger.isNoGravity(), "It should be solid again");
            }
            Fixtures.leave(dies);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void steppingAsideDodgesTheLeap(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Clinger clinger = Arena.hunter(helper, ClingerModule.TYPE, player, CENTRE.add(0, 0, -6));
        Poses.attack(clinger, LEAP);
        long start = helper.getTick();
        helper.onEachTick(() -> stepAside(helper, player, LEAP, helper.getTick() - start));
        helper.runAfterDelay(LEAP.windUp() + LEAP.active() + 3, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after stepping aside");
            helper.assertTrue(clinger.host() == null, "It should have missed");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void aShieldStopsTheLeap(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
        player.snapTo(player.getX(), player.getY(), player.getZ(), 180, 0);
        player.setYHeadRot(180);
        player.startUsingItem(InteractionHand.MAIN_HAND);
        helper.onEachTick(player::doTick);
        Clinger clinger = Arena.hunter(helper, ClingerModule.TYPE, player, CENTRE.add(0, 0, -6));
        helper.runAfterDelay(8, () -> Poses.attack(clinger, LEAP));
        helper.runAfterDelay(8 + LEAP.windUp() + LEAP.active() + 3, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health behind the shield");
            helper.assertTrue(clinger.host() == null, "It can't hold on to a shield");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 40)
    public void lashesWhoStandsClose(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Clinger clinger = Arena.hunter(helper, ClingerModule.TYPE, player, CENTRE.add(0, 0, -2.5));
        Poses.attack(clinger, ARM_LASH);
        long start = helper.getTick();
        helper.onEachTick(() -> helper.assertTrue(player.getHealth() == 20 || helper.getTick() - start >= ARM_LASH.windUp(), "It hit too soon"));
        helper.runAfterDelay(ARM_LASH.length() - 1, () -> {
            helper.assertValueEqual(player.getHealth(), 15F, "health after the lash");
            helper.assertTrue(clinger.host() == null, "A lash doesn't hold on");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Under a ceiling it climbs up by itself, hangs there, and falls on the player. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 300)
    public void dropsFromTheCeiling(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        ceiling(helper);
        Clinger clinger = Arena.hunter(helper, ClingerModule.TYPE, player, CENTRE.add(-7, 0, 0));
        long[] hung = {0};
        helper.onEachTick(() -> {
            long now = helper.getTick();
            if (hung[0] == 0 && clinger.currentAttack() == DROP) {
                hung[0] = now;
            }
            if (hung[0] > 0 && now - hung[0] > 2 && now - hung[0] < DROP.windUp()) {
                helper.assertTrue(helper.relativeVec(clinger.position()).y > 4.5, "It should hang from the ceiling");
                helper.assertValueEqual(player.getHealth(), 20F, "health while it hangs there");
            }
            if (clinger.host() == player) {
                helper.assertTrue(hung[0] > 0 && now - hung[0] >= DROP.windUp(), "It should have come from above");
                helper.assertValueEqual(player.getHealth(), 17.5F, "health after the drop");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 300)
    public void steppingAsideDodgesTheDrop(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        ceiling(helper);
        Clinger clinger = Arena.hunter(helper, ClingerModule.TYPE, player, CENTRE.add(-7, 0, 0));
        long[] hung = {0};
        helper.onEachTick(() -> {
            long now = helper.getTick();
            if (hung[0] == 0 && clinger.currentAttack() == DROP) {
                hung[0] = now;
            }
            if (hung[0] > 0) {
                stepAside(helper, player, DROP, now - hung[0]);
            }
            if (hung[0] > 0 && now - hung[0] == DROP.windUp() + DROP.active() + 3) {
                helper.assertValueEqual(player.getHealth(), 20F, "health after stepping aside");
                helper.assertTrue(clinger.host() == null && clinger.onGround(), "It should have hit the floor");
                helper.assertValueEqual(clinger.getHealth(), clinger.getMaxHealth(), "its health after the fall");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 420)
    public void aWeakOneOnlyLeaps(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        ceiling(helper);
        Clinger clinger = Arena.hunter(helper, ClingerModule.TYPE, player, CENTRE.add(-7, 0, 0));
        clinger.setHealth(clinger.getMaxHealth() / 5);
        Set<Attack> seen = new HashSet<>();
        helper.onEachTick(() -> {
            player.setHealth(20);
            if (clinger.currentAttack() != null) {
                seen.add(clinger.currentAttack());
            }
        });
        helper.runAfterDelay(400, () -> {
            helper.assertValueEqual(seen, Set.of(LEAP, CLING), "attacks of a weak one");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE)
    public void leavesLeatherAndString(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Arena.checkDrops(helper, player, ClingerModule.TYPE, Items.LEATHER, 1);
        Arena.checkDrops(helper, player, ClingerModule.TYPE, Items.STRING, 2);
        Fixtures.leave(player);
        helper.succeed();
    }

    // The power

    @GameTest(maxTicks = 100)
    public void slowsForTwoSeconds(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holder(helper, Items.IRON_SWORD, 3);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, Fixtures.middleBlock().east(2));
        double before = golem.getAttributeValue(Attributes.MOVEMENT_SPEED);
        DamageSource blow = player.damageSources().playerAttack(player);
        golem.hurtServer(helper.getLevel(), blow, 1);
        assertNear(helper, golem.getAttributeValue(Attributes.MOVEMENT_SPEED), before * 0.82, "speed after a hit at level III");
        // A second hit starts the two seconds again.
        helper.runAfterDelay(25, () -> golem.hurtServer(helper.getLevel(), blow, 1));
        helper.runAfterDelay(60, () ->
                assertNear(helper, golem.getAttributeValue(Attributes.MOVEMENT_SPEED), before * 0.82, "speed 35 ticks after the second hit"));
        helper.runAfterDelay(68, () -> {
            assertNear(helper, golem.getAttributeValue(Attributes.MOVEMENT_SPEED), before, "speed in the end");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void minedBlocksGoIntoTheInventory(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holder(helper, Items.IRON_PICKAXE, 1);
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(5, 1, 4)));
        helper.assertValueEqual(player.getInventory().countItem(Items.COBBLESTONE), 1, "cobblestone in the inventory");
        helper.assertValueEqual(Fixtures.count(helper, Items.COBBLESTONE), 0, "cobblestone on the ground");
        fill(player);
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(5, 1, 5)));
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(5, 1, 3)));
        helper.assertValueEqual(player.getInventory().countItem(Items.COBBLESTONE) + Fixtures.count(helper, Items.COBBLESTONE), 3,
                "cobblestone in all");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 40)
    public void armourIsHarderAndStaysOn(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        player.setItemSlot(EquipmentSlot.CHEST, Fixtures.with(Items.LEATHER_CHESTPLATE, ClingerModule.TYPE, 3));
        Slot chest = player.inventoryMenu.slots.stream()
                .filter(slot -> slot.getItem() == player.getItemBySlot(EquipmentSlot.CHEST)).findFirst().orElseThrow();
        helper.assertFalse(chest.mayPickup(player), "It can't be taken off");
        helper.runAfterDelay(20, () -> {
            // Nothing ticks this player, so the game never counts the leather itself.
            assertNear(helper, player.getAttributeValue(Attributes.ARMOR), 1.5, "armour from the Clinger at level III");
            BeastItems.remove(player.getItemBySlot(EquipmentSlot.CHEST), ClingerModule.TYPE.id());
            helper.assertTrue(chest.mayPickup(player), "Without the Clinger it comes off");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Thrown away it comes back into the same hand. With no room for it, it falls down like any item. Never both, never neither. */
    @GameTest
    public void cannotBeThrownAway(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holder(helper, Items.IRON_SWORD, 2);
        player.getInventory().setSelectedSlot(4);
        player.getInventory().setItem(4, player.getInventory().removeItemNoUpdate(0));
        player.drop(true);
        helper.assertTrue(player.getMainHandItem().is(Items.IRON_SWORD), "It should be back in the hand");
        helper.assertValueEqual(swords(helper, player), 1, "swords");
        helper.assertValueEqual(Fixtures.count(helper, Items.IRON_SWORD), 0, "swords on the ground");
        player.containerMenu.setCarried(player.getInventory().removeItemNoUpdate(4));
        fill(player);
        ItemStack carried = player.containerMenu.getCarried();
        player.containerMenu.setCarried(ItemStack.EMPTY);
        player.drop(carried, true, net.minecraft.util.Prediction.SERVER_ONLY);
        helper.assertValueEqual(swords(helper, player), 1, "swords when the inventory is full");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void chestsRefuseIt(GameTestHelper helper) {
        ItemStack held = Fixtures.with(Items.IRON_SWORD, ClingerModule.TYPE, 1);
        Slot chest = new Slot(new SimpleContainer(1), 0, 0, 0, Slot.Section.CONTAINER);
        Slot smithing = new Slot(new SimpleContainer(1), 0, 0, 0, Slot.Section.INPUT);
        helper.assertFalse(chest.mayPlace(held), "A chest should refuse it");
        helper.assertTrue(smithing.mayPlace(held), "A workbench gives it back, so it may take it");
        helper.assertTrue(chest.mayPlace(new ItemStack(Items.IRON_SWORD)), "Other items are none of its business");
        helper.succeed();
    }

    /** Dies, logs out while dead, comes back: the held items are in their places, once, and nothing broke out. */
    @GameTest
    public void staysThroughDeath(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holder(helper, Items.IRON_SWORD, 7);
        player.setItemSlot(EquipmentSlot.CHEST, Fixtures.with(Items.IRON_CHESTPLATE, ClingerModule.TYPE, 2));
        player.getInventory().setItem(20, new ItemStack(Items.DIAMOND, 5));
        player.kill(helper.getLevel());
        helper.assertValueEqual(Fixtures.count(helper, Items.DIAMOND), 5, "diamonds on the ground");
        helper.assertValueEqual(Fixtures.count(helper, Items.IRON_SWORD) + Fixtures.count(helper, Items.IRON_CHESTPLATE), 0, "held items on the ground");
        helper.assertTrue(clingers(helper).isEmpty(), "It never breaks out");

        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, player.registryAccess());
        player.saveWithoutId(saved);
        CompoundTag data = saved.buildResult();
        Fixtures.leave(player);
        ServerPlayer again = Fixtures.player(helper, Fixtures.MIDDLE);
        again.load(TagValueInput.create(ProblemReporter.DISCARDING, again.registryAccess(), data));
        ServerPlayer back = helper.getLevel().getServer().getPlayerList().respawn(again, false, Entity.RemovalReason.KILLED);

        helper.assertValueEqual(BeastItems.level(back.getInventory().getItem(0), ClingerModule.TYPE.id()), 7, "level of the sword's Clinger");
        helper.assertTrue(back.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE), "The chestplate should be on");
        helper.assertValueEqual(swords(helper, back), 1, "swords");
        Fixtures.leave(back);
        helper.succeed();
    }

    /** Ten seconds in a row; nine and a break don't count. Then the item is free and the Clinger stands there, wild. */
    @GameTest(maxTicks = 500)
    public void burningFreesTheItem(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holder(helper, Items.IRON_SWORD, 4);
        player.setRemainingFireTicks(10000);
        helper.onEachTick(() -> player.setHealth(20));
        helper.runAfterDelay(180, player::clearFire);
        helper.runAfterDelay(195, () -> player.setRemainingFireTicks(10000));
        helper.runAfterDelay(385, () -> helper.assertTrue(BeastItems.hasBeasts(player.getMainHandItem()), "The break should have started it over"));
        helper.runAfterDelay(425, () -> {
            helper.assertFalse(BeastItems.hasBeasts(player.getMainHandItem()), "The sword should be free");
            helper.assertTrue(player.getMainHandItem().is(Items.IRON_SWORD) && !player.isOnFire(), "The player keeps the sword and stops burning");
            List<Clinger> wild = clingers(helper);
            helper.assertValueEqual(wild.size(), 1, "wild Clingers");
            helper.assertValueEqual(wild.getFirst().beastLevel(), 4, "level of the wild one");
            wild.getFirst().discard();
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** No power works in an item that an Anvilback keeps from breaking, but nobody may be stuck with it. */
    @GameTest(maxTicks = 300)
    public void burningFreesAWornOutItem(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holder(helper, Items.IRON_SWORD, 4);
        ItemStack sword = player.getMainHandItem();
        BeastItems.put(sword, new BoundBeast(AnvilbackModule.TYPE, 1));
        sword.setDamageValue(sword.getMaxDamage());
        player.setRemainingFireTicks(10000);
        helper.onEachTick(() -> player.setHealth(20));
        helper.runAfterDelay(225, () -> {
            helper.assertValueEqual(BeastItems.level(sword, ClingerModule.TYPE.id()), 0, "level of the Clinger in the sword");
            helper.assertValueEqual(BeastItems.level(sword, AnvilbackModule.TYPE.id()), 1, "level of the Anvilback in the sword");
            clingers(helper).forEach(Entity::discard);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void anOperatorCanFreeIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holder(helper, Items.IRON_SWORD, 4);
        var server = helper.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withEntity(player), "spellbeasts unbind");
        helper.assertFalse(BeastItems.hasBeasts(player.getMainHandItem()), "The sword should be free");
        helper.assertValueEqual(player.getInventory().countItem(ModItems.BEAST_BOOK), 1, "books with the Clinger");
        Fixtures.leave(player);
        helper.succeed();
    }

    // Helpers

    /** Lets one leap at the player, so that it holds on about 25 ticks later. */
    private static Clinger clingTo(GameTestHelper helper, ServerPlayer player) {
        Clinger clinger = Arena.hunter(helper, ClingerModule.TYPE, player, helper.relativeVec(player.position()).add(0, 0, -4));
        Poses.attack(clinger, LEAP);
        return clinger;
    }

    /**
     * One tick of walking to the side, which begins at the moment the aim is fixed. Call it every tick. It plans nothing
     * itself: a test that plans something while its planned steps run can crash the server.
     */
    private static void stepAside(GameTestHelper helper, ServerPlayer player, Attack attack, long attackTick) {
        long steps = Math.clamp(attackTick - (attack.windUp() - 6), 0, 12);
        Arena.stand(helper, player, CENTRE.add(steps * 0.215, 0, 0));
    }

    /** Five blocks over the player's feet. */
    private static void ceiling(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 7, 0, 23, 7, 23).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
    }

    private static ServerPlayer holder(GameTestHelper helper, Item item, int level) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        player.setItemInHand(InteractionHand.MAIN_HAND, Fixtures.with(item, ClingerModule.TYPE, level));
        return player;
    }

    /** Leaves no room for anything new, except on stacks that are there already. */
    private static void fill(ServerPlayer player) {
        for (int slot = 0; slot < 36; slot++) {
            if (player.getInventory().getItem(slot).isEmpty()) {
                player.getInventory().setItem(slot, new ItemStack(Items.IRON_HOE));
            }
        }
    }

    /** Everywhere: in the inventory and on the ground. */
    private static int swords(GameTestHelper helper, ServerPlayer player) {
        return player.getInventory().countItem(Items.IRON_SWORD) + Fixtures.count(helper, Items.IRON_SWORD);
    }

    private static List<Clinger> clingers(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(Clinger.class, helper.getBounds().inflate(1), BeastEntity::isAlive);
    }

    private static void assertNear(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 0.001, what + " is " + actual + " and not " + expected);
    }
}
