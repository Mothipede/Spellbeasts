package dev.spellbeasts.test;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.cinder.CinderModule;
import dev.spellbeasts.beast.mothershell.MotherShellModule;
import dev.spellbeasts.beast.nineblades.NineBladesModule;
import dev.spellbeasts.beast.quietone.QuietOneModule;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.beast.thousandshard.ThousandshardModule;
import dev.spellbeasts.binder.BinderModule;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Tells for every attack of a boss which ways out of it there are. A player stands in front of it and runs off in each of twelve
 * directions, once as soon as they have noticed the attack and once when its aim is fixed. They also jump over waves. The log
 * says how many of those ways were safe. None at all means that nobody can dodge it from there. Only runs when asked:
 * {@code gradlew :base:runGameTest -Ptests=dodge_report -Pfights -Pof=cinder}.
 */
public final class DodgeReportTests {
    private static final int SIZE = FightReportTests.SIZE;
    private static final Vec3 MIDDLE = FightReportTests.MIDDLE;
    private static final int WAYS = 12;
    /** Ticks until the player has noticed an attack, as in {@link FightReportTests}. */
    private static final int LATE = 7;
    /** The aim of every attack is fixed this many ticks before the blow. */
    private static final int AIM_LOCK = 6;
    /** What an attack leaves behind can still hurt for so long. */
    private static final int AFTERWARDS = 30;
    /** From the side of its body to the player, in blocks. */
    private static final double[] DISTANCES = {1.5, 6};

    @GameTest(structure = HitRates.GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void cinder(GameTestHelper helper) {
        report(helper, CinderModule.TYPE.entity());
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void motherShell(GameTestHelper helper) {
        report(helper, MotherShellModule.TYPE.entity());
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void nineBlades(GameTestHelper helper) {
        report(helper, NineBladesModule.TYPE.entity());
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void quietOne(GameTestHelper helper) {
        report(helper, QuietOneModule.TYPE.entity());
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void stormheron(GameTestHelper helper) {
        report(helper, StormheronModule.TYPE.entity());
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void thousandshard(GameTestHelper helper) {
        report(helper, ThousandshardModule.TYPE.entity());
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void keymaster(GameTestHelper helper) {
        report(helper, BinderModule.KEYMASTER);
    }

    private static void report(GameTestHelper helper, EntityType<? extends Fighter> type) {
        report(helper, BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath(), () -> type.create(helper.getLevel(), EntitySpawnReason.COMMAND));
    }

    /** One way to get out of one attack. Direction -1 stays. */
    private record Try(Attack attack, double distance, int direction, int startsAt) {
    }

    /** @param make a new one that is ready to fight, not in the world yet */
    public static void report(GameTestHelper helper, String name, Supplier<? extends Fighter> make) {
        if (FightReportTests.TICKS == 0 || FightReportTests.ONLY != null && !List.of(FightReportTests.ONLY.split(",")).contains(name)) {
            helper.succeed();
            return;
        }
        helper.getLevel().getServer().tickRateManager().requestGameToSprint(FightReportTests.AT_MOST);
        BlockPos.betweenClosed(0, 1, 0, SIZE - 1, 3, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        List<Try> tries = new ArrayList<>();
        for (Attack attack : make.get().attacks()) {
            for (double distance : DISTANCES) {
                tries.add(new Try(attack, distance, -1, LATE));
                for (int direction = 0; direction < WAYS; direction++) {
                    tries.add(new Try(attack, distance, direction, LATE));
                    tries.add(new Try(attack, distance, direction, Math.max(LATE, attack.windUp() - AIM_LOCK)));
                }
            }
        }
        new Run(helper, name, make, tries).start();
    }

    private static final class Run {
        private final GameTestHelper helper;
        private final String name;
        private final Supplier<? extends Fighter> make;
        private final List<Try> tries;
        private Fighter foe;
        private ServerPlayer player;
        private Legs legs;
        private Vec3 goal;
        private Attack doing;
        private int next;
        private int tick;
        private float hurt;
        /** Of the attack and distance that are being tried. */
        private int safe;
        private int all;
        private float most;
        private float standing;
        private final StringBuilder ways = new StringBuilder();

        private Run(GameTestHelper helper, String name, Supplier<? extends Fighter> make, List<Try> tries) {
            this.helper = helper;
            this.name = name;
            this.make = make;
            this.tries = tries;
        }

        private void start() {
            helper.onEachTick(() -> {
                if (next == tries.size()) {
                    return;
                }
                Try now = tries.get(next);
                if (foe == null) {
                    begin(now);
                }
                tick(now);
                tick++;
                boolean isOther = foe.currentAttack() != null && foe.currentAttack() != now.attack || tick > now.attack.length() && foe.currentAttack() != null;
                if (isOther || !foe.isAlive() || tick > now.attack.length() + AFTERWARDS) {
                    end(now);
                    if (++next == tries.size()) {
                        helper.succeed();
                    }
                }
            });
        }

        private void begin(Try now) {
            tick = 0;
            hurt = 0;
            foe = make.get();
            foe.setBeastLevel(Fighter.WILD_LEVEL);
            foe.snapTo(helper.absoluteVec(MIDDLE), 0, 0);
            foe.setYBodyRot(0);
            helper.getLevel().addFreshEntity(foe);
            player = Fixtures.player(helper, MIDDLE.add(0, 0, foe.getBbWidth() / 2 + now.distance));
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            player.setHealth(1000);
            legs = new Legs(player);
            goal = player.position();
            foe.setTarget(player);
            Poses.attack(foe, now.attack);
        }

        private void tick(Try now) {
            hurt += player.getMaxHealth() - player.getHealth();
            player.setHealth(player.getMaxHealth());
            player.doTick();
            legs.drift();
            if (tick == now.startsAt && now.direction >= 0) {
                goal = player.position().add(Vec3.directionFromRotation(0, now.direction * 360F / WAYS).scale(12));
            }
            legs.walkTo(goal, 0, tick >= now.startsAt && new FloorReader(player, LATE).isTimeToJump());
        }

        private void end(Try now) {
            hurt += player.getMaxHealth() - player.getHealth();
            foe.discard();
            foe = null;
            Fixtures.leave(player);
            // What is left in the world would hit the next one.
            helper.getLevel().getEntities((net.minecraft.world.entity.Entity) null, helper.getBounds().inflate(3, 30, 3), thing -> !(thing instanceof ServerPlayer)).forEach(net.minecraft.world.entity.Entity::discard);
            most = Math.max(most, hurt);
            if (now.direction < 0) {
                standing = hurt;
            } else {
                all++;
                if (hurt == 0) {
                    safe++;
                    ways.append(' ').append(now.direction * 360 / WAYS).append(now.startsAt == LATE ? "" : "late");
                }
            }
            Try after = next + 1 < tries.size() ? tries.get(next + 1) : null;
            if (after == null || after.attack != now.attack || after.distance != now.distance) {
                Spellbeasts.LOGGER.info(String.format(Locale.ROOT, "DODGE %s.%s from %.1f: %d of %d ways are safe, standing still costs %.1f, the worst way %.1f |%s",
                        name, now.attack.name(), now.distance, safe, all, standing, most, ways));
                safe = 0;
                all = 0;
                most = 0;
                ways.setLength(0);
            }
        }
    }
}
