package dev.spellbeasts.boss.quietone;

import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SculkSensorBlock;
import net.minecraft.world.level.block.state.properties.SculkSensorPhase;
import net.minecraft.world.level.gameevent.GameEvent;

/** The Quiet One's own power as a bound Elder. */
public final class UnheardTests {
    private static final BlockPos SENSOR = new BlockPos(2, 2, 2);

    @GameTest(maxTicks = 100)
    public void ownerMakesNoVibrations(GameTestHelper helper) {
        Fixtures.floor(helper);
        helper.setBlock(SENSOR, Blocks.SCULK_SENSOR);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        wearElder(player);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> player.gameEvent(GameEvent.EAT))
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertTrue(phase(helper) == SculkSensorPhase.INACTIVE, "Nothing to feel");
                    player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                    player.gameEvent(GameEvent.EAT);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertTrue(phase(helper) != SculkSensorPhase.INACTIVE, "Without it, a sensor feels it");
                    Fixtures.leave(player);
                })
                .thenSucceed();
    }

    @GameTest
    public void wardenNoticesOnlyWhoHitsIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer owner = Fixtures.player(helper, Fixtures.MIDDLE);
        ServerPlayer other = Fixtures.player(helper, Fixtures.MIDDLE);
        wearElder(owner);
        Warden warden = helper.spawn(EntityTypes.WARDEN, new BlockPos(1, 2, 1));
        helper.assertTrue(warden.canTargetEntity(other), "It notices others");
        helper.assertFalse(warden.canTargetEntity(owner), "It doesn't notice the owner");
        warden.increaseAngerAt(owner);
        helper.assertValueEqual(warden.getAngerManagement().getActiveAnger(owner), 0, "anger at the owner");
        warden.hurtServer(helper.getLevel(), owner.damageSources().playerAttack(owner), 1);
        helper.assertTrue(warden.canTargetEntity(owner), "It knows who hit it");
        helper.assertTrue(warden.getAngerManagement().getActiveAnger(owner) > 0, "And is angry");
        Fixtures.leave(owner);
        Fixtures.leave(other);
        helper.succeed();
    }

    private static SculkSensorPhase phase(GameTestHelper helper) {
        return SculkSensorBlock.getPhase(helper.getBlockState(SENSOR));
    }

    private static void wearElder(ServerPlayer player) {
        ItemStack chestplate = new ItemStack(Items.DIAMOND_CHESTPLATE);
        BeastItems.put(chestplate, new BoundBeast(HushmothModule.TYPE.id(), BoundBeast.MAX_LEVEL, true));
        player.setItemSlot(EquipmentSlot.CHEST, chestplate);
    }
}
