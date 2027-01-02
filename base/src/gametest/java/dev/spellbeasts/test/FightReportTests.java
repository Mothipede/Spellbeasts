package dev.spellbeasts.test;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.bat.BatModule;
import dev.spellbeasts.beast.cinder.CinderModule;
import dev.spellbeasts.beast.dartfrog.DartfrogModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.goldwing.GoldwingModule;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.beast.icebear.IceBearModule;
import dev.spellbeasts.beast.kitefox.KitefoxModule;
import dev.spellbeasts.beast.lavalizard.LavaLizardModule;
import dev.spellbeasts.beast.leadtoad.LeadtoadModule;
import dev.spellbeasts.beast.mendingstag.MendingStagModule;
import dev.spellbeasts.beast.mockmonkey.MockmonkeyModule;
import dev.spellbeasts.beast.mothershell.MotherShellModule;
import dev.spellbeasts.beast.newt.NewtModule;
import dev.spellbeasts.beast.nineblades.NineBladesModule;
import dev.spellbeasts.beast.owl.OwlModule;
import dev.spellbeasts.beast.penguin.PenguinModule;
import dev.spellbeasts.beast.quarrymole.QuarrymoleModule;
import dev.spellbeasts.beast.quietone.QuietOneModule;
import dev.spellbeasts.beast.rattlequill.RattlequillModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.beast.rimehare.RimehareModule;
import dev.spellbeasts.beast.riptail.RiptailModule;
import dev.spellbeasts.beast.rockbeetle.RockBeetleModule;
import dev.spellbeasts.beast.scorpion.ScorpionModule;
import dev.spellbeasts.beast.squid.SquidModule;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.beast.switchtail.SwitchtailModule;
import dev.spellbeasts.beast.thousandshard.ThousandshardModule;
import dev.spellbeasts.beast.webspider.WebSpiderModule;
import dev.spellbeasts.binder.BinderModule;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Shows how each creature chooses its attacks, and how hard it is. Three players in diamond armour fight it in turn: one who
 * sticks to it and only hits, one who stays far away and shoots, and one who heeds its warnings and hits it in between. The
 * log tells for each how often it chose which attack, from how far away, and who would have won. The line {@code DIFFICULTY}
 * puts all of that into the one number of the ladder in {@code docs/FIGHTS.md}.
 *
 * <p>It proves nothing by itself and takes a while, so it only runs when asked: {@code gradlew :base:runGameTest
 * -Ptests=fight_report -Pfights}.
 */
public final class FightReportTests {
    /**
     * How the player fights. Whoever reads also jumps over waves and chains and walks out of marks and blades. That one only shows
     * what skill is worth, so it comes with "-Preads" and doesn't count for the number.
     */
    public enum Style { HUGS, SHOOTS, HEEDS, READS }

    private static final boolean WITH_READS = Boolean.getBoolean("spellbeasts.fights.reads");

    public static final int AT_MOST = 200000;
    /** For each way of fighting it, usual and rare. */
    public static final int TICKS = Integer.getInteger("spellbeasts.fights", 0);
    /** Only these creatures, with commas between them, or null for all. */
    public static final @Nullable String ONLY = System.getProperty("spellbeasts.fights.of");
    public static final String GEAR = System.getProperty("spellbeasts.fights.gear", "");
    private static final boolean BEST_GEAR = GEAR.equals("best");
    public static final int SIZE = 44;
    public static final Vec3 MIDDLE = new Vec3(22, 4, 22);
    /** From the middle to where the player turns back, in blocks. */
    private static final double EDGE = 20.5;
    private static final double ARM = 3;
    private static final double SHOOTS_FROM = 11;
    private static final int SHOT_EVERY = 25;
    /**
     * How often a player dies on the way to one win over an ordinary beast, on average. That is a 1 on the ladder. The number
     * goes by the square root, so a 2 has twice the health and also hits twice as hard.
     */
    private static final double DEATHS_FOR_ONE = 1 / 3.0;
    /** What the player sees is this many ticks old. */
    private static final int LATE = 7;
    /** Their aim follows a moving creature this many ticks late and is off by so many degrees, so small and quick ones are hard to hit. */
    private static final int AIM_LATE = 3;
    private static final float AIM_OFF = 5;
    private static final float BOW_OFF = 1.5F;

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void anvilback(GameTestHelper helper) {
        report(helper, AnvilbackModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void bat(GameTestHelper helper) {
        report(helper, BatModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void dartfrog(GameTestHelper helper) {
        report(helper, DartfrogModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void emberwolf(GameTestHelper helper) {
        report(helper, EmberwolfModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void goldwing(GameTestHelper helper) {
        report(helper, GoldwingModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void gravemare(GameTestHelper helper) {
        report(helper, GravemareModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void hushmoth(GameTestHelper helper) {
        report(helper, HushmothModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void iceBear(GameTestHelper helper) {
        report(helper, IceBearModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void kitefox(GameTestHelper helper) {
        report(helper, KitefoxModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void lavaLizard(GameTestHelper helper) {
        report(helper, LavaLizardModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void leadtoad(GameTestHelper helper) {
        report(helper, LeadtoadModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void mendingStag(GameTestHelper helper) {
        report(helper, MendingStagModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void mockmonkey(GameTestHelper helper) {
        report(helper, MockmonkeyModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void newt(GameTestHelper helper) {
        report(helper, NewtModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void owl(GameTestHelper helper) {
        report(helper, OwlModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void penguin(GameTestHelper helper) {
        report(helper, PenguinModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void quarrymole(GameTestHelper helper) {
        report(helper, QuarrymoleModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void rattlequill(GameTestHelper helper) {
        report(helper, RattlequillModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void razorback(GameTestHelper helper) {
        report(helper, RazorbackModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void rimehare(GameTestHelper helper) {
        report(helper, RimehareModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void riptail(GameTestHelper helper) {
        report(helper, RiptailModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void rockBeetle(GameTestHelper helper) {
        report(helper, RockBeetleModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void scorpion(GameTestHelper helper) {
        report(helper, ScorpionModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void squid(GameTestHelper helper) {
        report(helper, SquidModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void stormheron(GameTestHelper helper) {
        report(helper, StormheronModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void switchtail(GameTestHelper helper) {
        report(helper, SwitchtailModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void webSpider(GameTestHelper helper) {
        report(helper, WebSpiderModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void cinder(GameTestHelper helper) {
        report(helper, CinderModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void motherShell(GameTestHelper helper) {
        report(helper, MotherShellModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void nineBlades(GameTestHelper helper) {
        report(helper, NineBladesModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void quietOne(GameTestHelper helper) {
        report(helper, QuietOneModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void thousandshard(GameTestHelper helper) {
        report(helper, ThousandshardModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void catcher(GameTestHelper helper) {
        report(helper, List.of(BinderModule.CATCHER), false);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void guard(GameTestHelper helper) {
        report(helper, List.of(BinderModule.GUARD), false);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void scribe(GameTestHelper helper) {
        report(helper, List.of(BinderModule.SCRIBE), false);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void keymaster(GameTestHelper helper) {
        report(helper, List.of(BinderModule.KEYMASTER), false);
    }

    /** Those of a camp, all at once. */
    @GameTest(structure = HitRates.GROUND, maxTicks = AT_MOST, skyAccess = true)
    public void camp(GameTestHelper helper) {
        report(helper, List.of(BinderModule.CATCHER, BinderModule.CATCHER, BinderModule.GUARD, BinderModule.SCRIBE), false);
    }

    static void report(GameTestHelper helper, BeastType<?> type) {
        report(helper, List.of(type.entity()), true);
    }

    private static void report(GameTestHelper helper, List<EntityType<? extends Fighter>> kinds, boolean hasRare) {
        if (TICKS == 0 || ONLY != null && !List.of(ONLY.split(",")).contains(nameOf(kinds))) {
            helper.succeed();
            return;
        }
        // As fast as the computer can.
        helper.getLevel().getServer().tickRateManager().requestGameToSprint(AT_MOST);
        List<Fight> fights = new ArrayList<>();
        for (Style style : styles()) {
            fights.add(new Fight(helper, kinds, style, false));
            if (hasRare) {
                fights.add(new Fight(helper, kinds, style, true));
            }
        }
        BlockPos.betweenClosed(0, 1, 0, SIZE - 1, 3, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        List<Fight> over = new ArrayList<>();
        int[] ticks = {0};
        helper.onEachTick(() -> {
            if (fights.isEmpty()) {
                return;
            }
            Fight fight = fights.getFirst();
            if (ticks[0] == 0) {
                fight.begin();
            }
            fight.tick();
            if (++ticks[0] == TICKS) {
                fight.end();
                over.add(fights.removeFirst());
                ticks[0] = 0;
                if (fights.isEmpty()) {
                    logDifficulty(over, false);
                    if (hasRare) {
                        logDifficulty(over, true);
                    }
                    helper.succeed();
                }
            }
        });
    }

    /** Those that the report is asked for. */
    public static List<Style> styles() {
        return WITH_READS ? List.of(Style.values()) : List.of(Style.HUGS, Style.SHOOTS, Style.HEEDS);
    }

    /** With a sword half the players heed its warnings. Everyone takes the better weapon for it, sword or bow, but not always. */
    public static void logDifficulty(List<? extends Fight> fights, boolean isRare) {
        Map<Style, Double> deaths = new EnumMap<>(Style.class);
        fights.stream().filter(fight -> fight.isRare == isRare).forEach(fight -> deaths.put(fight.style, fight.deathsForAWin()));
        double sword = (deaths.get(Style.HUGS) + deaths.get(Style.HEEDS)) / 2;
        double bow = deaths.get(Style.SHOOTS);
        double usual = (2 * Math.min(sword, bow) + Math.max(sword, bow)) / 3;
        Spellbeasts.LOGGER.info(String.format(Locale.ROOT, "DIFFICULTY %s%s %.2f (deaths for a win: careless sword %.2f, careful sword %.2f, bow %.2f%s)",
                fights.getFirst().name(), isRare ? "*" : "", Math.sqrt(usual / DEATHS_FOR_ONE),
                deaths.get(Style.HUGS), deaths.get(Style.HEEDS), bow,
                deaths.containsKey(Style.READS) ? String.format(Locale.ROOT, ", skilled sword %.2f", deaths.get(Style.READS)) : ""));
    }

    private static String nameOf(List<EntityType<? extends Fighter>> kinds) {
        return kinds.stream().map(kind -> BuiltInRegistries.ENTITY_TYPE.getKey(kind).getPath()).collect(Collectors.joining("+"));
    }

    /** One moment of an attack as the player sees it. */
    private record Seen(@Nullable Attack attack, Vec3 at, Vec3 facing) {
    }

    /** How often an attack was chosen, how often it hurt, and from how far away it began, all together. */
    private static final class Tally {
        private int tries;
        private int hits;
        private float hurt;
        private double distance;
    }

    /** One player against as many of them as it takes to fill the time. */
    public static class Fight {
        protected final GameTestHelper helper;
        /** All that come at once. */
        private final List<EntityType<? extends Fighter>> kinds;
        protected final Style style;
        protected final boolean isRare;
        private final Map<String, Tally> tallies = new TreeMap<>();
        /** How often each attack followed each other one. */
        private final Map<String, Map<String, Integer>> followers = new HashMap<>();
        private final Map<Fighter, Attack> doing = new HashMap<>();
        private final Map<Fighter, Boolean> wasWindingUp = new HashMap<>();
        private final Set<Fighter> lieOpen = new HashSet<>();
        private int timesOpen;
        private final Map<Fighter, Deque<Seen>> seen = new HashMap<>();
        /** Where the middle of each one was in the last ticks, oldest first. */
        private final Map<Fighter, Deque<Vec3>> middles = new HashMap<>();
        protected ServerPlayer player;
        private Legs legs;
        protected int ticks;
        private int side = 1;
        private int turnsIn;
        private int lastBegan;
        private int longestLull;
        protected int kills;
        /** The health of all of them when they came, and how much of the last ones was gone at the end. */
        private float healthAtFirst;
        private float lastProgress;
        private float hurt;
        private float biggest;
        private @Nullable String last;

        protected Fight(GameTestHelper helper, List<EntityType<? extends Fighter>> kinds, Style style, boolean isRare) {
            this.helper = helper;
            this.kinds = kinds;
            this.style = style;
            this.isRare = isRare;
        }

        public final void begin() {
            player = Fixtures.player(helper, MIDDLE);
            legs = new Legs(player);
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            player.setHealth(200);
            dress();
            spawn();
        }

        /** Gives the player everything they wear and hold. */
        protected void dress() {
            wear(EquipmentSlot.HEAD, Items.DIAMOND_HELMET, Items.NETHERITE_HELMET, Enchantments.PROTECTION, 4);
            wear(EquipmentSlot.CHEST, Items.DIAMOND_CHESTPLATE, Items.NETHERITE_CHESTPLATE, Enchantments.PROTECTION, 4);
            wear(EquipmentSlot.LEGS, Items.DIAMOND_LEGGINGS, Items.NETHERITE_LEGGINGS, Enchantments.PROTECTION, 4);
            wear(EquipmentSlot.FEET, Items.DIAMOND_BOOTS, Items.NETHERITE_BOOTS, Enchantments.PROTECTION, 4);
            wear(EquipmentSlot.MAINHAND, Items.DIAMOND_SWORD, Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5);
        }

        private void wear(EquipmentSlot slot, Item usual, Item best, ResourceKey<Enchantment> enchantment, int level) {
            ItemStack stack = new ItemStack(BEST_GEAR ? best : usual);
            if (BEST_GEAR) {
                stack.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment), level);
            }
            player.setItemSlot(slot, stack);
        }

        /** In a long fight armor would break and hunger would hurt. The report is about one life after another, so neither may. */
        private void mend() {
            player.getFoodData().setFoodLevel(20);
            if (player.getMainHandItem().isEmpty()) {
                // A Goldwing has it. This player has brought a second one.
                dress();
            }
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                player.getItemBySlot(slot).setDamageValue(0);
            }
        }

        protected final double deathsForAWin() {
            return hurt / 20 / Math.max(0.1, kills + lastProgress);
        }

        /** How much of the last ones is gone. */
        protected float progress() {
            return 1 - (float) creatures().stream().mapToDouble(Fighter::getHealth).sum() / healthAtFirst;
        }

        public void end() {
            lastProgress = Math.max(0, progress());
            creatures().forEach(Entity::discard);
            Fixtures.leave(player);
            int tries = tallies.values().stream().mapToInt(tally -> tally.tries).sum();
            int same = followers.entrySet().stream().mapToInt(from -> from.getValue().getOrDefault(from.getKey(), 0)).sum();
            int likely = followers.values().stream().mapToInt(next -> next.values().stream().mapToInt(Integer::intValue).max().orElse(0)).sum();
            StringBuilder attacks = new StringBuilder();
            tallies.forEach((name, tally) -> attacks.append(String.format(Locale.ROOT, " %s %d/%d@%.1f=%.1f", name, tally.hits, tally.tries, tally.distance / Math.max(1, tally.tries), tally.hurt / Math.max(1, tally.tries))));
            Spellbeasts.LOGGER.info(String.format(Locale.ROOT, "FIGHT %s%s %s: beaten %d in %d s each, deaths %.1f, biggest blow %.1f, open %d times, attacks %d, lull %.1f s, same again %d %%, foreseeable %d %% |%s",
                    name(), isRare ? "*" : "", style, kills, Math.round(ticks / 20 / Math.max(0.1, kills + lastProgress)), hurt / 20, biggest, timesOpen, tries, longestLull / 20.0,
                    100 * same / Math.max(1, tries - 1), 100 * likely / Math.max(1, tries - 1), attacks));
        }

        protected String name() {
            return nameOf(kinds);
        }

        protected void spawn() {
            kinds.forEach(this::spawn);
        }

        private void spawn(EntityType<? extends Fighter> type) {
            ServerLevel level = helper.getLevel();
            Fighter creature = type.create(level, EntitySpawnReason.COMMAND);
            Vec3 at = helper.absoluteVec(MIDDLE.add(player.getX() > helper.absoluteVec(MIDDLE).x ? -8 : 8, 0, 0));
            creature.snapTo(at.x, at.y, at.z, 90, 0);
            creature.setBeastLevel(3);
            creature.finalizeSpawn(level, level.getCurrentDifficultyAt(creature.blockPosition()), EntitySpawnReason.COMMAND, null);
            if (isRare) {
                ((BeastEntity) creature).setRare(true);
            }
            level.addFreshEntity(creature);
            creature.setTarget(player);
        }

        protected List<Fighter> creatures() {
            AABB ground = helper.getBounds().inflate(4, 30, 4);
            return helper.getLevel().getEntitiesOfClass(Fighter.class, ground, creature -> kinds.contains(creature.getType()) && creature.isAlive());
        }

        /** Whether it is won when none of them is there. */
        protected boolean isWon() {
            return true;
        }

        /** What the numbers of an attack are kept under. */
        protected String attackName(Fighter creature, Attack attack) {
            return attack.name();
        }

        protected void onHurt(float lost) {
        }

        public final void tick() {
            ticks++;
            mend();
            List<Fighter> creatures = creatures();
            if (creatures.isEmpty()) {
                lastBegan = ticks;
                if (isWon()) {
                    kills++;
                    spawn();
                } else {
                    countHurt();
                    player.doTick();
                }
                return;
            }
            // The others of a pack come a moment later.
            healthAtFirst = Math.max(healthAtFirst, (float) creatures.stream().mapToDouble(Fighter::getHealth).sum());
            creatures.forEach(this::watch);
            for (Fighter creature : creatures) {
                Deque<Vec3> last = middles.computeIfAbsent(creature, key -> new ArrayDeque<>());
                last.addLast(creature.getBoundingBox().getCenter());
                if (last.size() > AIM_LATE + 1) {
                    last.removeFirst();
                }
            }
            countHurt();
            player.doTick();
            Fighter foe = creatures.getFirst();
            for (Fighter creature : creatures) {
                foe = creature.distanceToSqr(player) < foe.distanceToSqr(player) ? creature : foe;
            }
            Vec3 answer = null;
            for (Fighter creature : creatures) {
                Vec3 one = answerTo(creature);
                answer = answer == null ? one : answer;
            }
            legs.drift();
            walk(foe, style == Style.HEEDS || style == Style.READS ? answer : null);
            strike(foe);
        }

        private void countHurt() {
            if (player.getHealth() < player.getMaxHealth()) {
                float lost = player.getMaxHealth() - player.getHealth();
                hurt += lost;
                biggest = Math.max(biggest, lost);
                onHurt(lost);
                Entity by = player.getLastDamageSource() == null ? null : player.getLastDamageSource().getEntity();
                // Fire, a fall, or something that one of them has left behind.
                Tally tally = by instanceof Fighter fighter && doing.containsKey(fighter) ? tallies.get(attackName(fighter, doing.get(fighter)))
                        : tallies.computeIfAbsent("other_" + (player.getLastDamageSource() == null ? "" : player.getLastDamageSource().getMsgId()), key -> new Tally());
                tally.hits++;
                tally.hurt += lost;
                player.setHealth(player.getMaxHealth());
            }
        }

        /** As far towards this goal as the ground goes. Into the corners too, or nobody could reach a creature that stands there. */
        private Vec3 keepIn(Vec3 goal) {
            Vec3 middle = helper.absoluteVec(MIDDLE);
            return new Vec3(Math.clamp(goal.x, middle.x - EDGE, middle.x + EDGE), goal.y, Math.clamp(goal.z, middle.z - EDGE, middle.z + EDGE));
        }

        private void walk(Fighter foe, @Nullable Vec3 answer) {
            Vec3 out = player.position().subtract(foe.position()).multiply(1, 0, 1);
            Vec3 away = out.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : out.normalize();
            if (--turnsIn <= 0) {
                side = -side;
                turnsIn = Mth.nextInt(player.getRandom(), 8, 24);
            }
            Vec3 goal = answer != null ? answer : style == Style.SHOOTS
                    ? foe.position().add(away.yRot(side * 0.4F).scale(SHOOTS_FROM)) : foe.position().add(away.scale(foe.getBbWidth() / 2 + 1.5));
            Vec3 there = keepIn(goal);
            if (style == Style.SHOOTS && out.horizontalDistance() < ARM && there.subtract(player.position()).horizontalDistance() < 1) {
                // With the back to the wall there is only one way left: past it.
                there = keepIn(player.position().add(away.yRot(side * Mth.HALF_PI).scale(3)).subtract(away.scale(3)));
            }
            if (style == Style.READS) {
                FloorReader floor = new FloorReader(player, LATE);
                legs.walkTo(floor.safeWay(there), 0, floor.isTimeToJump());
            } else {
                legs.walkTo(there, 0, false);
            }
            player.lookAt(EntityAnchorArgument.Anchor.EYES, foe.getBoundingBox().getCenter());
        }

        private void strike(Fighter foe) {
            if (style == Style.SHOOTS) {
                if (ticks % SHOT_EVERY == 0 && player.hasLineOfSight(foe)) {
                    Arrow arrow = new Arrow(EntityTypes.ARROW, helper.getLevel());
                    arrow.setOwner(player);
                    arrow.setPos(player.getEyePosition());
                    Vec3 to = foe.getBoundingBox().getCenter().subtract(player.getEyePosition());
                    if (!GEAR.isEmpty()) {
                        // As Power V does.
                        arrow.setBaseDamage(5);
                    }
                    Vec3 way = unsteady(to.add(0, to.horizontalDistance() * 0.03, 0), BOW_OFF);
                    arrow.shoot(way.x, way.y, way.z, 3, 0);
                    helper.getLevel().addFreshEntity(arrow);
                }
            } else if (foe.getBoundingBox().distanceToSqr(player.getEyePosition()) < ARM * ARM && player.getAttackStrengthScale(0) >= 1) {
                Vec3 eyes = player.getEyePosition();
                Vec3 blow = unsteady(middles.get(foe).getFirst().subtract(eyes), AIM_OFF).normalize().scale(ARM);
                if (foe.getBoundingBox().contains(eyes) || foe.getBoundingBox().clip(eyes, eyes.add(blow)).isPresent()) {
                    player.attack(foe);
                }
                player.resetAttackStrengthTicker();
            }
        }

        private Vec3 unsteady(Vec3 way, float degrees) {
            float off = degrees * Mth.DEG_TO_RAD;
            return way.yRot((float) player.getRandom().nextGaussian() * off).add(0, player.getRandom().nextGaussian() * off * way.length(), 0);
        }

        /** Out of the line it faces, or straight back from a blow all round, once the player has noticed. */
        private @Nullable Vec3 answerTo(Fighter creature) {
            Deque<Seen> moments = seen.computeIfAbsent(creature, key -> new ArrayDeque<>());
            Attack attack = creature.currentAttack();
            // While it stands there afterwards is the time to hit it.
            boolean isOver = attack != null && !creature.isWindingUp() && Poses.attackTicks(creature) >= attack.windUp() + attack.active();
            moments.addLast(new Seen(isOver ? null : attack, creature.position(), Vec3.directionFromRotation(0, creature.yBodyRot)));
            if (moments.size() <= LATE) {
                return null;
            }
            Seen then = moments.removeFirst();
            if (then.attack == null || then.attack.damage() <= 0 || isOver) {
                return null;
            }
            Vec3 from = player.position().subtract(then.at).multiply(1, 0, 1);
            Vec3 left = then.facing.yRot(Mth.HALF_PI);
            Vec3 way = HitRates.BACK_OFF.contains(then.attack.name()) ? from : left.scale(from.dot(left) >= 0 ? 1 : -1);
            return player.position().add(way.normalize().scale(3));
        }

        private void watch(Fighter creature) {
            if (creature.getTarget() != player) {
                creature.setTarget(player);
            }
            if (!creature.isOpen()) {
                lieOpen.remove(creature);
            } else if (lieOpen.add(creature)) {
                timesOpen++;
            }
            Attack attack = creature.currentAttack();
            boolean winds = creature.isWindingUp();
            if (attack != null && (attack != doing.get(creature) || winds && !wasWindingUp.getOrDefault(creature, false))) {
                doing.put(creature, attack);
                Tally tally = tallies.computeIfAbsent(attackName(creature, attack), key -> new Tally());
                tally.tries++;
                tally.distance += creature.distanceTo(player);
                longestLull = Math.max(longestLull, ticks - lastBegan);
                lastBegan = ticks;
                if (last != null) {
                    followers.computeIfAbsent(last, key -> new HashMap<>()).merge(attack.name(), 1, Integer::sum);
                }
                last = attack.name();
            }
            wasWindingUp.put(creature, winds);
        }
    }
}
