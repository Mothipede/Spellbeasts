package dev.spellbeasts.shapeshifter;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.bookwild.BookwildItems;
import dev.spellbeasts.runesilver.LastLevel;
import dev.spellbeasts.test.DodgeReportTests;
import dev.spellbeasts.test.FightReportTests;
import dev.spellbeasts.test.FightReportTests.Fight;
import dev.spellbeasts.test.FightReportTests.Style;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The report of {@link FightReportTests} for whole fights against shapeshifters and The Founder, from the first shape to the win.
 * It also tells how much each shape costs. Only runs when asked: {@code gradlew :extended:runGameTest
 * -Ptests=shapeshifter_fight_report -Pfights=6000 -Pof=red_forest,founder}. Each player fights to the end of the fight that is
 * going on after so many ticks.
 */
public final class ShapeshifterFightReportTests {
    private static final String GROUND = "spellbeasts_test:running_ground";

    @GameTest(structure = GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void redForest(GameTestHelper helper) {
        report(helper, Lands.RED_FOREST);
    }

    @GameTest(structure = GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void goldenPlains(GameTestHelper helper) {
        report(helper, Lands.GOLDEN_PLAINS);
    }

    @GameTest(structure = GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void blackLakes(GameTestHelper helper) {
        report(helper, Lands.BLACK_LAKES);
    }

    @GameTest(structure = GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void caves(GameTestHelper helper) {
        report(helper, Lands.CAVES);
    }

    @GameTest(structure = GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void whiteGrove(GameTestHelper helper) {
        report(helper, Lands.WHITE_GROVE);
    }

    @GameTest(structure = GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void blackSpires(GameTestHelper helper) {
        report(helper, Lands.BLACK_SPIRES);
    }

    @GameTest(structure = GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void founder(GameTestHelper helper) {
        report(helper, null);
    }

    /** Which ways there are out of his own attacks: -Ptests=shapeshifter_fight_report -Pfights -Pof=founder_dodge. */
    @GameTest(structure = GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void founderDodge(GameTestHelper helper) {
        DodgeReportTests.report(helper, "founder_dodge", () -> {
            Founder founder = ShapeshifterModule.FOUNDER.entity().create(helper.getLevel(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            founder.setLands(Lands.RED_FOREST);
            founder.enter(Shapeshifter.State.ITSELF);
            return founder;
        });
    }

    /** @param lands of a shapeshifter, or null for The Founder */
    private static void report(GameTestHelper helper, @Nullable Lands lands) {
        String name = lands == null ? "founder" : lands.getSerializedName();
        if (FightReportTests.TICKS == 0 || FightReportTests.ONLY != null && !List.of(FightReportTests.ONLY.split(",")).contains(name)) {
            helper.succeed();
            return;
        }
        helper.getLevel().getServer().tickRateManager().requestGameToSprint(FightReportTests.AT_MOST);
        BlockPos.betweenClosed(0, 1, 0, FightReportTests.SIZE - 1, 3, FightReportTests.SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        // As the steps around an arena do, this keeps the shapes in.
        BlockPos.betweenClosed(0, 4, 0, FightReportTests.SIZE - 1, 13, FightReportTests.SIZE - 1).forEach(pos -> {
            if (pos.getX() % (FightReportTests.SIZE - 1) == 0 || pos.getZ() % (FightReportTests.SIZE - 1) == 0) {
                helper.setBlock(pos, Blocks.BARRIER);
            }
        });
        List<WholeFight> fights = new ArrayList<>(FightReportTests.styles().stream().map(style -> new WholeFight(helper, lands, name, style)).toList());
        List<WholeFight> over = new ArrayList<>();
        boolean[] hasBegun = {false};
        helper.onEachTick(() -> {
            if (fights.isEmpty()) {
                return;
            }
            WholeFight fight = fights.getFirst();
            if (!hasBegun[0]) {
                hasBegun[0] = true;
                fight.begin();
            }
            fight.tick();
            if (fight.isEnough()) {
                fight.end();
                over.add(fights.removeFirst());
                hasBegun[0] = false;
                if (fights.isEmpty()) {
                    FightReportTests.logDifficulty(over, false);
                    helper.succeed();
                }
            }
        });
    }

    /** What one of its shapes did in all fights, or it itself. */
    private static final class Part {
        private int times;
        private int ticks;
        private float hurt;
        private float biggest;
    }

    private static final class WholeFight extends Fight {
        /** Something is wrong if it takes longer than this after the time is up. */
        private static final int TOO_LONG = 30000;
        /** Ticks. A shape that lasts longer than this is written down. */
        private static final int STUCK_AFTER = 4000;
        /** From the middle to where the ground ends, in blocks. */
        private static final double EDGE = 20.5;

        private final @Nullable Lands lands;
        private final String name;
        private final Map<String, Part> parts = new TreeMap<>();
        private @Nullable Part now;
        private @Nullable Fighter before;
        private Shapeshifter one;
        private int shapes;
        private int longFor;
        private boolean isOver;

        private WholeFight(GameTestHelper helper, @Nullable Lands lands, String name, Style style) {
            super(helper, List.of(), style, false);
            this.lands = lands;
            this.name = name;
        }

        @Override
        protected String name() {
            return name;
        }

        @Override
        protected void spawn() {
            if (kills > 0 && ticks >= FightReportTests.TICKS) {
                isOver = true;
                return;
            }
            // The first win over The Founder changes what one wears.
            LastLevel.take(player);
            dress();
            one = (lands == null ? ShapeshifterModule.FOUNDER : ShapeshifterModule.SHAPESHIFTER).entity().create(helper.getLevel(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            one.setBeastLevel(Fighter.WILD_LEVEL);
            one.snapTo(helper.absoluteVec(FightReportTests.MIDDLE));
            if (lands != null) {
                one.setLands(lands);
            }
            helper.getLevel().addFreshEntity(one);
        }

        @Override
        protected void dress() {
            super.dress();
            if (FightReportTests.GEAR.equals("runesilver")) {
                wear(EquipmentSlot.HEAD, BookwildItems.RUNESILVER_HELMET, Enchantments.PROTECTION, 5);
                wear(EquipmentSlot.CHEST, BookwildItems.RUNESILVER_CHESTPLATE, Enchantments.PROTECTION, 5);
                wear(EquipmentSlot.LEGS, BookwildItems.RUNESILVER_LEGGINGS, Enchantments.PROTECTION, 5);
                wear(EquipmentSlot.FEET, BookwildItems.RUNESILVER_BOOTS, Enchantments.PROTECTION, 5);
                wear(EquipmentSlot.MAINHAND, BookwildItems.RUNESILVER_SWORD, Enchantments.SHARPNESS, 6);
            }
        }

        private void wear(EquipmentSlot slot, Item item, ResourceKey<Enchantment> enchantment, int level) {
            ItemStack stack = new ItemStack(item);
            stack.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment), level);
            player.setItemSlot(slot, stack);
        }

        /** Into the corners too, or a shape that stands there would never be beaten. */
        @Override
        protected Vec3 keepIn(Vec3 goal) {
            Vec3 middle = helper.absoluteVec(FightReportTests.MIDDLE);
            return new Vec3(Math.clamp(goal.x, middle.x - EDGE, middle.x + EDGE), goal.y, Math.clamp(goal.z, middle.z - EDGE, middle.z + EDGE));
        }

        @Override
        protected boolean isWon() {
            return !one.isAlive();
        }

        @Override
        protected float progress() {
            return 0;
        }

        /** The shape, or itself when it can be hurt. */
        @Override
        protected List<Fighter> creatures() {
            BeastEntity shape = one.shape();
            Fighter foe = shape != null && shape.isAlive() ? shape : one.isAlive() && (one.isOpen() || one.state() == Shapeshifter.State.ITSELF) ? one : null;
            if (foe != null) {
                if (foe != before) {
                    shapes += foe == one ? 0 : 1;
                    now = parts.computeIfAbsent(nameOf(foe), key -> new Part());
                    now.times++;
                    before = foe;
                    longFor = 0;
                }
                now.ticks++;
                if (foe != one && ++longFor % STUCK_AFTER == 0) {
                    Spellbeasts.LOGGER.info(String.format(Locale.ROOT, "STUCK %s %s: %s has %.0f of %.0f health, does %s, invulnerable %b, at %s, the player at %s", name, style,
                            nameOf(foe), foe.getHealth(), foe.getMaxHealth(), foe.currentAttack(), foe.isInvulnerable(),
                            helper.relativeVec(foe.position()), helper.relativeVec(player.position())));
                }
            }
            return foe == null ? List.of() : List.of(foe);
        }

        private static String nameOf(Fighter foe) {
            return foe instanceof BeastEntity beast ? beast.beastType().id().getPath() + (beast.isRare() ? "*" : "") : "";
        }

        @Override
        protected String attackName(Fighter creature, Attack attack) {
            return nameOf(creature) + "." + attack.name();
        }

        @Override
        protected void onHurt(float lost) {
            if (now != null) {
                now.hurt += lost;
                now.biggest = Math.max(now.biggest, lost);
            }
        }

        private boolean isEnough() {
            return isOver || ticks >= FightReportTests.TICKS + TOO_LONG;
        }

        @Override
        public void end() {
            super.end();
            one.discard();
            StringBuilder line = new StringBuilder();
            parts.forEach((part, what) -> line.append(String.format(Locale.ROOT, " %s x%d %ds deaths %.2f max %.1f;", part, what.times,
                    what.ticks / 20 / what.times, what.hurt / 20 / what.times, what.biggest)));
            Spellbeasts.LOGGER.info(String.format(Locale.ROOT, "SHAPES %s %s: won %d, %.1f shapes a win |%s", name, style, kills, shapes / Math.max(1F, kills), line));
        }
    }
}
