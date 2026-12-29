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
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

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

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = Hunter.AT_MOST)
    public void wholeFightWithTheBestSword(GameTestHelper helper) {
        Musician hunter = new Musician(helper, true);
        hunter.takeBestSword();
        hunter.fight(Set.of(LongThunder.VOLLEY, LongThunder.DIVE, LongThunder.GALE), () -> {
        });
    }

    private static void fight(GameTestHelper helper, boolean isWellEquipped) {
        Musician hunter = new Musician(helper, isWellEquipped);
        hunter.fight(Set.of(LongThunder.VOLLEY, LongThunder.DIVE, LongThunder.GALE, LongThunder.SPOKES, LongThunder.BALLS), () -> {
            Spellbeasts.LOGGER.info("Long Thunder's phases: {}, songs that the player began to answer: {}, most ticks for an answer: {}",
                    hunter.used, hunter.songs, hunter.slowest);
            for (int phase = 1; phase <= 3; phase++) {
                // Three attacks, one more in each new phase, and the change to it. The first one follows the waking instead.
                helper.assertValueEqual(hunter.used.get(phase).size(), 3 + phase, "kinds of attacks in phase " + phase);
            }
        });
    }

    /** Runs from rod to rod in the right order, and otherwise after the bird. Blows and gusts push this player about. */
    private static final class Musician extends Hunter<LongThunder> {
        /** How close this player goes to use a rod, less than the game allows. */
        private static final double ARM = 2.5;
        /** Ticks to turn to the next rod and aim at it. */
        private static final int AIMING = 8;

        private final Map<Integer, Set<String>> used = new TreeMap<>();
        private final List<Integer> songs = new ArrayList<>();
        /** For each length of a song, the most ticks that the whole answer took. */
        private final Map<Integer, Integer> slowest = new TreeMap<>();
        /** Notes of this song that are done. */
        private int played;
        /** Ticks since the player may answer, and since the last note. */
        private int answering;
        private int sinceNote;
        private Vec3 drift = Vec3.ZERO;

        private Musician(GameTestHelper helper, boolean isWellEquipped) {
            super(helper, LongThunderModule.TYPE, isWellEquipped);
        }

        @Override
        protected void play() {
            if (boss.currentAttack() != null) {
                used.computeIfAbsent(boss.phase(), phase -> new TreeSet<>()).add(boss.currentAttack().name());
            }
            drift();
            if (!boss.song().isAnswering()) {
                played = 0;
                answering = 0;
                sinceNote = 0;
                closeIn();
                return;
            }
            answering++;
            sinceNote++;
            List<Integer> notes = boss.song().notes();
            BlockPos rod = LongThunderArena.rod(lectern.arena(), notes.get(played));
            legs.walkTo(Vec3.atBottomCenterOf(rod), 1.2, false);
            BlockHitResult aimedAt = aimAt(rod);
            if (aimedAt != null && sinceNote >= AIMING) {
                if (played++ == 0) {
                    songs.add(notes.size());
                }
                sinceNote = 0;
                player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, aimedAt);
                if (played == notes.size()) {
                    slowest.merge(played, answering, Math::max);
                }
            }
        }

        /** Moves the player by the push of a blow or a gust, which a real client does by itself. */
        private void drift() {
            Vec3 push = player.getDeltaMovement().multiply(1, 0, 1);
            player.setDeltaMovement(Vec3.ZERO);
            // It wears off as on any floor.
            drift = drift.scale(0.546).add(push);
            player.move(MoverType.SELF, drift);
        }

        /** What the player clicks on, or null while the rod is too far away or something is in front of it. */
        private @Nullable BlockHitResult aimAt(BlockPos rod) {
            Vec3 eye = player.getEyePosition();
            Vec3 goal = Vec3.atCenterOf(rod);
            if (goal.subtract(eye).horizontalDistance() > ARM || boss.getBoundingBox().clip(eye, goal).isPresent()) {
                return null;
            }
            BlockHitResult hit = player.level().clip(new ClipContext(eye, goal, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
            return hit.getBlockPos().equals(rod) && player.isWithinBlockInteractionRange(rod, 0) ? hit : null;
        }
    }
}