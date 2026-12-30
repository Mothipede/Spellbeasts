package dev.spellbeasts.beast.quarrymole;

import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.test.ExtendedFixtures;
import dev.spellbeasts.test.Fixtures;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What Extended adds to {@link QuarrymoleTests}. */
public final class QuarrymoleExtendedTests {
    // What it leaves behind

    @GameTest
    public void leavesEssenceOrFillsTheHotTool(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        Fixtures.hold(player, Items.IRON_SWORD);
        Fixtures.kill(player, Fixtures.beast(helper, QuarrymoleModule.TYPE, 3, Fixtures.MIDDLE));
        helper.assertTrue(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE) >= 4, "essence");
        ItemStack hot = ExtendedFixtures.hold(player, Items.IRON_PICKAXE, true);
        Fixtures.kill(player, Fixtures.beast(helper, QuarrymoleModule.TYPE, 2, Fixtures.MIDDLE));
        helper.assertValueEqual(BeastItems.level(hot, QuarrymoleModule.TYPE.id()), 2, "level in the hot pickaxe");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 100)
    public void comesUpAgainWithNobodyToFight(GameTestHelper helper) {
        QuarrymoleTests.rock(helper, Blocks.STONE);
        QuarrymoleTests.carve(helper, 2, 2, 2, 5, 4, 5);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4.5, 2, 4.5));
        // A helper, because a wild one would hear the players in the tests next door.
        Quarrymole mole = helperMole(helper, player, new Vec3(3.5, 2, 3.5));
        mole.hide();
        helper.succeedWhen(() -> {
            helper.assertTrue(!mole.isHidden() && mole.currentAttack() == null, "It should stand in the cave again");
            mole.discard();
            Fixtures.leave(player);
        });
    }

    @GameTest
    public void twentyFourStonesCallIt(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        Fixtures.hold(player, Items.IRON_PICKAXE);
        BlockPos pos = Fixtures.middleBlock().east();
        for (int i = 0; i < MinedStone.ENOUGH; i++) {
            helper.assertFalse(MinedStone.hasMinedEnough(player), "Too soon, after " + i);
            helper.setBlock(pos, Blocks.OAK_PLANKS);
            player.gameMode.destroyBlock(helper.absolutePos(pos));
            helper.setBlock(pos, Blocks.DEEPSLATE);
            player.gameMode.destroyBlock(helper.absolutePos(pos));
        }
        helper.assertTrue(MinedStone.hasMinedEnough(player), "24 blocks of stone are enough");
        Fixtures.leave(player);
        helper.succeed();
    }

    // Helping

    @GameTest(maxTicks = 160)
    public void helperBurstsUnderItsTargetAndHoldsIt(GameTestHelper helper) {
        QuarrymoleTests.rock(helper, Blocks.OAK_PLANKS);
        QuarrymoleTests.carve(helper, 1, 2, 1, 6, 5, 6);
        ServerPlayer player = QuarrymoleTests.tough(helper, new Vec3(2, 2, 2));
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(5.5, 2, 5.5));
        Quarrymole mole = helperMole(helper, player, new Vec3(3.5, 2, 2.5));
        player.setLastHurtMob(husk);
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "It never hit the husk");
            helper.assertTrue(husk.hasEffect(MobEffects.SLOWNESS), "It should hold the husk");
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health of its owner");
            mole.discard();
            Fixtures.leave(player);
        });
    }

    @GameTest(maxTicks = 500)
    public void helperBurstsEveryFiveSeconds(GameTestHelper helper) {
        QuarrymoleTests.rock(helper, Blocks.OAK_PLANKS);
        QuarrymoleTests.carve(helper, 1, 2, 1, 6, 5, 6);
        ServerPlayer player = QuarrymoleTests.tough(helper, new Vec3(2, 2, 2));
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(4.5, 2, 4.5));
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(QuarrymoleTests.TOUGH);
        husk.setHealth((float) QuarrymoleTests.TOUGH);
        Quarrymole mole = helperMole(helper, player, new Vec3(3.5, 2, 2.5));
        player.setLastHurtMob(husk);
        List<Integer> hits = new ArrayList<>();
        float[] health = {husk.getHealth()};
        helper.onEachTick(() -> {
            if (husk.getHealth() < health[0]) {
                hits.add((int) helper.getTick());
            }
            health[0] = husk.getHealth();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hits.size() == 3, "Hits so far: " + hits);
            for (int i = 1; i < 3; i++) {
                int pause = hits.get(i) - hits.get(i - 1);
                helper.assertTrue(pause >= 90 && pause <= 125, "Hits at " + hits);
            }
            mole.discard();
            Fixtures.leave(player);
        });
    }

    /** A level III mole from the player's book. */
    private static Quarrymole helperMole(GameTestHelper helper, ServerPlayer player, Vec3 at) {
        Quarrymole mole = QuarrymoleModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        mole.snapTo(helper.absoluteVec(at));
        ExtendedBeast.of(mole).startHelping(player, 3, 400);
        helper.getLevel().addFreshEntity(mole);
        return mole;
    }
}
