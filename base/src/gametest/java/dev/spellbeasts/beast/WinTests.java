package dev.spellbeasts.beast;

import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What counts as beating a beast: only the blows of players. */
public final class WinTests {
    private record Blow(DamageSource source, float share) {
    }

    @GameTest
    public void onlyAFightIsAWin(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        var all = player.damageSources();
        var tnt = helper.spawn(EntityTypes.TNT, 1, 2, 1);
        var arrow = helper.spawn(EntityTypes.ARROW, 1, 2, 1);
        var potion = helper.spawn(EntityTypes.SPLASH_POTION, 1, 2, 1);
        var wolf = helper.spawn(EntityTypes.WOLF, 1, 2, 1);
        DamageSource sword = all.playerAttack(player);
        check(helper, player, true, "sword", new Blow(sword, 1));
        check(helper, player, true, "bow", new Blow(all.arrow(arrow, player), 1));
        check(helper, player, true, "potion", new Blow(all.indirectMagic(potion, player), 1));
        check(helper, player, true, "Fire Aspect", new Blow(sword, 0.5F), new Blow(all.onFire(), 1));
        check(helper, player, true, "sword and a little lava", new Blow(all.lava(), 0.2F), new Blow(sword, 1));
        check(helper, player, true, "fair fight that ends in lava", new Blow(sword, 0.8F), new Blow(all.lava(), 1));
        check(helper, player, false, "lava", new Blow(all.lava(), 1));
        check(helper, player, false, "burning from lava", new Blow(all.lava(), 0.2F), new Blow(all.onFire(), 1));
        check(helper, player, false, "lava and a last blow", new Blow(all.lava(), 0.9F), new Blow(sword, 1));
        check(helper, player, false, "one blow and then lava", new Blow(sword, 0.1F), new Blow(all.lava(), 1));
        check(helper, player, false, "TNT", new Blow(all.explosion(tnt, player), 1));
        check(helper, player, false, "falling sand", new Blow(all.fallingBlock(tnt), 1));
        check(helper, player, false, "pet", new Blow(all.mobAttack(wolf), 1));
        // The world may be closed in the middle of a fight.
        BeastEntity mare = Fixtures.beast(helper, GravemareModule.TYPE, 3, MIDDLE.add(1, 0, 0));
        mare.actuallyHurt(helper.getLevel(), sword, 0.8F * mare.getMaxHealth());
        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        mare.saveWithoutId(saved);
        BeastEntity loaded = GravemareModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.LOAD);
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved.buildResult()));
        helper.assertValueEqual(loaded.winner(), player, "the winner after loading");
        mare.discard();
        List.of(tnt, arrow, potion, wolf).forEach(net.minecraft.world.entity.Entity::discard);
        Fixtures.leave(player);
        helper.succeed();
    }

    private static void check(GameTestHelper helper, ServerPlayer player, boolean wins, String name, Blow... blows) {
        BeastEntity mare = Fixtures.beast(helper, GravemareModule.TYPE, 3, MIDDLE.add(1, 0, 0));
        for (Blow blow : blows) {
            // The last one has to kill, whatever armour or hide it has.
            mare.actuallyHurt(helper.getLevel(), blow.source, blow.share == 1 ? 10000 : blow.share * mare.getMaxHealth());
        }
        helper.assertValueEqual(mare.winner() == player, wins, "a win with " + name);
        mare.discard();
    }
}
