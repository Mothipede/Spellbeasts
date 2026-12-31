package dev.spellbeasts.beast.scorpion;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.test.Fixtures;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** The Dunesting's stabs, its way under the ground, the water that floods it out, and what only the rare one does. */
public final class ScorpionTests {
    /** 44 blocks each way, for those that run far. */
    private static final String GROUND = "spellbeasts_test:running_ground";
    /** It looks to the south from here. */
    private static final Vec3 START = new Vec3(4, 2, 1.5);

    @GameTest(maxTicks = 40)
    public void thePincersHurtAndHold(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity golem = golem(helper, new Vec3(4, 2, 4));
        LivingEntity behind = helper.spawnWithNoFreeWill(EntityTypes.COW, new Vec3(1.8, 2, 0.8));
        attack(helper, Scorpion.SNIP, false);
        helper.runAtTickTime(11, () -> lost(helper, golem, 0));
        helper.runAtTickTime(18, () -> {
            lost(helper, golem, 7);
            helper.assertTrue(golem.hasEffect(MobEffects.SLOWNESS), "It should be held");
            helper.assertValueEqual(behind.getHealth(), 10F, "health of the one behind");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void theStabIsNarrowAndPoisons(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new Vec3(4, 2, 4));
        LivingEntity aside = helper.spawnWithNoFreeWill(EntityTypes.COW, new Vec3(6, 2, 3.5));
        attack(helper, Scorpion.STING, false);
        helper.runAtTickTime(15, () -> helper.assertValueEqual(cow.getHealth(), 10F, "health during the wind-up"));
        helper.runAtTickTime(21, () -> {
            helper.assertValueEqual(cow.getHealth(), 1F, "health after 9 damage");
            helper.assertTrue(cow.hasEffect(MobEffects.POISON), "It should be poisoned");
            helper.assertValueEqual(aside.getHealth(), 10F, "health of the one that stands aside");
            helper.succeed();
        });
    }

    /** A blow of the same strength from the pincers does much less to somebody in diamond. */
    @GameTest(maxTicks = 40)
    public void theStabGoesThroughArmour(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 3.8));
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        // The armour counts from the next tick on.
        helper.onEachTick(player::doTick);
        attack(helper, Scorpion.STING, false);
        helper.runAtTickTime(17, () -> {
            float lost = player.getMaxHealth() - player.getHealth();
            // 9 with 20 armour and 8 toughness: 2.5 without Breach, 6.6 with Breach III.
            helper.assertTrue(lost > 5.5F && lost < 7.5F, "Expected about 6.6 damage through diamond, got " + lost);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void aShieldStopsTheStab(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 4));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
        player.setYRot(180);
        player.setYHeadRot(180);
        player.startUsingItem(InteractionHand.MAIN_HAND);
        helper.onEachTick(player::doTick);
        attack(helper, Scorpion.STING, false);
        helper.runAtTickTime(24, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health behind the shield");
            helper.assertFalse(player.hasEffect(MobEffects.POISON), "No poison through a shield");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void aWeakOneStabsTwice(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity golem = golem(helper, new Vec3(4, 2, 4.2));
        Scorpion beast = attack(helper, Scorpion.STING, false);
        beast.setTarget(golem);
        beast.setHealth(10);
        helper.runAtTickTime(25, () -> lost(helper, golem, 9));
        helper.runAtTickTime(55, () -> {
            lost(helper, golem, 18);
            helper.succeed();
        });
    }

    // Under the ground

    @GameTest(maxTicks = 120)
    public void itComesUpUnderItsTarget(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity golem = golem(helper, new Vec3(4, 2, 6.5));
        Scorpion beast = attack(helper, Scorpion.BURROW, false);
        beast.setTarget(golem);
        helper.runAtTickTime(15, () -> helper.assertTrue(beast.currentAttack() == Scorpion.BURROW, "It should still dig"));
        helper.succeedWhen(() -> {
            helper.assertTrue(beast.currentAttack() == Scorpion.ERUPT && !beast.isWindingUp(), "It should have come up");
            helper.assertTrue(beast.distanceTo(golem) < 2.5, "It came up too far away: " + beast.distanceTo(golem));
            lost(helper, golem, 10);
        });
    }

    @GameTest(maxTicks = 80)
    public void waterFloodsItOut(GameTestHelper helper) {
        Fixtures.floor(helper);
        for (int x = 2; x < 6; x++) {
            helper.setBlock(x, 2, 5, Blocks.WATER);
        }
        LivingEntity golem = golem(helper, new Vec3(4, 2, 7));
        Scorpion beast = attack(helper, Scorpion.BURROW, false);
        beast.setTarget(golem);
        helper.succeedWhen(() -> {
            helper.assertTrue(beast.isOpen(), "Water should open it");
            lost(helper, golem, 0);
        });
    }

    @GameTest(maxTicks = 60)
    public void aSplashOnlyWorksUnderTheGround(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity golem = golem(helper, new Vec3(4, 2, 7));
        Scorpion beast = attack(helper, Scorpion.BURROW, false);
        beast.setTarget(golem);
        PotionContents water = new PotionContents(Potions.WATER);
        helper.runAtTickTime(6, () -> {
            beast.onSplash(water);
            helper.assertFalse(beast.isOpen(), "It isn't under the ground yet");
        });
        helper.runAtTickTime(19, () -> {
            beast.onSplash(water);
            helper.assertTrue(beast.isOpen(), "It should be flooded out");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void theGroundSheltersIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        Scorpion above = attack(helper, Scorpion.SNIP, false);
        LivingEntity golem = golem(helper, new Vec3(4, 2, 7));
        above.discard();
        Scorpion below = attack(helper, Scorpion.BURROW, false);
        below.setTarget(golem);
        helper.runAtTickTime(20, () -> {
            float before = below.getHealth();
            below.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 8);
            helper.assertValueEqual(before - below.getHealth(), 2F, "damage under the ground");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void itStopsAtLava(GameTestHelper helper) {
        Fixtures.floor(helper);
        for (int x = 0; x < 8; x++) {
            helper.setBlock(x, 1, 5, Blocks.LAVA);
        }
        LivingEntity golem = golem(helper, new Vec3(4, 2, 7));
        Scorpion beast = attack(helper, Scorpion.BURROW, false);
        beast.setTarget(golem);
        helper.runAtTickTime(60, () -> {
            helper.assertFalse(beast.isInLava() || beast.isOnFire(), "It dug into the lava");
            helper.succeed();
        });
    }

    // The rare one

    /** Its spines stand out of the sand. It rushes past, turns round, and comes up near whoever it was after. */
    @GameTest(maxTicks = 140, structure = GROUND)
    public void aRareOneCutsPastAndComesBack(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, 43, 1, 43).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        LivingEntity golem = golem(helper, new Vec3(22, 2, 21));
        LivingEntity aside = golem(helper, new Vec3(24, 2, 18));
        Scorpion beast = attack(helper, Scorpion.BURROW, true, new Vec3(22, 2, 14));
        beast.setTarget(golem);
        boolean[] passed = {false};
        helper.onEachTick(() -> {
            if (!passed[0] && beast.getZ() > golem.getZ() + 2) {
                passed[0] = true;
                // 6 damage, times 1.15 for a rare one.
                lost(helper, golem, 6.9F);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(passed[0], "It should have rushed past");
            helper.assertTrue(beast.currentAttack() == Scorpion.ERUPT && !beast.isWindingUp(), "It should have come up");
            helper.assertTrue(beast.distanceTo(golem) < 2.5, "It came up too far away: " + beast.distanceTo(golem));
            lost(helper, aside, 0);
        });
    }

    /** Sideways out of its line while it comes is enough. An ordinary one has no spines to cut with. */
    @GameTest(maxTicks = 80, structure = GROUND)
    public void theSpinesMissWhoeverStepsAside(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, 43, 1, 43).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        ServerPlayer player = Fixtures.player(helper, new Vec3(22, 2, 21));
        Scorpion beast = attack(helper, Scorpion.BURROW, true, new Vec3(22, 2, 14));
        beast.setTarget(player);
        helper.runAtTickTime(17, () -> player.snapTo(helper.absoluteVec(new Vec3(23.5, 2, 21))));
        helper.succeedWhen(() -> {
            helper.assertTrue(beast.getZ() > player.getZ() + 2, "It should have rushed past");
            helper.assertValueEqual(player.getHealth(), 20F, "health of whoever stepped aside");
            Fixtures.leave(player);
        });
    }

    @GameTest(maxTicks = 60)
    public void bothTailsStab(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity golem = golem(helper, new Vec3(4, 2, 4.2));
        Scorpion beast = attack(helper, Scorpion.TWIN_STING, true);
        beast.setTarget(golem);
        helper.runAtTickTime(20, () -> lost(helper, golem, 9.2F));
        helper.runAtTickTime(32, () -> {
            lost(helper, golem, 18.4F);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void theVenomReachesFarButNotAside(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity golem = golem(helper, new Vec3(4, 2, 7));
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new Vec3(7.2, 2, 3));
        attack(helper, Scorpion.VENOM, true);
        helper.runAtTickTime(20, () -> lost(helper, golem, 0));
        helper.runAtTickTime(34, () -> {
            lost(helper, golem, 6.9F);
            helper.assertValueEqual(cow.getHealth(), 10F, "health of the cow aside");
            helper.succeed();
        });
    }

    /** The stinger comes up where its target has been: that is under whoever stands still, and behind whoever walks on. */
    @GameTest(maxTicks = 120)
    public void theStingerFollowsTracks(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1, 2, 7));
        attack(helper, Scorpion.TRAIL, true).setTarget(player);
        helper.onEachTick(() -> {
            if (helper.getTick() < 45) {
                // On and on, with 0.2 blocks a tick.
                Vec3 at = helper.absoluteVec(new Vec3(1 + Math.max(0, helper.getTick() - 16) * 0.2, 2, 7));
                player.snapTo(at.x, at.y, at.z, 0, 0);
            }
        });
        helper.runAtTickTime(44, () -> helper.assertValueEqual(player.getHealth(), 20F, "health while it walks on"));
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(player.getHealth() < 20, "Standing still should have hurt");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void theWhirlHitsAllRound(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity ahead = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE.add(0, 0, 2.5));
        LivingEntity behind = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE.add(0, 0, -2.5));
        attack(helper, Scorpion.WHIRL, true, MIDDLE);
        helper.runAtTickTime(13, () -> helper.assertValueEqual(ahead.getHealth() + behind.getHealth(), 20F, "health during the wind-up"));
        helper.runAtTickTime(22, () -> {
            helper.assertTrue(ahead.getHealth() < 10 && behind.getHealth() < 10, "Both should be hit");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 1300)
    public void onlyARareOneUsesTheRareAttacks(GameTestHelper helper) {
        choices(helper, false);
    }

    /** Chance picks among them, so this waits until it has used every one. */
    @GameTest(maxTicks = 5000)
    public void aRareOneUsesThemAll(GameTestHelper helper) {
        choices(helper, true);
    }

    /** Lets it fight somebody who can't die, and looks at what it does. */
    private static void choices(GameTestHelper helper, boolean rare) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 6));
        Scorpion beast = helper.spawn(ScorpionModule.TYPE.entity(), START);
        beast.setBeastLevel(3);
        beast.setRare(rare);
        Set<Attack> used = new HashSet<>();
        List<Attack> rareOnes = ScorpionModule.TYPE.rareAttacks();
        helper.onEachTick(() -> {
            player.setHealth(20);
            // From corner to corner. Across the middle it would be just too near to burrow at times, wherever it stands.
            double corner = helper.getTick() % 200 < 100 ? 6.5 : 1;
            Vec3 at = helper.absoluteVec(new Vec3(corner, 2, corner));
            player.snapTo(at.x, at.y, at.z, 0, 0);
            beast.setTarget(player);
            if (beast.currentAttack() != null) {
                used.add(beast.currentAttack());
            }
        });
        if (rare) {
            helper.succeedWhen(() -> {
                helper.assertTrue(used.containsAll(ScorpionModule.TYPE.attacks()), "It should use all it has: " + used);
                Fixtures.leave(player);
            });
            return;
        }
        helper.runAtTickTime(1250, () -> {
            helper.assertTrue(used.contains(Scorpion.SNIP) && used.contains(Scorpion.STING), "It should use its pincers and its stinger: " + used);
            helper.assertTrue(rareOnes.stream().noneMatch(used::contains), "It isn't rare: " + used);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // The rest

    @GameTest
    public void itGivesBreachInTheDesert(GameTestHelper helper) {
        helper.assertValueEqual(ScorpionModule.TYPE.gives(), List.of(Enchantments.BREACH), "enchantments");
        helper.assertTrue(BeastGroup.DESERT.beasts().contains(ScorpionModule.TYPE), "It should live in the desert's lairs");
        helper.succeed();
    }

    @GameTest
    public void itLeavesEyesAndPoisonedArrows(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Fixtures.hold(player, Items.IRON_SWORD);
        Fixtures.kill(player, Fixtures.beast(helper, ScorpionModule.TYPE, 3, MIDDLE.add(1, 0, 0)));
        int eyes = Fixtures.count(helper, Items.SPIDER_EYE);
        int arrows = Fixtures.count(helper, Items.TIPPED_ARROW);
        helper.assertTrue(eyes >= 1 && eyes <= 3, "Expected 1 to 3 eyes, got " + eyes);
        helper.assertTrue(arrows >= 2 && arrows <= 5, "Expected 2 to 5 arrows, got " + arrows);
        Fixtures.leave(player);
        helper.succeed();
    }

    // Helpers

    private static Scorpion attack(GameTestHelper helper, Attack attack, boolean rare) {
        return attack(helper, attack, rare, START);
    }

    /** One of level III that looks to the south and begins this attack at once. */
    private static Scorpion attack(GameTestHelper helper, Attack attack, boolean rare, Vec3 at) {
        Scorpion beast = helper.spawn(ScorpionModule.TYPE.entity(), at);
        beast.setBeastLevel(3);
        beast.setRare(rare);
        beast.setYRot(0);
        beast.setYBodyRot(0);
        beast.setYHeadRot(0);
        Poses.attack(beast, attack);
        return beast;
    }

    /** It doesn't move, and can take a lot. */
    private static LivingEntity golem(GameTestHelper helper, Vec3 at) {
        return helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, at);
    }

    private static void lost(GameTestHelper helper, LivingEntity victim, float expected) {
        helper.assertValueEqual(Math.round((victim.getMaxHealth() - victim.getHealth()) * 10), Math.round(expected * 10), "damage in tenths");
    }
}
