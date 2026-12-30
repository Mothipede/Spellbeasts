package dev.spellbeasts.boss;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.beast.quarrymole.QuarrymoleModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.beast.rimehare.RimehareModule;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.bookwild.BookwildItems;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.test.ExtendedFixtures;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.test.Legs;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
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

    private static final double REACH = 3;
    /** 40 seconds. Not even the best sword, swung by someone who never misses, may end a fight sooner. */
    private static final int AT_LEAST = 800;

    protected final ArenaLecternBlockEntity lectern;
    protected final ServerPlayer player;
    protected final T boss;
    protected final Legs legs;
    protected final GameTestHelper helper;
    protected ItemStack sword;
    private final boolean isWellEquipped;
    private final Set<Integer> phases = new HashSet<>();
    private final Set<Attack> seen = new HashSet<>();
    private int ticks;
    private int openings;
    private int blows;
    private float damageTaken;
    private boolean wasOpen;
    private boolean hasBestSword;

    /**
     * @param isWellEquipped with Sharpness V, and every blow is a critical one. The numbers in {@code docs/FIGHTS.md} are
     *                       measured like this
     */
    protected Hunter(GameTestHelper helper, BossType<T> type, boolean isWellEquipped) {
        this.helper = helper;
        this.isWellEquipped = isWellEquipped;
        lectern = BossTests.arena(helper, type);
        player = BossTests.playerIn(helper, lectern);
        sword = ExtendedFixtures.with(Items.DIAMOND_SWORD, beast(type), 3);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        player.setItemSlot(EquipmentSlot.MAINHAND, sword);
        legs = new Legs(player);
        if (isWellEquipped) {
            sword.enchant(helper.getLevel().registryAccess().getOrThrow(Enchantments.SHARPNESS), 5);
        }
        helper.assertTrue(BossTests.isDoorOpen(lectern), "The door is open before the fight");
        boss = BossTests.wake(lectern, player);
        helper.assertFalse(BossTests.isDoorOpen(lectern), "The door shuts");
    }

    /** The beast for the sword: the boss's own kind, or a wolf against the one that is no kind of beast. */
    private static BeastType<?> beast(BossType<?> type) {
        return type.beast() == null ? EmberwolfModule.TYPE : type.beast();
    }

    /**
     * Swaps the sword for about the best that a player can make: netherite, one level more of Sharpness than the game allows, as
     * an improved anvil gives it, and a level V beast of each kind that does more damage. Then the fight must still last a minute.
     */
    public final void takeBestSword() {
        hasBestSword = true;
        sword = ExtendedFixtures.with(Items.NETHERITE_SWORD, beast(boss.type()), 5);
        for (BeastType<?> beast : List.of(RazorbackModule.TYPE, HushmothModule.TYPE, QuarrymoleModule.TYPE, StormheronModule.TYPE,
                EmberwolfModule.TYPE, RimehareModule.TYPE)) {
            BeastItems.put(sword, new BoundBeast(beast, 5));
        }
        sword.enchant(player.registryAccess().getOrThrow(Enchantments.SHARPNESS), 6);
        player.setItemSlot(EquipmentSlot.MAINHAND, sword);
    }

    /** Walks up to the boss, with the best sword to its back, where the Hushmoth does the most. */
    protected final void closeIn() {
        Vec3 back = Vec3.directionFromRotation(0, boss.getYHeadRot()).scale(-boss.getBbWidth() / 2 - 1);
        legs.walkTo(hasBestSword ? boss.position().add(back) : boss.position(), hasBestSword ? 0 : 2.2, false);
    }

    /** Moves the player and uses the arena, once a tick. */
    protected abstract void play();

    /**
     * Makes the sword ready for a blow. It is hot, as after passing the campfire at the door, so that the last blow takes the Elder.
     *
     * @return false to wait with the blow
     */
    protected boolean isReady(ItemStack sword) {
        BeastItems.heat(sword, player.level());
        return true;
    }

    /** Runs the fight, and then checks what every boss leaves behind. The test ends after that. */
    public final void fight(Set<Attack> expected, Runnable afterwards) {
        helper.onEachTick(this::tick);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(boss.isDeadOrDying(), "It is still at " + boss.getHealth() + " in phase " + boss.phase()
                        + ", opened " + openings + " times"))
                .thenExecute(() -> {
                    Spellbeasts.LOGGER.info("{} fell after {} ticks, well equipped: {}, best sword: {}, opened {} times, {} blows, {} damage taken by the player, attacks {}",
                            boss.type().id(), ticks, isWellEquipped, hasBestSword, openings, blows, damageTaken, seen.stream().map(Attack::name).toList());
                    helper.assertValueEqual(phases, Set.of(0, 1, 2, 3), "phases");
                    helper.assertTrue(!hasBestSword || ticks >= AT_LEAST, "With the best sword it lasted only " + ticks + " ticks");
                    // The best sword ends it so soon that a perfect player may get away unhurt.
                    helper.assertTrue(hasBestSword || damageTaken > 0, "It never hurt the player");
                    helper.assertTrue(seen.containsAll(expected), "It used what it has");
                    helper.assertTrue(openings >= 2, "Its trick works in the middle of a fight");
                    helper.assertTrue(BossTests.isBeaten(lectern) && BossTests.isDoorOpen(lectern), "The door opens");
                    // Not every Elder has one.
                    BuiltInRegistries.ITEM.getOptional(boss.type().id().withSuffix("_hammer"))
                            .ifPresent(hammer -> helper.assertValueEqual(Fixtures.count(helper, hammer), 1, "hammers"));
                    helper.assertFalse(helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, inside()).isEmpty(), "It leaves experience");
                    assertSpoils();
                    afterwards.run();
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    helper.assertTrue(boss.isRemoved(), "It is gone after its last animation");
                    BossTests.leave(player, lectern);
                })
                .thenSucceed();
    }

    /** What an Elder leaves besides its hammer. The last blow was struck with the hot {@link #sword}. */
    protected void assertSpoils() {
        assertDrops(16, 4, 8);
        helper.assertTrue(BeastItems.get(sword, boss.type().beast().id()).elder(), "The hot sword holds the Elder");
    }

    protected final void assertDrops(int essence, int fewestIngots, int mostIngots) {
        helper.assertValueEqual(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE), essence, "essence");
        int ingots = Fixtures.count(helper, BookwildItems.RUNESILVER_INGOT);
        helper.assertTrue(ingots >= fewestIngots && ingots <= mostIngots,
                fewestIngots + " to " + mostIngots + " runesilver ingots, not " + ingots);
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

    private void hitIfPossible() {
        boolean isNear = boss.getBoundingBox().distanceToSqr(player.getEyePosition()) < REACH * REACH;
        if (isNear && player.getAttackStrengthScale(0) >= 1 && isReady(sword)) {
            blows++;
            if (isWellEquipped) {
                // As at the end of a jump.
                player.fallDistance = 0.5;
                player.setOnGround(false);
            }
            player.attack(boss);
        }
    }
}
