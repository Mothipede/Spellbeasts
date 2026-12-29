package dev.spellbeasts.boss.longthunder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.boss.BossTests;
import dev.spellbeasts.boss.Hunter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Whole fights against Long Thunder. */
public final class LongThunderFightTests {
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = Hunter.AT_MOST)
    public void wholeFight(GameTestHelper helper) {
        fight(helper, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = Hunter.AT_MOST)
    public void wholeFightWellEquipped(GameTestHelper helper) {
        fight(helper, true);
    }

    private static void fight(GameTestHelper helper, boolean isWellEquipped) {
        Musician hunter = new Musician(helper, isWellEquipped);
        hunter.fight(Set.of(LongThunder.VOLLEY, LongThunder.DIVE, LongThunder.GALE, LongThunder.SPOKES, LongThunder.BALLS), () -> {
            Spellbeasts.LOGGER.info("Long Thunder's phases: {}, songs that the player began to answer: {}", hunter.used, hunter.songs);
            for (int phase = 1; phase <= 3; phase++) {
                // Three attacks, one more in each new phase, and the change to it. The first one follows the waking instead.
                helper.assertValueEqual(hunter.used.get(phase).size(), 3 + phase, "kinds of attacks in phase " + phase);
            }
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(StormThing.class, hunter.inside()).isEmpty(), "Nothing of its lightning is left");
        });
    }

    /** Runs from rod to rod in the right order, and otherwise after the bird. */
    private static final class Musician extends Hunter<LongThunder> {
        /** How close one has to be to use a rod. */
        private static final double ARM = 2.5;

        private final Map<Integer, Set<String>> used = new TreeMap<>();
        private final List<Integer> songs = new ArrayList<>();
        /** Notes of this song that are done. */
        private int played;

        private Musician(GameTestHelper helper, boolean isWellEquipped) {
            super(helper, LongThunderModule.TYPE, isWellEquipped);
        }

        @Override
        protected void play() {
            if (boss.currentAttack() != null) {
                used.computeIfAbsent(boss.phase(), phase -> new TreeSet<>()).add(boss.currentAttack().name());
            }
            if (!boss.song().isAnswering()) {
                played = 0;
                walkTo(boss.position(), 2.2);
                return;
            }
            List<Integer> notes = boss.song().notes();
            BlockPos rod = LongThunderArena.rod(lectern.arena(), notes.get(played));
            walkTo(Vec3.atBottomCenterOf(rod), ARM - 0.1);
            if (Vec3.atBottomCenterOf(rod).subtract(player.position()).horizontalDistance() < ARM) {
                if (played++ == 0) {
                    songs.add(notes.size());
                }
                player.gameMode.useItemOn(player, player.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(rod), Direction.UP, rod, false));
            }
        }
    }
}