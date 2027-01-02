package dev.spellbeasts.test;

import dev.spellbeasts.beast.goldwing.Goldwing;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/** What Extended adds to {@link GoldwingTests}. */
public final class GoldwingExtendedTests {
    /** One that a Shifter has turned into fights, but it isn't saved, so it must not hold anyone's things. */
    @GameTest(maxTicks = 60)
    public void aBorrowedBirdFightsButNeverSteals(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = GoldwingTests.holding(helper, Items.DIAMOND, 5);
        Goldwing bird = GoldwingTests.bird(helper, 3, GoldwingTests.IN_THE_AIR);
        ExtendedFixtures.borrow(bird);
        // A shape hits harder than the beast itself, and a dead player would lose the diamonds too.
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100, 2));
        helper.assertTrue(bird.canAttack(player), "It should fight");
        GoldwingTests.begin(bird, player, "swoop");
        helper.runAfterDelay(35, () -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "The dive should have hurt");
            helper.assertValueEqual(player.getInventory().countItem(Items.DIAMOND), 5, "diamonds left");
            GoldwingTests.finish(helper, player, bird);
        });
    }

    // Whom it bothers

    @GameTest
    public void leavesThoseAloneWhoHoldNothing(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4.5, 2, 6.5));
        player.getInventory().setItem(20, new ItemStack(Items.DIAMOND));
        Goldwing bird = GoldwingTests.bird(helper, 3, GoldwingTests.IN_THE_AIR);
        helper.assertFalse(bird.canAttack(player), "It attacks someone with empty hands");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        helper.assertTrue(bird.canAttack(player), "It should want the stick");
        bird.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_INGOT));
        helper.assertFalse(bird.canAttack(player), "It wants more while its beak is full");
        GoldwingTests.hit(helper, bird, player, 1);
        helper.assertTrue(bird.canAttack(player), "It should fight back");
        GoldwingTests.finish(helper, player, bird);
    }

    @GameTest
    public void waitsAfterATheftAlsoWhenReloaded(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = GoldwingTests.holding(helper, Items.DIAMOND, 5);
        Goldwing bird = GoldwingTests.carrier(helper, GoldwingTests.IN_THE_AIR);
        bird.open(40);
        helper.assertFalse(bird.canAttack(player), "It steals again at once");
        Goldwing again = GoldwingTests.bird(helper, 3, GoldwingTests.IN_THE_AIR);
        helper.assertTrue(again.canAttack(player), "Another bird should want the diamonds");
        GoldwingTests.load(again, GoldwingTests.save(bird));
        helper.assertFalse(again.canAttack(player), "After loading it steals again at once");
        GoldwingTests.finish(helper, player, bird, again);
    }

    // Its loot

    /**
     * In free air, because it flies out of its own area. The padding keeps other tests away and lifts this one off the ground,
     * so the bird starts under it, where no walls are. It starts 31 blocks up, because a steep way down ends just beside the
     * perch. The land around is loaded, or it would find no place to sit.
     */
    @GameTest(maxTicks = 2000, padding = 34, environment = "spellbeasts_test:alone")
    public void itDropsTheLootWhereItLands(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ChunkPos middle = ChunkPos.containing(helper.absolutePos(BlockPos.ZERO));
        List<ChunkPos> land = ChunkPos.rangeClosed(middle, 2).toList();
        land.forEach(chunk -> level.setChunkForced(chunk.x(), chunk.z(), true));
        // Makes the land at once, with the two chunks around it that it needs to be awake. The test server runs a thousand ticks
        // in a second, so waiting for it by ticks would be a race against the disk.
        ChunkPos.rangeClosed(middle, 4).forEach(chunk -> level.getChunk(chunk.x(), chunk.z()));
        level.waitForEntities(middle, 2);
        Goldwing bird = GoldwingTests.bird(helper, 3, GoldwingTests.IN_THE_AIR);
        bird.snapTo(helper.absoluteVec(new Vec3(4.5, -4, 4.5)));
        Vec3 start = bird.position();
        // Looking down must not shorten its flight.
        bird.setXRot(80);
        // Something that no other test uses, because it flies out of this one.
        bird.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.RESIN_BRICK, 2));
        bird.setNoAi(true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(land.stream().allMatch(chunk -> level.isPositionEntityTicking(chunk.getMiddleBlockPosition(0))),
                        "The land isn't awake yet"))
                .thenExecute(() -> bird.setNoAi(false))
                .thenWaitUntil(() -> {
                    helper.assertTrue(bird.getMainHandItem().isEmpty(), "It is still carrying");
                    List<ItemEntity> found = GoldwingTests.onTheGroundAround(helper, Items.RESIN_BRICK, 2, 40);
                    helper.assertTrue(found.getFirst().distanceTo(bird) < 6, "The bricks are not where it landed");
                    double flown = bird.position().subtract(start).horizontalDistance();
                    helper.assertTrue(flown > 10 && flown < 23, "It should fly once, not " + flown + " blocks");
                    found.forEach(Entity::discard);
                    bird.discard();
                })
                .thenSucceed();
    }
}
