package dev.spellbeasts.beast;

import com.mojang.authlib.GameProfile;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.beast.mockmonkey.MockmonkeyModule;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** The bar over a fight: which colour it has, and who sees it from when on. */
public final class FightBarTests {
    private static final int SOON = 15;

    private static BeastEntity still(GameTestHelper helper, BeastType<?> type, boolean isRare) {
        BeastEntity beast = Fixtures.beast(helper, type, 3, MIDDLE.add(1, 0, 0));
        beast.setNoAi(true);
        beast.setRare(isRare);
        return beast;
    }

    /** Nobody is told by only standing beside it. */
    @GameTest(maxTicks = 100)
    public void showsOnceItAttacksOrIsHit(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer attacked = Fixtures.player(helper, MIDDLE);
        ServerPlayer hitting = Fixtures.player(helper, MIDDLE.add(0, 0, 1), new GameProfile(UUID.randomUUID(), "hitting"));
        BeastEntity mare = still(helper, GravemareModule.TYPE, true);
        helper.startSequence().thenExecuteAfter(SOON, () -> {
            assertSeenBy(helper, mare, Set.of(), "Nobody has done anything yet");
            helper.assertTrue(mare.getCustomName() == null, "No name over its head");
            mare.setTarget(attacked);
        }).thenExecuteAfter(SOON, () -> {
            assertSeenBy(helper, mare, Set.of(attacked), "It is only after one of them");
            mare.actuallyHurt(helper.getLevel(), helper.getLevel().damageSources().playerAttack(hitting), 1);
        }).thenExecuteAfter(SOON, () -> {
            assertSeenBy(helper, mare, Set.of(attacked, hitting), "Both are in the fight");
            mare.kill(helper.getLevel());
            assertSeenBy(helper, mare, Set.of(), "It is dead");
            Fixtures.leave(attacked);
            Fixtures.leave(hitting);
        }).thenSucceed();
    }

    private static void assertSeenBy(GameTestHelper helper, BeastEntity beast, Set<ServerPlayer> players, String when) {
        helper.assertValueEqual(Set.copyOf(beast.bar().shown().getPlayers()), players, when + ": who sees the bar");
    }

    @GameTest(maxTicks = 100)
    public void eachRankHasItsColour(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        List<BeastEntity> beasts = List.of(still(helper, GravemareModule.TYPE, false), still(helper, GravemareModule.TYPE, true),
                still(helper, StormheronModule.TYPE, false), still(helper, StormheronModule.TYPE, true));
        beasts.forEach(beast -> beast.setTarget(player));
        List<Rank> ranks = List.of(Rank.ORDINARY, Rank.RARE, Rank.BOSS, Rank.SUPER_RARE);
        List<BossBarColor> colors = List.of(BossBarColor.GREEN, BossBarColor.BLUE, BossBarColor.PURPLE, BossBarColor.YELLOW);
        helper.startSequence().thenExecuteAfter(SOON, () -> {
            for (int i = 0; i < beasts.size(); i++) {
                ServerBossEvent bar = beasts.get(i).bar().shown();
                helper.assertValueEqual(bar.getColor(), colors.get(i), ranks.get(i) + ": bar");
                helper.assertValueEqual(bar.getName(), ranks.get(i).paint(beasts.get(i).getName()), ranks.get(i) + ": name");
                helper.assertTrue(bar.getPlayers().contains(player), ranks.get(i) + " shows its bar");
                beasts.get(i).discard();
            }
            Fixtures.leave(player);
        }).thenSucceed();
    }

    // A pack has one bar together, which goes on when the one that it belonged to is beaten.

    @GameTest(structure = "spellbeasts_test:arena", maxTicks = 100)
    public void monkeysShareOneBar(GameTestHelper helper) {
        packSharesOneBar(helper, MockmonkeyModule.TYPE, 0);
    }

    @GameTest(structure = "spellbeasts_test:arena", maxTicks = 100)
    public void wolvesShareOneBar(GameTestHelper helper) {
        // The new leader has room for more health than before, so what it has fills a little less of the bar.
        packSharesOneBar(helper, EmberwolfModule.TYPE, 0.15F);
    }

    private static void packSharesOneBar(GameTestHelper helper, BeastType<?> type, float lessForHeir) {
        ServerPlayer player = Fixtures.player(helper, new Vec3(12, 2, 12));
        BeastEntity first = Fixtures.beast(helper, type, 3, new Vec3(12, 2, 14));
        first.onAppear(helper.getLevel());
        List<? extends BeastEntity> pack = List.copyOf(first.wholePack());
        helper.assertTrue(pack.size() > 1, "It has no pack");
        pack.forEach(one -> one.setNoAi(true));
        first.setTarget(player);
        helper.startSequence().thenExecuteAfter(SOON, () -> {
            assertOneBar(helper, pack, player, 1, 1);
            Fixtures.kill(player, first);
        }).thenExecuteAfter(SOON, () -> {
            assertOneBar(helper, pack, player, 1 - 1F / pack.size() - lessForHeir, 1 - 1F / pack.size());
            pack.forEach(BeastEntity::discard);
            Fixtures.leave(player);
        }).thenSucceed();
    }

    private static void assertOneBar(GameTestHelper helper, List<? extends BeastEntity> pack, ServerPlayer player, float atLeast, float atMost) {
        List<ServerBossEvent> bars = pack.stream().map(one -> one.bar().shown()).filter(bar -> bar.getPlayers().contains(player)).toList();
        String who = pack.size() + " of " + pack.getFirst().beastType().id().getPath();
        helper.assertValueEqual(bars.size(), 1, who + ": bars");
        float shown = bars.getFirst().getProgress();
        helper.assertTrue(shown > atLeast - 0.01F && shown < atMost + 0.01F, who + ": " + shown + " isn't between " + atLeast + " and " + atMost);
    }
}
