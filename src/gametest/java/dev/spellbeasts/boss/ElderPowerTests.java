package dev.spellbeasts.boss;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.boss.grandmothershell.GrandmotherShellModule;
import dev.spellbeasts.boss.oldcinder.OldCinderModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The power that only an Elder has. */
public final class ElderPowerTests {

    @GameTest
    public void oldCinderKeepsFireOff(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        var damage = player.damageSources();
        wear(player, OldCinderModule.TYPE);
        player.hurtServer(helper.getLevel(), damage.lava(), 4);
        player.hurtServer(helper.getLevel(), damage.onFire(), 4);
        helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health in fire and lava");
        player.hurtServer(helper.getLevel(), damage.cactus(), 4);
        helper.assertTrue(player.getHealth() < player.getMaxHealth(), "Anything else still hurts");
        player.setHealth(player.getMaxHealth());
        player.damageCooldownTime = 0;
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        player.hurtServer(helper.getLevel(), damage.lava(), 4);
        helper.assertTrue(player.getHealth() < player.getMaxHealth(), "Without it, lava burns");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void oldCinderSwimsInLava(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(2, 1, 2, 6, 5, 6)) {
            boolean isInside = pos.getX() > 2 && pos.getX() < 6 && pos.getZ() > 2 && pos.getZ() < 6 && pos.getY() > 1;
            helper.setBlock(pos, isInside ? Blocks.LAVA : Blocks.STONE);
        }
        ServerPlayer player = Fixtures.player(helper, new Vec3(4.5, 2.5, 4.5));
        // Looks at what it stands in.
        player.baseTick();
        helper.assertValueEqual(speedLeft(player), 0.5, "share of the speed that lava leaves");
        player.setSprinting(true);
        player.updateSwimming();
        helper.assertFalse(player.isSwimming(), "Nobody swims in lava");
        wear(player, OldCinderModule.TYPE);
        player.setSprinting(false);
        helper.assertValueEqual(speedLeft(player), 0.8, "share of the speed that is left, as in water");
        player.setSprinting(true);
        player.updateSwimming();
        helper.assertTrue(player.isSwimming(), "It swims");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void grandmotherShellShrugsOffAHit(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        BeastEntity attacker = Fixtures.beast(helper, EmberwolfModule.TYPE, 1, Fixtures.MIDDLE.add(1, 0, 0));
        attacker.setNoAi(true);
        var bite = player.damageSources().mobAttack(attacker);
        wear(player, GrandmotherShellModule.TYPE);
        player.setShiftKeyDown(true);
        player.hurtServer(helper.getLevel(), player.damageSources().starve(), 1);
        helper.assertValueEqual(player.getHealth(), player.getMaxHealth() - 1, "health after hunger, which isn't a hit");
        player.damageCooldownTime = 0;
        player.hurtServer(helper.getLevel(), bite, 4);
        helper.assertValueEqual(player.getHealth(), player.getMaxHealth() - 1, "health after the first hit");
        player.hurtServer(helper.getLevel(), bite, 4);
        helper.assertTrue(player.getHealth() < player.getMaxHealth() - 1, "The second hit hurts");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** How much of its speed the player still has after one tick in what it stands in. */
    private static double speedLeft(ServerPlayer player) {
        player.setDeltaMovement(0.1, 0, 0);
        player.travel(Vec3.ZERO);
        return Math.round(player.getDeltaMovement().x * 1000) / 100.0;
    }

    /** Puts on a chestplate that holds the Elder this boss leaves. */
    private static void wear(ServerPlayer player, BossType<?> boss) {
        ItemStack chestplate = new ItemStack(Items.DIAMOND_CHESTPLATE);
        BeastItems.put(chestplate, new BoundBeast(boss.beast().id(), BoundBeast.MAX_LEVEL, true));
        player.setItemSlot(EquipmentSlot.CHEST, chestplate);
    }
}
