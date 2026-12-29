package dev.spellbeasts.boss;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.bookwild.BookwildItems;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.test.Fixtures;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Fights a boss from the key to the open door, as an ordinary player would who knows the trick but never dodges. Nothing is
 * forced on the boss. Diamond armour, and a diamond sword with one level III beast of its kind.
 */
public abstract class Hunter<T extends Boss> {
    /** Five minutes. The log says how long a fight really took. */
    public static final int AT_MOST = 6000;

    private static final double SPRINT = 0.28;
    private static final double REACH = 3;

    protected final ArenaLecternBlockEntity lectern;
    protected final ServerPlayer player;
    protected final T boss;
    private final GameTestHelper helper;
    private final ItemStack sword;
    private final boolean isWellEquipped;
    private final Set<Integer> phases = new HashSet<>();
    private final Set<Attack> seen = new HashSet<>();
    private int ticks;
    private int openings;
    private int blows;
    private float damageTaken;
    private boolean wasOpen;

    /**
     * @param isWellEquipped with Sharpness V, and every blow is a critical one. The numbers in {@code docs/FIGHTS.md} are
     *                       measured like this
     */
    protected Hunter(GameTestHelper helper, BossType<T> type, boolean isWellEquipped) {
        this.helper = helper;
        this.isWellEquipped = isWellEquipped;
        lectern = BossTests.arena(helper, type);
        player = BossTests.playerIn(helper, lectern);
        sword = Fixtures.with(Items.DIAMOND_SWORD, type.beast(), 3);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        player.setItemSlot(EquipmentSlot.MAINHAND, sword);
        // Stands for jumping.
        player.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.25);
        if (isWellEquipped) {
            sword.enchant(helper.getLevel().registryAccess().getOrThrow(Enchantments.SHARPNESS), 5);
        }
        helper.assertTrue(BossTests.isDoorOpen(lectern), "The door is open before the fight");
        boss = BossTests.wake(lectern, player);
        helper.assertFalse(BossTests.isDoorOpen(lectern), "The door shuts");
    }

    /** Moves the player and uses the arena, once a tick. */
    protected abstract void play();

    /** Runs the fight, and then checks what every boss leaves behind. The test ends after that. */
    public final void fight(Set<Attack> expected, Runnable afterwards) {
        helper.onEachTick(this::tick);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(boss.isDeadOrDying(), "It is still at " + boss.getHealth() + " in phase " + boss.phase()
                        + ", opened " + openings + " times"))
                .thenExecute(() -> {
                    Spellbeasts.LOGGER.info("{} fell after {} ticks, well equipped: {}, opened {} times, {} blows, {} damage taken by the player, attacks {}",
                            boss.type().id(), ticks, isWellEquipped, openings, blows, damageTaken, seen.stream().map(Attack::name).toList());
                    helper.assertValueEqual(phases, Set.of(0, 1, 2, 3), "phases");
                    helper.assertTrue(damageTaken > 0, "It hurt the player");
                    helper.assertTrue(seen.containsAll(expected), "It used what it has");
                    helper.assertTrue(openings >= 2, "Its trick works in the middle of a fight");
                    helper.assertTrue(BossTests.isBeaten(lectern) && BossTests.isDoorOpen(lectern), "The door opens");
                    helper.assertValueEqual(Fixtures.count(helper, ModItems.BEAST_ESSENCE), 16, "essence");
                    Item hammer = BuiltInRegistries.ITEM.getValue(boss.type().id().withSuffix("_hammer"));
                    helper.assertValueEqual(Fixtures.count(helper, hammer), 1, "hammers");
                    int ingots = Fixtures.count(helper, BookwildItems.RUNESILVER_INGOT);
                    helper.assertTrue(ingots >= 4 && ingots <= 8, "4 to 8 runesilver ingots, not " + ingots);
                    helper.assertFalse(helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, inside()).isEmpty(), "It leaves experience");
                    helper.assertTrue(BeastItems.get(sword, boss.type().beast().id()).elder(), "The hot sword holds the Elder");
                    afterwards.run();
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    helper.assertTrue(boss.isRemoved(), "It is gone after its last animation");
                    BossTests.leave(player, lectern);
                })
                .thenSucceed();
    }

    /** Everything within the walls. */
    public final AABB inside() {
        return AABB.of(lectern.arena().bounds());
    }

    private void tick() {
        if (boss.isDeadOrDying()) {
            return;
        }
        ticks++;
        phases.add(boss.phase());
        if (boss.currentAttack() != null) {
            seen.add(boss.currentAttack());
        }
        openings += boss.isOpen() && !wasOpen ? 1 : 0;
        wasOpen = boss.isOpen();
        damageTaken += player.getMaxHealth() - player.getHealth();
        // Stands for the food and potions of a real player.
        player.setHealth(player.getMaxHealth());
        Fixtures.tick(player, 1);
        play();
        hitIfPossible();
    }

    /** One step at sprinting speed, along the floor and up and down its kerbs. */
    protected final void walkTo(Vec3 goal, double stopAt) {
        Vec3 way = goal.subtract(player.position()).multiply(1, 0, 1);
        double step = Math.min(SPRINT, way.length() - stopAt);
        if (step > 0) {
            // Not setPos, which would put the player into walls, and a blow could then throw them out on the other side.
            player.move(MoverType.SELF, way.normalize().scale(step));
            player.move(MoverType.SELF, new Vec3(0, -0.5, 0));
        }
    }

    private void hitIfPossible() {
        boolean isNear = boss.getBoundingBox().distanceToSqr(player.getEyePosition()) < REACH * REACH;
        if (isNear && player.getAttackStrengthScale(0) >= 1) {
            blows++;
            // Hot, as after passing the campfire at the door, so that the last blow takes the Elder.
            BeastItems.heat(sword, player.level());
            if (isWellEquipped) {
                // As at the end of a jump.
                player.fallDistance = 0.5;
                player.setOnGround(false);
            }
            player.attack(boss);
        }
    }
}