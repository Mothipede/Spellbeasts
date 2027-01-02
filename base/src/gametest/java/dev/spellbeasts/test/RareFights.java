package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Lets a beast fight as it likes for a while, and looks at which attacks it chose. For the arena of 24 x 8 x 24 blocks. */
public final class RareFights {
    private static final int SIZE = 24;

    /**
     * Against somebody who walks up to it and away from it again, so that it has a use for everything it knows.
     *
     * @param rare whether it is a rare one. Then it has to use all its rare attacks at some point, and otherwise none
     * @param ticks how long it has for that
     */
    public static <T extends BeastEntity> void assertUsesAll(GameTestHelper helper, BeastType<T> type, boolean rare, int ticks) {
        BlockPos.betweenClosed(0, 1, 0, SIZE - 1, 1, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        ServerPlayer player = Fixtures.player(helper, new Vec3(12, 2, 12));
        T beast = helper.spawn(type.entity(), new Vec3(12, 2, 4));
        beast.setBeastLevel(3);
        beast.setRare(rare);
        beast.setTarget(player);
        Set<Attack> used = new HashSet<>();
        helper.onEachTick(() -> {
            player.setHealth(player.getMaxHealth());
            if (beast.currentAttack() != null) {
                used.add(beast.currentAttack());
                if (rare && used.containsAll(type.rareAttacks())) {
                    Fixtures.leave(player);
                    helper.succeed();
                }
            } else if (helper.getTick() % 100 == 0) {
                // By turns next to it and at the other end.
                boolean isNear = helper.getTick() % 200 == 0;
                Vec3 middle = helper.absoluteVec(new Vec3(12, 2, 12));
                Vec3 at = isNear ? beast.position().add(middle.subtract(beast.position()).normalize().scale(2.5))
                        : middle.subtract(beast.position().subtract(middle).normalize().scale(4));
                player.snapTo(at.x, middle.y, at.z);
            }
        });
        helper.runAfterDelay(ticks, () -> {
            List<Attack> expected = rare ? type.rareAttacks() : List.of();
            List<Attack> seen = type.rareAttacks().stream().filter(used::contains).toList();
            Fixtures.leave(player);
            helper.assertValueEqual(seen, expected, "rare attacks among " + used);
            helper.succeed();
        });
    }

    private RareFights() {
    }
}
