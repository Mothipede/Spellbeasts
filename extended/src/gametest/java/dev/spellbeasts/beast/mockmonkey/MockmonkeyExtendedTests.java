package dev.spellbeasts.beast.mockmonkey;

import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.beast.ExtendedPoses;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.test.ExtendedFixtures;
import dev.spellbeasts.test.Fixtures;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What Extended adds to {@link MockmonkeyTests}. */
public final class MockmonkeyExtendedTests {
    @GameTest(structure = MockmonkeyTests.ARENA)
    public void onlyTheLastOneHasThePower(GameTestHelper helper) {
        ServerPlayer player = MockmonkeyTests.arena(helper);
        ItemStack sword = ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
        List<Mockmonkey> troop = MockmonkeyTests.troop(helper, 3);
        for (int i = 0; i < 2; i++) {
            helper.assertTrue(troop.stream().noneMatch(Mockmonkey::holdsPower), "Nobody holds it yet");
            Fixtures.kill(player, troop.get(i));
            helper.assertFalse(BeastItems.hasBeasts(sword), "Nothing to take yet");
            helper.assertValueEqual(Fixtures.messages(player).size(), i + 1, "explanations");
        }
        Fixtures.kill(player, troop.get(2));
        helper.assertValueEqual(BeastItems.level(player.getMainHandItem(), MockmonkeyModule.TYPE.id()), 3, "level in the sword");
        helper.assertValueEqual(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE), 0, "essence");
        MockmonkeyTests.done(helper, player);
    }

    /** One of them has the power wherever it is. The player learns why the other two gave nothing. */
    @GameTest(structure = MockmonkeyTests.ARENA)
    public void farFromItsTroopItSaysWhyItGivesNothing(GameTestHelper helper) {
        ServerPlayer player = MockmonkeyTests.arena(helper);
        ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
        List<Mockmonkey> troop = MockmonkeyTests.troop(helper, 3);
        for (int i = 0; i < 3; i++) {
            troop.get(i).setNoAi(true);
            troop.get(i).setPos(troop.get(i).position().add(0, 40 * i, 0));
        }
        troop.forEach(monkey -> Fixtures.kill(player, monkey));
        Component reason = Component.translatable("spellbeasts.mockmonkey.not_the_last");
        helper.assertValueEqual(Fixtures.messages(player).stream().filter(reason::equals).count(), 2L, "explanations");
        helper.assertValueEqual(BeastItems.level(player.getMainHandItem(), MockmonkeyModule.TYPE.id()), 3, "level in the sword");
        MockmonkeyTests.done(helper, player);
    }

    @GameTest(structure = MockmonkeyTests.ARENA)
    public void aTroopLeavesEssenceOnce(GameTestHelper helper) {
        ServerPlayer player = MockmonkeyTests.arena(helper);
        Fixtures.hold(player, Items.IRON_SWORD);
        List<Mockmonkey> troop = MockmonkeyTests.troop(helper, 3);
        Fixtures.kill(player, troop.get(0));
        Fixtures.kill(player, troop.get(1));
        helper.assertValueEqual(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE), 0, "essence from the first two");
        Fixtures.kill(player, troop.get(2));
        helper.assertTrue(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE) >= 4, "The last one should leave it");
        MockmonkeyTests.done(helper, player);
    }

    @GameTest(structure = MockmonkeyTests.ARENA)
    public void aBookTakesOnlyTheLastOne(GameTestHelper helper) {
        MockmonkeyTests.floor(helper);
        List<Mockmonkey> troop = MockmonkeyTests.troop(helper, 2);
        troop.forEach(monkey -> monkey.setHealth(1));
        helper.assertTrue(ExtendedPoses.catchInBook(troop.get(0)) == null, "There are two more");
        troop.get(1).kill(helper.getLevel());
        troop.get(2).kill(helper.getLevel());
        helper.assertTrue(ExtendedPoses.catchInBook(troop.get(0)) != null, "Now it is the last one");
        helper.succeed();
    }

    // The helper

    @GameTest(structure = MockmonkeyTests.ARENA, maxTicks = 140)
    public void aHelperPeltsTheTargetAndNobodyElse(GameTestHelper helper) {
        ServerPlayer player = MockmonkeyTests.arena(helper);
        Wolf pet = helper.spawnWithNoFreeWill(EntityTypes.WOLF, new BlockPos(12, 2, 10));
        pet.tame(player);
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new BlockPos(12, 2, 8));
        Mockmonkey monkey = MockmonkeyModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        ExtendedBeast.of(monkey).startHelping(player, 1, 1000);
        // The pet stands between them.
        Vec3 at = helper.absoluteVec(new Vec3(12.5, 2, 14.5));
        monkey.snapTo(at.x, at.y, at.z, 180, 0);
        helper.getLevel().addFreshEntity(monkey);
        player.setLastHurtMob(husk);
        List<Long> throwsAt = new ArrayList<>();
        helper.onEachTick(() -> {
            husk.setHealth(husk.getMaxHealth());
            if (helper.getEntities(MockmonkeyModule.STONE).stream().anyMatch(stone -> stone.tickCount == 1)) {
                throwsAt.add(helper.getTick());
            }
        });
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(throwsAt.size() >= 3, "It threw only " + throwsAt.size() + " times");
            long pause = throwsAt.get(2) - throwsAt.get(1);
            helper.assertTrue(Math.abs(pause - 30) <= 2, "It should throw every 30 ticks, not " + pause);
            helper.assertTrue(husk.getLastHurtByPlayer() == player, "The husk should have been hit in the player's name");
            helper.assertValueEqual(pet.getHealth(), pet.getMaxHealth(), "health of the pet");
            helper.assertValueEqual(player.getHealth(), 20F, "health of its owner");
            MockmonkeyTests.done(helper, player);
        });
    }

    @GameTest(structure = MockmonkeyTests.ARENA)
    public void theyOnlyLiveWhereThreePerchesAre(GameTestHelper helper) {
        ServerPlayer player = MockmonkeyTests.arena(helper);
        BlockPos ground = helper.absolutePos(BlockPos.containing(MockmonkeyTests.CENTRE));
        MockmonkeyTests.perch(helper, 8, 8);
        MockmonkeyTests.perch(helper, 16, 8);
        // Too low, and too far away.
        helper.setBlock(14, 3, 14, Blocks.OAK_LOG);
        MockmonkeyTests.perch(helper, 23, 23);
        helper.assertFalse(BeastTraits.of(MockmonkeyModule.TYPE).spawns().fits(helper.getLevel(), ground, player), "Two perches aren't enough");
        MockmonkeyTests.perch(helper, 12, 16);
        helper.assertTrue(BeastTraits.of(MockmonkeyModule.TYPE).spawns().fits(helper.getLevel(), ground, player), "Three are");
        MockmonkeyTests.done(helper, player);
    }
}
