package dev.spellbeasts.beast.leadtoad;

import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Whom the Leadtoad's heavy stamp drags. In this package, because each client does it to its own player, and the server tests
 * have no client. {@code LeadtoadScenes} drags a real one.
 */
public final class LeadtoadDragTests {

    @GameTest
    public void itDragsPlayersInSightOnly(GameTestHelper helper) {
        Fixtures.floor(helper);
        for (int y = 2; y < 5; y++) {
            for (int z = 0; z < 3; z++) {
                helper.setBlock(5, y, z, Blocks.STONE);
            }
        }
        Leadtoad toad = (Leadtoad) Fixtures.beast(helper, LeadtoadModule.TYPE, 3, new Vec3(3.5, 2, 1.5));
        assertDragged(helper, toad, new Vec3(3.5, 2, 6.5), true);
        // Behind the wall, too high above it, and too far away.
        assertDragged(helper, toad, new Vec3(7.5, 2, 1.5), false);
        assertDragged(helper, toad, new Vec3(3.5, 8.5, 4.5), false);
        assertDragged(helper, toad, new Vec3(0.5, 2, 7.5), false);
        helper.succeed();
    }

    private static void assertDragged(GameTestHelper helper, Leadtoad toad, Vec3 at, boolean expected) {
        ServerPlayer player = Fixtures.player(helper, at);
        player.setDeltaMovement(Vec3.ZERO);
        toad.drag(player);
        Vec3 speed = player.getDeltaMovement();
        helper.assertValueEqual(speed.dot(toad.position().subtract(player.position())) > 0, expected, "dragged from " + at);
        helper.assertValueEqual(speed.horizontalDistance() > 0, expected, "moved at " + at);
        Fixtures.leave(player);
    }
}
