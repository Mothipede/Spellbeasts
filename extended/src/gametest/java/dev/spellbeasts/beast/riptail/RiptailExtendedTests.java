package dev.spellbeasts.beast.riptail;

import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.power.Wet;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.phys.Vec3;

/** What Extended adds to {@link RiptailTests}. */
public final class RiptailExtendedTests {
    // Everything else

    @GameTest(structure = RiptailTests.ARENA, maxTicks = 200)
    public void asAHelperItSoaksYourTarget(GameTestHelper helper) {
        ServerPlayer player = RiptailTests.shore(helper);
        Zombie husk = helper.spawn(EntityTypes.HUSK, new Vec3(12, 3, 21));
        husk.setTarget(player);
        Riptail riptail = RiptailModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.COMMAND);
        riptail.snapTo(player.position().add(1, 0, 0));
        ExtendedBeast.of(riptail).startHelping(player, 3, 400);
        helper.getLevel().addFreshEntity(riptail);
        player.setLastHurtByMob(husk);
        helper.succeedWhen(() -> {
            player.setHealth(20);
            helper.assertTrue(Wet.isWet(husk) && husk.getHealth() < husk.getMaxHealth(), "The stone hasn't hit it yet");
            riptail.discard();
            Fixtures.leave(player);
        });
    }
}
