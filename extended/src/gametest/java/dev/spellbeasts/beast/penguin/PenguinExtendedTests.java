package dev.spellbeasts.beast.penguin;

import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;

/** What Extended adds to {@link PenguinTests}. */
public final class PenguinExtendedTests {
    @GameTest(structure = PenguinTests.ARENA, maxTicks = 160)
    public void asAHelperItFightsYourTarget(GameTestHelper helper) {
        ServerPlayer player = PenguinTests.arena(helper);
        Zombie husk = helper.spawn(EntityTypes.HUSK, PenguinTests.CENTRE.add(0, 0, 6));
        husk.setTarget(player);
        Penguin penguin = PenguinModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.COMMAND);
        penguin.snapTo(player.position().add(1, 0, 0));
        ExtendedBeast.of(penguin).startHelping(player, 3, 400);
        helper.getLevel().addFreshEntity(penguin);
        player.setLastHurtByMob(husk);
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "It hasn't hurt the husk yet");
            penguin.discard();
            Fixtures.leave(player);
        });
    }
}
