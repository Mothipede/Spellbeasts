package dev.spellbeasts.shapeshifter;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Rank;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The bars over the fights that only Extended has. */
public final class ShapeshifterBarTests {
    private static final String ARENA = "spellbeasts_test:arena";
    private static final Vec3 MIDDLE = new Vec3(12, 2, 12);
    private static final int SOON = 15;

    private static ServerPlayer enter(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, 23, 1, 23).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 6));
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100000, 4));
        return player;
    }

    /** The beast in its place has none of its own. */
    @GameTest(structure = ARENA, maxTicks = 200)
    public void aShapeshifterHasOneWhiteBar(GameTestHelper helper) {
        ServerPlayer player = enter(helper);
        Shapeshifter one = (Shapeshifter) Fixtures.beast(helper, ShapeshifterModule.SHAPESHIFTER, 3, MIDDLE);
        one.setLands(Lands.WHITE_GROVE);
        helper.assertTrue(one.bar().shown().getPlayers().isEmpty(), "It still waits");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(one.shape() != null, "It has no shape yet")).thenExecuteAfter(SOON, () -> {
            helper.assertValueEqual(one.bar().shown().getColor(), BossBarColor.WHITE, "colour");
            helper.assertValueEqual(one.bar().shown().getName(), Rank.SHAPESHIFTER.paint(Lands.WHITE_GROVE.shifterName()), "name");
            helper.assertTrue(one.bar().shown().getPlayers().contains(player), "It fights, so its bar shows");
            helper.assertTrue(one.shape().bar().shown().getPlayers().isEmpty(), "Its shape has no bar");
            one.discard();
            Fixtures.leave(player);
        }).thenSucceed();
    }

    @GameTest
    public void everyShifterHasItsName(GameTestHelper helper) {
        for (Lands lands : Lands.values()) {
            String key = "entity.spellbeasts.shapeshifter." + lands.getSerializedName();
            helper.assertTrue(Language.getInstance().has(key), "No text for " + key);
        }
        Founder founder = helper.spawn(ShapeshifterModule.FOUNDER.entity(), MIDDLE);
        founder.setLands(Lands.WHITE_GROVE);
        helper.assertValueEqual(founder.getName(), ShapeshifterModule.FOUNDER.entity().getDescription(), "name of The Founder");
        founder.discard();
        helper.succeed();
    }

    /** As it was before beasts had colours for how rare they are. */
    @GameTest(structure = ARENA, maxTicks = 200)
    public void theFoundersBossesKeepTheirColours(GameTestHelper helper) {
        ServerPlayer player = enter(helper);
        Founder founder = (Founder) Fixtures.beast(helper, ShapeshifterModule.FOUNDER, 3, MIDDLE);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(founder.shape() != null, "It has no shape yet")).thenExecuteAfter(SOON, () -> {
            BeastEntity boss = founder.shape();
            helper.assertValueEqual(boss.bar().shown().getName(), boss.beastType().displayName(), "name of the boss");
            helper.assertValueEqual(boss.bar().shown().getColor(), BossBarColor.PURPLE, "colour of the boss");
            helper.assertTrue(boss.bar().shown().getPlayers().contains(player), "Everyone near sees the bar of the boss");
            helper.assertTrue(founder.bar().shown().getPlayers().isEmpty(), "Only the boss has a bar now");
            founder.leaveShape(helper.getLevel());
        }).thenExecuteAfter(SOON, () -> {
            helper.assertValueEqual(founder.bar().shown().getName(), founder.beastType().displayName(), "name of The Founder");
            helper.assertValueEqual(founder.bar().shown().getColor(), BossBarColor.WHITE, "colour of The Founder");
            helper.assertTrue(founder.bar().shown().getPlayers().contains(player), "It is itself, so its own bar shows");
            founder.discard();
            Fixtures.leave(player);
        }).thenSucceed();
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void curseBeastsHaveNoBar(GameTestHelper helper) {
        ServerPlayer player = enter(helper);
        BeastEntity hound = Fixtures.beast(helper, GluttonHoundModule.TYPE, 3, MIDDLE);
        hound.setNoAi(true);
        hound.setTarget(player);
        helper.startSequence().thenExecuteAfter(SOON, () -> {
            helper.assertTrue(hound.bar().shown().getPlayers().isEmpty(), "No bar");
            hound.discard();
            Fixtures.leave(player);
        }).thenSucceed();
    }
}
