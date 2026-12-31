package dev.spellbeasts.beast;

import dev.spellbeasts.test.Fixtures;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What every spell boss is tested for. */
public final class BossChecks {
    /** With somebody who comes and goes, it does all it can. */
    public static void usesAllItsAttacks(GameTestHelper helper, BeastType<? extends SpellBoss> type, Vec3 place) {
        BlockPos.betweenClosed(0, 1, 0, 43, 1, 43).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        ServerPlayer player = Fixtures.player(helper, place.add(0, 0, 4));
        SpellBoss beast = helper.spawn(type.entity(), place);
        beast.setBeastLevel(3);
        Set<Attack> seen = new HashSet<>();
        RandomSource random = RandomSource.create(3);
        helper.onEachTick(() -> {
            player.setHealth(20);
            beast.setHealth(beast.getMaxHealth() / 2);
            beast.setTarget(player);
            if (beast.currentAttack() == null) {
                // Back to the middle, so that it doesn't reach the tests next to this one.
                beast.snapTo(helper.absoluteVec(place));
                // In front of it, beside it or behind it, close or further off.
                Vec3 side = Vec3.directionFromRotation(0, beast.yBodyRot + random.nextInt(4) * 90);
                player.snapTo(helper.absoluteVec(place).add(side.scale(random.nextInt(10))));
            } else {
                seen.add(beast.currentAttack());
                if (Poses.attackTicks(beast) == beast.currentAttack().windUp() - 1 && random.nextBoolean()) {
                    // Gets out of the way of every second one.
                    player.snapTo(helper.absoluteVec(place).add(Vec3.directionFromRotation(0, beast.yBodyRot + 100).scale(8)));
                }
            }
        });
        helper.succeedWhen(() -> {
            List<String> missing = type.attacks().stream().filter(attack -> !seen.contains(attack)).map(Attack::name).toList();
            helper.assertTrue(missing.isEmpty(), "Not yet: " + missing);
            Fixtures.leave(player);
        });
    }

    private BossChecks() {
    }
}
