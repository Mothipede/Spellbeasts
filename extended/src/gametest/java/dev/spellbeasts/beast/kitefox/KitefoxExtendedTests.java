package dev.spellbeasts.beast.kitefox;

import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Husk;

/** What Extended adds to {@link KitefoxTests}. */
public final class KitefoxExtendedTests {
    @GameTest(structure = KitefoxTests.ARENA, maxTicks = 200)
    public void asAHelperItThrowsYourTargetUp(GameTestHelper helper) {
        ServerPlayer player = KitefoxTests.arena(helper);
        Husk husk = helper.spawn(EntityTypes.HUSK, KitefoxTests.CENTRE.add(0, 0, 5));
        husk.setTarget(player);
        Kitefox fox = KitefoxModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.COMMAND);
        fox.snapTo(player.position().add(1, 0, 0));
        ExtendedBeast.of(fox).startHelping(player, 3, 400);
        helper.getLevel().addFreshEntity(fox);
        player.setLastHurtByMob(husk);
        double floor = husk.getY();
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "It hasn't dived yet");
            helper.assertTrue(husk.getY() > floor + 1.5, "The husk isn't in the air");
            fox.discard();
            Fixtures.leave(player);
        });
    }
}
