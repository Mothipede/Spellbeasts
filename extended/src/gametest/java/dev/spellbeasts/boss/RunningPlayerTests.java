package dev.spellbeasts.boss;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.boss.fatherfathom.FatherFathomModule;
import dev.spellbeasts.boss.grandmothershell.GrandmotherShellModule;
import dev.spellbeasts.boss.hundredhide.HundredhideModule;
import dev.spellbeasts.boss.longthunder.LongThunderModule;
import dev.spellbeasts.boss.nineswords.NineSwordsModule;
import dev.spellbeasts.boss.oldcinder.OldCinderModule;
import dev.spellbeasts.boss.quietone.TheQuietOneModule;
import dev.spellbeasts.boss.slowwinter.SlowWinterModule;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.test.Legs;
import dev.spellbeasts.test.Runner;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Every boss in its last phase against a player who only runs about and never looks at a warning. That must not be a way to
 * get through a fight. The log has the numbers of every attack.
 */
public final class RunningPlayerTests {
    /** Enough for ten or more of most attacks. */
    private static final int TICKS = 6000;
    private static final int AT_MOST = TICKS + 100;
    /** The aim stands still this many ticks before an attack comes, and a person who watches turns so many after that. */
    private static final int LOCK = 6;
    private static final int LATE = 7;
    /** The least part of its attacks that has to hit someone who only runs. */
    private static final double LEAST = 0.2;

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void oldCinderAgainstCircles(GameTestHelper helper) {
        run(helper, OldCinderModule.TYPE, Runner.Way.CIRCLES);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void oldCinderAgainstRunningAway(GameTestHelper helper) {
        run(helper, OldCinderModule.TYPE, Runner.Way.RUNS_AWAY);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void oldCinderAgainstStrafing(GameTestHelper helper) {
        run(helper, OldCinderModule.TYPE, Runner.Way.STRAFES);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void longThunderAgainstCircles(GameTestHelper helper) {
        run(helper, LongThunderModule.TYPE, Runner.Way.CIRCLES);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void longThunderAgainstRunningAway(GameTestHelper helper) {
        run(helper, LongThunderModule.TYPE, Runner.Way.RUNS_AWAY);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void longThunderAgainstStrafing(GameTestHelper helper) {
        run(helper, LongThunderModule.TYPE, Runner.Way.STRAFES);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void grandmotherShellAgainstCircles(GameTestHelper helper) {
        run(helper, GrandmotherShellModule.TYPE, Runner.Way.CIRCLES);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void grandmotherShellAgainstRunningAway(GameTestHelper helper) {
        run(helper, GrandmotherShellModule.TYPE, Runner.Way.RUNS_AWAY);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void grandmotherShellAgainstStrafing(GameTestHelper helper) {
        run(helper, GrandmotherShellModule.TYPE, Runner.Way.STRAFES);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void theQuietOneAgainstCircles(GameTestHelper helper) {
        run(helper, TheQuietOneModule.TYPE, Runner.Way.CIRCLES);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void theQuietOneAgainstRunningAway(GameTestHelper helper) {
        run(helper, TheQuietOneModule.TYPE, Runner.Way.RUNS_AWAY);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void theQuietOneAgainstStrafing(GameTestHelper helper) {
        run(helper, TheQuietOneModule.TYPE, Runner.Way.STRAFES);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void fatherFathomAgainstCircles(GameTestHelper helper) {
        run(helper, FatherFathomModule.TYPE, Runner.Way.CIRCLES);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void fatherFathomAgainstRunningAway(GameTestHelper helper) {
        run(helper, FatherFathomModule.TYPE, Runner.Way.RUNS_AWAY);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void fatherFathomAgainstStrafing(GameTestHelper helper) {
        run(helper, FatherFathomModule.TYPE, Runner.Way.STRAFES);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void slowWinterAgainstCircles(GameTestHelper helper) {
        run(helper, SlowWinterModule.TYPE, Runner.Way.CIRCLES);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void slowWinterAgainstRunningAway(GameTestHelper helper) {
        run(helper, SlowWinterModule.TYPE, Runner.Way.RUNS_AWAY);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void slowWinterAgainstStrafing(GameTestHelper helper) {
        run(helper, SlowWinterModule.TYPE, Runner.Way.STRAFES);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void nineSwordsAgainstCircles(GameTestHelper helper) {
        run(helper, NineSwordsModule.TYPE, Runner.Way.CIRCLES);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void nineSwordsAgainstRunningAway(GameTestHelper helper) {
        run(helper, NineSwordsModule.TYPE, Runner.Way.RUNS_AWAY);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void nineSwordsAgainstStrafing(GameTestHelper helper) {
        run(helper, NineSwordsModule.TYPE, Runner.Way.STRAFES);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void hundredhideAgainstCircles(GameTestHelper helper) {
        run(helper, HundredhideModule.TYPE, Runner.Way.CIRCLES);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void hundredhideAgainstRunningAway(GameTestHelper helper) {
        run(helper, HundredhideModule.TYPE, Runner.Way.RUNS_AWAY);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST)
    public void hundredhideAgainstStrafing(GameTestHelper helper) {
        run(helper, HundredhideModule.TYPE, Runner.Way.STRAFES);
    }

    // Aimed at where a running player will be: whoever runs on is hit, whoever turns back when the aim stands still isn't

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void lungeMeetsWhoeverRunsOn(GameTestHelper helper) {
        cross(helper, OldCinderModule.TYPE, "lunge", -1.5, false, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void lungeMissesWhoeverTurnsBack(GameTestHelper helper) {
        cross(helper, OldCinderModule.TYPE, "lunge", -1.5, true, false);
    }

    /** So near, it goes straight for the player. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void lungeUpCloseMissesWhoeverRunsOn(GameTestHelper helper) {
        cross(helper, OldCinderModule.TYPE, "lunge", -5, -3.2, false, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void lungeALittleFurtherOffMissesWhoeverRunsOn(GameTestHelper helper) {
        cross(helper, OldCinderModule.TYPE, "lunge", -5, -2.7, false, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void stonesMeetWhoeverRunsOn(GameTestHelper helper) {
        cross(helper, GrandmotherShellModule.TYPE, "stones", 2, false, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void diveMeetsWhoeverRunsOn(GameTestHelper helper) {
        cross(helper, LongThunderModule.TYPE, "spear_dive", 2, false, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void diveMissesWhoeverTurnsBack(GameTestHelper helper) {
        cross(helper, LongThunderModule.TYPE, "spear_dive", 2, true, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void ploughMeetsWhoeverRunsOn(GameTestHelper helper) {
        cross(helper, GrandmotherShellModule.TYPE, "plough", 2, false, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void ploughMissesWhoeverTurnsBack(GameTestHelper helper) {
        cross(helper, GrandmotherShellModule.TYPE, "plough", 2, true, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void dustLineMeetsWhoeverRunsOn(GameTestHelper helper) {
        cross(helper, TheQuietOneModule.TYPE, "dust_line", 2, false, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void dustLineMissesWhoeverTurnsBack(GameTestHelper helper) {
        cross(helper, TheQuietOneModule.TYPE, "dust_line", 2, true, false);
    }

    private static void cross(GameTestHelper helper, BossType<?> type, String name, double z, boolean turnsBack, boolean hits) {
        cross(helper, type, name, -7, z, turnsBack, hits);
    }

    /** A player runs from this place to the other side, while the boss attacks from the far end of the arena. */
    private static void cross(GameTestHelper helper, BossType<?> type, String name, double x, double z, boolean turnsBack, boolean hits) {
        ArenaLecternBlockEntity lectern = BossTests.arena(helper, type);
        ServerPlayer player = BossTests.playerIn(helper, lectern);
        Boss boss = BossTests.wake(lectern, player);
        Attack attack = boss.attacks().stream().filter(each -> each.name().equals(name)).findFirst().orElseThrow();
        Vec3 middle = lectern.arena().standAt(0, 1, 0);
        // It only runs along a line here, so the way it would choose doesn't matter.
        Runner runner = new Runner(player, Runner.Way.RUNS_AWAY, middle, type.arena().radius);
        int[] ticks = new int[1];
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    Vec3 from = middle.add(0, 0, -7);
                    boss.snapTo(from.x, from.y, from.z, 0, 0);
                    boss.yBodyRot = 0;
                    player.snapTo(middle.add(x, 0, z));
                    boss.setTarget(player);
                    Poses.attack(boss, attack);
                })
                .thenExecuteFor(attack.windUp() + attack.active() + 5, () -> {
                    // A person needs a moment to see that the aim no longer moves.
                    boolean goesBack = turnsBack && ticks[0]++ >= attack.windUp() - LOCK + LATE;
                    runner.walkTo(middle.add(goesBack ? -11 : 11, 0, z));
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(player.getHealth() < player.getMaxHealth(), hits, name + " hits");
                    BossTests.leave(player, lectern);
                })
                .thenSucceed();
    }

    private static void run(GameTestHelper helper, BossType<?> type, Runner.Way way) {
        Fight fight = new Fight(helper, type, way);
        helper.onEachTick(fight::tick);
        helper.runAfterDelay(TICKS, () -> {
            double rate = fight.log();
            BossTests.leave(fight.player, fight.lectern);
            helper.assertTrue(rate >= LEAST, "Running about is a way to get through this fight: only " + rate + " of the attacks hit");
            helper.succeed();
        });
    }

    /** How often an attack came, and how often it hurt the player. */
    private static final class Count {
        private int attacks;
        private int hits;
        private boolean hasHit;
    }

    /** One boss, one player who runs, and who is hit by what. */
    private static final class Fight {
        private final Map<String, Count> counts = new TreeMap<>();
        private final ArenaLecternBlockEntity lectern;
        private final ServerPlayer player;
        private final Boss boss;
        private final Runner.Way way;
        private final Runner runner;
        /** Only for the pushes of blows and gusts. The runner has legs of its own. */
        private final Legs pushed;
        private @Nullable Attack current;
        private boolean wasWindingUp;
        /** The attack that began last. False moths and balls can still hit after it. */
        private @Nullable Count last;

        private Fight(GameTestHelper helper, BossType<?> type, Runner.Way way) {
            this.way = way;
            lectern = BossTests.arena(helper, type);
            player = BossTests.playerIn(helper, lectern);
            boss = BossTests.wake(lectern, player);
            runner = new Runner(player, way, lectern.arena().standAt(0, 1, 0), type.arena().radius - 2);
            pushed = new Legs(player);
        }

        private void tick() {
            if (boss.currentAttack() != Boss.PHASE_CHANGE) {
                if (boss.phase() < Boss.LAST_PHASE) {
                    // There it knows everything.
                    BossTests.hit(boss, player, 10000);
                } else {
                    count();
                }
            }
            player.setHealth(player.getMaxHealth());
            Fixtures.tick(player, 1);
            pushed.drift();
            runner.tick(boss);
        }

        private void count() {
            boolean isWindingUp = boss.isWindingUp();
            // The same one can follow itself without a pause, but its wind-up comes back.
            boolean isNew = boss.currentAttack() != null && (boss.currentAttack() != current || isWindingUp && !wasWindingUp);
            current = boss.currentAttack();
            wasWindingUp = isWindingUp;
            if (isNew && current.damage() == 0) {
                // A howl, or silk. The false moths have damage, although only their swoops do it.
                last = null;
            } else if (isNew) {
                last = counts.computeIfAbsent(current.name(), name -> new Count());
                last.attacks++;
                last.hasHit = false;
            }
            DamageSource source = player.getHealth() < player.getMaxHealth() ? player.getLastDamageSource() : null;
            // Nobody but the gale throws anyone against a wall.
            boolean isHurtByIt = source != null && (source.getEntity() == boss || source.is(DamageTypes.FLY_INTO_WALL));
            if (isHurtByIt && last != null && !last.hasHit) {
                last.hits++;
                last.hasHit = true;
            }
        }

        /** @return the part of the attacks that hit */
        private double log() {
            StringBuilder line = new StringBuilder();
            int attacks = 0;
            int hits = 0;
            for (Map.Entry<String, Count> each : counts.entrySet()) {
                line.append(' ').append(each.getKey()).append(' ').append(each.getValue().hits).append('/').append(each.getValue().attacks);
                attacks += each.getValue().attacks;
                hits += each.getValue().hits;
            }
            Spellbeasts.LOGGER.info("RATES {} {} {}:{}", boss.type().id().getPath(), way,
                    String.format(Locale.ROOT, "%.2f", hits / (double) attacks), line);
            return hits / (double) attacks;
        }
    }
}
