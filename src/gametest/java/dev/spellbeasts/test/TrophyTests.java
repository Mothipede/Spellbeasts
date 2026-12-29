package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.trophy.Trophies;
import dev.spellbeasts.trophy.Trophy;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** The small beasts for the shelf. */
public final class TrophyTests {
    private static final Trophy MARE = new Trophy(GravemareModule.TYPE.id(), false);

    @GameTest
    public void theFirstWinGivesOneAndTheFirstRareOneAnother(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        for (int i = 0; i < 2; i++) {
            for (boolean isRare : new boolean[] {false, true}) {
                BeastEntity mare = Fixtures.beast(helper, GravemareModule.TYPE, 3, MIDDLE);
                mare.setRare(isRare);
                Trophies.award(player, mare);
                mare.discard();
            }
        }
        helper.assertValueEqual(player.getInventory().countItem(Trophies.ITEM), 2, "trophies");
        helper.assertTrue(player.getInventory().contains(stack -> MARE.equals(Trophies.in(stack))), "The ordinary one is missing");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void itKeepsItsBeastWhenItIsPutDownAndTakenAway(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Trophy rare = new Trophy(GravemareModule.TYPE.id(), true);
        BlockPos floor = new BlockPos(2, 1, 2);
        helper.setBlock(floor, Blocks.STONE);
        player.setItemInHand(InteractionHand.MAIN_HAND, Trophies.of(rare));
        helper.placeAt(player, player.getMainHandItem(), floor, net.minecraft.core.Direction.UP);
        helper.assertBlockPresent(Trophies.BLOCK, floor.above());
        helper.getLevel().destroyBlock(helper.absolutePos(floor.above()), true);
        ItemStack dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds()).stream().map(ItemEntity::getItem)
                .filter(stack -> stack.is(Trophies.ITEM)).findFirst().orElse(ItemStack.EMPTY);
        helper.assertTrue(ItemStack.isSameItemSameComponents(dropped, Trophies.of(rare)), "It dropped " + dropped);
        Fixtures.leave(player);
        helper.succeed();
    }

    /** What a touch plays is found by its name. */
    @GameTest
    public void everyBeastOnAPlinthHasAVoice(GameTestHelper helper) {
        BeastTypes.all().stream().filter(type -> type.group() != null).forEach(type ->
                helper.assertTrue(new Trophy(type.id(), false).voice().isPresent(), type.id() + " has none"));
        helper.succeed();
    }
}
