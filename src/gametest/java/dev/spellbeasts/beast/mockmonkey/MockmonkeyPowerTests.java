package dev.spellbeasts.beast.mockmonkey;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.power.PowerEvents;
import dev.spellbeasts.test.Fixtures;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.Vec3;

/** What the Mockmonkey does in items. */
public final class MockmonkeyPowerTests {
    private static final String ARENA = "spellbeasts_test:arena";
    /** At one end of the arena, looking south along it. */
    private static final Vec3 START = new Vec3(12.5, 2, 2.5);

    // The thrown weapon

    @GameTest(structure = ARENA, maxTicks = 60)
    public void aThrownSwordHitsThreeAndNeverLeavesTheHand(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_SWORD, 7);
        // As many powers as beasts: this one adds 1 damage to each blow.
        BeastItems.put(player.getMainHandItem(), new BoundBeast(RazorbackModule.TYPE, 1));
        ItemStack sword = player.getMainHandItem();
        List<Mob> row = new ArrayList<>();
        for (int z = 6; z <= 15; z += 3) {
            row.add(helper.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(12, 2, z)));
        }
        ThrownWeapon.throwFor(player);
        helper.assertValueEqual(helper.getEntities(MockmonkeyModule.THROWN_WEAPON).size(), 1, "swords in the air");
        helper.onEachTick(() -> helper.assertTrue(player.getMainHandItem() == sword, "The sword should stay in the hand"));
        helper.runAfterDelay(40, () -> {
            for (int i = 0; i < 3; i++) {
                // A cow has 10. An iron sword does 6, all of it at level VII, and the Razorback 1 more.
                helper.assertValueEqual(row.get(i).getHealth(), 3F, "health of cow " + (i + 1));
                helper.assertTrue(row.get(i).getLastHurtByPlayer() == player, "It is the player's hit");
            }
            helper.assertValueEqual(row.get(3).getHealth(), 10F, "health of the fourth cow");
            helper.assertValueEqual(sword.getDamageValue(), 3, "wear on the sword");
            helper.assertTrue(helper.getEntities(MockmonkeyModule.THROWN_WEAPON).isEmpty(), "It should be back");
            helper.assertTrue(player.getCooldowns().isOnCooldown(sword), "The sword should rest");
            ThrownWeapon.throwFor(player);
            helper.assertTrue(helper.getEntities(MockmonkeyModule.THROWN_WEAPON).isEmpty(), "It can't be thrown again yet");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void aThrowReachesAsFarAsItSaysAndStopsAtWalls(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_SWORD, 1);
        Mob near = helper.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(12, 2, 11));
        Mob far = helper.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(12, 2, 15));
        ThrownWeapon.throwFor(player);
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(near.getHealth() < 10, "9 blocks are within 10");
            helper.assertValueEqual(far.getHealth(), 10F, "health of the cow 13 blocks away");
            near.setHealth(10);
            BlockPos.betweenClosed(11, 2, 7, 13, 5, 7).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
            player.getCooldowns().removeCooldown(player.getCooldowns().getCooldownGroup(player.getMainHandItem()));
            Fixtures.tick(player, 20);
            ThrownWeapon.throwFor(player);
            helper.assertFalse(helper.getEntities(MockmonkeyModule.THROWN_WEAPON).isEmpty(), "It should fly again");
        });
        helper.runAfterDelay(55, () -> {
            helper.assertValueEqual(near.getHealth(), 10F, "health of the cow behind the wall");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 40)
    public void aHotThrowTakesABeast(GameTestHelper helper) {
        // It holds two.
        ServerPlayer player = holding(helper, Items.DIAMOND_SWORD, 3);
        BeastItems.heat(player.getMainHandItem(), helper.getLevel());
        BeastEntity beast = Fixtures.beast(helper, RazorbackModule.TYPE, 2, new Vec3(12.5, 2, 9));
        beast.setHealth(1);
        ThrownWeapon.throwFor(player);
        helper.succeedWhen(() -> {
            helper.assertValueEqual(BeastItems.level(player.getMainHandItem(), RazorbackModule.TYPE.id()), 2, "level of the beast in the sword");
            Fixtures.leave(player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 40)
    public void itVanishesWhenTheWeaponIsPutAwayOrThePlayerLeaves(GameTestHelper helper) {
        ServerPlayer switching = holding(helper, Items.IRON_SWORD, 7);
        ServerPlayer leaving = holding(helper, Items.IRON_SWORD, 7);
        Mob cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(12, 2, 14));
        ItemStack sword = switching.getMainHandItem();
        ThrownWeapon.throwFor(switching);
        ThrownWeapon.throwFor(leaving);
        helper.runAfterDelay(4, () -> {
            helper.assertValueEqual(helper.getEntities(MockmonkeyModule.THROWN_WEAPON).size(), 2, "swords in the air");
            switching.getInventory().setSelectedSlot(3);
            Fixtures.leave(leaving);
        });
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(helper.getEntities(MockmonkeyModule.THROWN_WEAPON).isEmpty(), "Both should be gone");
            helper.assertValueEqual(cow.getHealth(), 10F, "health of the cow");
            helper.assertTrue(switching.getInventory().getItem(0) == sword && sword.getCount() == 1, "The sword is where it was");
            helper.assertValueEqual(Fixtures.count(helper, Items.IRON_SWORD), 0, "swords on the ground");
            done(helper, switching);
        });
    }

    @GameTest(structure = ARENA)
    public void theServerChecksEveryThrow(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_SWORD, 3);
        player.setShiftKeyDown(false);
        helper.assertFalse(ThrownWeapon.canThrow(player), "Only while sneaking");
        player.setShiftKeyDown(true);
        helper.assertTrue(ThrownWeapon.canThrow(player), "Now it can");
        player.resetAttackStrengthTicker();
        helper.assertFalse(ThrownWeapon.canThrow(player), "Only when fully charged");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        Fixtures.tick(player, 20);
        helper.assertFalse(ThrownWeapon.canThrow(player), "Only with the beast");
        player.setItemInHand(InteractionHand.MAIN_HAND, Fixtures.with(Items.IRON_PICKAXE, MockmonkeyModule.TYPE, 3));
        Fixtures.tick(player, 40);
        helper.assertFalse(ThrownWeapon.canThrow(player), "Only a weapon");
        done(helper, player);
    }

    @GameTest(structure = ARENA, maxTicks = 40)
    public void aThrowSparesPets(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_SWORD, 3);
        Wolf pet = helper.spawnWithNoFreeWill(EntityTypes.WOLF, new BlockPos(12, 2, 6));
        pet.tame(player);
        Mob cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(12, 2, 9));
        ThrownWeapon.throwFor(player);
        helper.runAfterDelay(20, () -> {
            helper.assertValueEqual(pet.getHealth(), pet.getMaxHealth(), "health of the pet");
            helper.assertTrue(cow.getHealth() < 10, "It should fly past the pet");
            done(helper, player);
        });
    }

    // Ghost shots

    @GameTest(structure = ARENA, maxTicks = 60)
    public void ghostsFlyBesideAShot(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.BOW, 3);
        // Multishot sends three, but it is one shot.
        for (int i = 0; i < 3; i++) {
            shoot(player, arrow(player), 2);
        }
        List<GhostShot> ghosts = helper.getEntities(MockmonkeyModule.GHOST_SHOT);
        helper.assertValueEqual(ghosts.size(), 2, "ghosts at level III");
        helper.assertTrue(ghosts.get(0).getDeltaMovement().x * ghosts.get(1).getDeltaMovement().x < 0, "One on each side");
        helper.assertTrue(ghosts.stream().allMatch(ghost -> ghost.pickup == AbstractArrow.Pickup.DISALLOWED && !ghost.isTrident()), "Nothing to pick up");
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(helper.getEntities(MockmonkeyModule.GHOST_SHOT).isEmpty(), "They should vanish where they hit");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 40)
    public void ghostsDoTheirShareOnceAndSetOffNoBeasts(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.BOW, 3);
        BeastItems.put(player.getMainHandItem(), new BoundBeast(RazorbackModule.TYPE, 7));
        BeastItems.heat(player.getMainHandItem(), helper.getLevel());
        Mob ravager = helper.spawnWithNoFreeWill(EntityTypes.RAVAGER, new BlockPos(12, 2, 7));
        // All four on the same creature.
        ghosts(helper, player, 4, 0.5F);
        helper.runAfterDelay(5, () -> {
            // 3 blocks a tick for 2 each, a quarter more for the critical hit, and half of all that. It has lost a little speed.
            float lost = ravager.getMaxHealth() - ravager.getHealth();
            helper.assertTrue(lost > 3.6 && lost < 3.8, "They did " + lost + " damage");
            helper.assertFalse(ravager.isOnFire(), "A ghost isn't hot");
            helper.assertTrue(helper.getEntities(MockmonkeyModule.GHOST_SHOT).isEmpty(), "They should be gone");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 40)
    public void aGhostDoesAtMostTwenty(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.BOW, 3);
        Mob ravager = helper.spawnWithNoFreeWill(EntityTypes.RAVAGER, new BlockPos(12, 2, 7));
        ghosts(helper, player, 1, 50);
        helper.runAfterDelay(5, () -> {
            helper.assertValueEqual(ravager.getMaxHealth() - ravager.getHealth(), 20F, "damage");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 40)
    public void ghostsFlyThroughCalmAnimalsAndStopAtShells(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.BOW, 3);
        Mob cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(12, 2, 6));
        Mob shulker = helper.spawnWithNoFreeWill(EntityTypes.SHULKER, new BlockPos(12, 2, 9));
        ghosts(helper, player, 1, 0.5F);
        helper.runAfterDelay(8, () -> {
            helper.assertValueEqual(cow.getHealth(), cow.getMaxHealth(), "health of the cow");
            helper.assertValueEqual(shulker.getHealth(), shulker.getMaxHealth(), "health of the closed shulker");
            helper.assertTrue(helper.getEntities(MockmonkeyModule.GHOST_SHOT).isEmpty(), "It should have ended at the shulker");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 40)
    public void theDragonIsHitByGhostsAndThrows(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_SWORD, 7);
        EnderDragon dragon = new EnderDragon(EntityTypes.ENDER_DRAGON, helper.getLevel());
        dragon.setNoAi(true);
        Vec3 at = helper.absoluteVec(new Vec3(12.5, 2, 12.5));
        dragon.snapTo(at.x, at.y, at.z, 0, 0);
        // Without AI it doesn't move its parts itself. The head alone is in the way.
        for (EnderDragonPart part : dragon.getSubEntities()) {
            part.setPos(at.add(0, 4, 0));
        }
        dragon.getSubEntities()[0].setPos(at.add(0, 0.5, -4));
        helper.getLevel().addFreshEntity(dragon);
        ThrownWeapon.throwFor(player);
        float[] left = {0};
        helper.runAfterDelay(12, () -> {
            left[0] = dragon.getHealth();
            helper.assertValueEqual(dragon.getMaxHealth() - left[0], 6F, "damage of the sword");
            ghosts(helper, player, 1, 0.5F);
        });
        helper.runAfterDelay(20, () -> {
            float lost = left[0] - dragon.getHealth();
            helper.assertTrue(lost > 3.6 && lost < 3.8, "The ghost did " + lost + " damage");
            dragon.discard();
            done(helper, player);
        });
    }
    @GameTest(structure = ARENA)
    public void aThrownTridentHasTridentGhosts(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.TRIDENT, 1);
        shoot(player, new ThrownTrident(helper.getLevel(), player, player.getMainHandItem()), 2.5F);
        List<GhostShot> ghosts = helper.getEntities(MockmonkeyModule.GHOST_SHOT);
        helper.assertTrue(ghosts.size() == 1 && ghosts.getFirst().isTrident(), "One ghost of a trident");
        done(helper, player);
    }

    // Tools

    @GameTest(structure = ARENA)
    public void theNextBlocksInTheRowBreakToo(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_PICKAXE, 5);
        player.setShiftKeyDown(false);
        for (int z = 5; z <= 10; z++) {
            helper.setBlock(12, 3, z, Blocks.STONE);
        }
        mine(helper, player, new BlockPos(12, 3, 5));
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(12, 3, 7));
        helper.assertBlockPresent(Blocks.STONE, new BlockPos(12, 3, 8));
        // Another kind ends the row.
        helper.setBlock(12, 3, 9, Blocks.DIRT);
        mine(helper, player, new BlockPos(12, 3, 8));
        helper.assertBlockPresent(Blocks.DIRT, new BlockPos(12, 3, 9));
        helper.assertBlockPresent(Blocks.STONE, new BlockPos(12, 3, 10));
        done(helper, player);
    }

    @GameTest(structure = ARENA)
    public void aRowOfCropsIsHarvestedLookingDown(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_HOE, 3);
        player.setShiftKeyDown(false);
        CropBlock wheat = (CropBlock) Blocks.WHEAT;
        for (int z = 4; z <= 7; z++) {
            helper.setBlock(12, 1, z, Blocks.FARMLAND);
            helper.setBlock(new BlockPos(12, 2, z), wheat.getStateForAge(z == 6 ? 3 : wheat.getMaxAge()));
        }
        player.setXRot(80);
        mine(helper, player, new BlockPos(12, 2, 4));
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(12, 2, 5));
        helper.assertBlockPresent(Blocks.WHEAT, new BlockPos(12, 2, 6));
        helper.assertBlockPresent(Blocks.WHEAT, new BlockPos(12, 2, 7));
        done(helper, player);
    }

    // Guard and armour

    @GameTest(structure = ARENA)
    public void blockedCreaturesFeelTheirOwnStrength(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.SHIELD, 7);
        ServerPlayer second = holding(helper, Items.SHIELD, 7);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(12, 2, 6));
        BeastEntity beast = Fixtures.beast(helper, MockmonkeyModule.TYPE, 3, new Vec3(16, 2, 6));
        // The second time comes too early.
        PowerEvents.onGuard(player, player.getMainHandItem(), golem);
        PowerEvents.onGuard(player, player.getMainHandItem(), golem);
        PowerEvents.onGuard(second, second.getMainHandItem(), beast);
        // 15 and 2.5, times 1.4, but at most 20.
        helper.assertValueEqual(golem.getMaxHealth() - golem.getHealth(), 20F, "what the golem lost");
        helper.assertTrue(Math.abs(beast.getMaxHealth() - beast.getHealth() - 3.5) < 0.01, "The beast lost " + (beast.getMaxHealth() - beast.getHealth()));
        Fixtures.leave(second);
        done(helper, player);
    }

    @GameTest(structure = ARENA)
    public void aSecondJumpInTheAir(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, START.add(0, 3, 0));
        player.setItemSlot(EquipmentSlot.FEET, Fixtures.with(Items.IRON_BOOTS, MockmonkeyModule.TYPE, 3));
        player.setOnGround(false);
        player.fallDistance = 10;
        press(player, true);
        helper.assertTrue(Math.abs(player.getDeltaMovement().y - 0.42) < 0.01, "It should be a whole jump, not " + player.getDeltaMovement().y);
        helper.assertTrue(player.syncVelocity, "The client has to be told");
        helper.assertTrue(player.fallDistance == 0, "The fall until now is forgiven");
        player.setDeltaMovement(Vec3.ZERO);
        press(player, false);
        press(player, true);
        helper.assertTrue(player.getDeltaMovement().y == 0, "Only once until the player lands");
        done(helper, player);
    }

    // Help

    /** A sneaking player with this item and a Mockmonkey in it, who has stood there long enough to be ready. */
    private static ServerPlayer holding(GameTestHelper helper, Item item, int level) {
        BlockPos.betweenClosed(0, 1, 0, 23, 1, 23).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        ServerPlayer player = Fixtures.player(helper, START);
        player.setOnGround(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, Fixtures.with(item, MockmonkeyModule.TYPE, level));
        // Level with the animals.
        player.setXRot(4);
        player.setShiftKeyDown(true);
        Fixtures.tick(player, 40);
        return player;
    }

    private static Arrow arrow(ServerPlayer player) {
        return new Arrow(player.level(), player, new ItemStack(Items.ARROW), player.getMainHandItem().copy());
    }

    /** This many of one critical shot, straight ahead. The real one isn't in the world, so only they can hit. */
    private static void ghosts(GameTestHelper helper, ServerPlayer player, int count, float share) {
        Arrow real = arrow(player);
        real.setCritArrow(true);
        real.shoot(0, 0, 1, 3, 0);
        real.setPos(helper.absoluteVec(new Vec3(12.5, 3, 4)));
        Set<LivingEntity> struck = new HashSet<>();
        for (int i = 0; i < count; i++) {
            GhostShot.beside(player, real, 0, share, struck);
        }
    }

    /** As a bow does it. */
    private static void shoot(ServerPlayer player, AbstractArrow arrow, float speed) {
        Projectile.spawnProjectile(arrow, player.level(), new ItemStack(Items.ARROW),
                shot -> shot.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, speed, 0));
    }

    private static void mine(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        player.gameMode.destroyBlock(helper.absolutePos(pos));
    }

    private static void press(ServerPlayer player, boolean jump) {
        player.connection.handlePlayerInput(new ServerboundPlayerInputPacket(new Input(false, false, false, false, jump, false, false)));
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        Fixtures.leave(player);
        helper.succeed();
    }
}
