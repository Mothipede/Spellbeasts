package dev.spellbeasts.boss.oldcinder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.emberwolf.Emberwolf;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.boss.ArenaLecternBlockEntity;
import dev.spellbeasts.boss.BossTests;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.test.Fixtures;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One whole fight against Old Cinder, from the key to the open door. Nothing in it is forced on him. */
public final class OldCinderFightTests {
    /** Five minutes. The log says how long it really took. */
    private static final int AT_MOST = 6000;

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = AT_MOST + 100)
    public void wholeFight(GameTestHelper helper) {
        ArenaLecternBlockEntity lectern = BossTests.arena(helper, OldCinderModule.TYPE);
        ServerPlayer player = BossTests.playerIn(helper, lectern);
        helper.assertTrue(BossTests.isDoorOpen(lectern), "The door is open before the fight");
        OldCinder boss = BossTests.wake(lectern, player);
        helper.assertFalse(BossTests.isDoorOpen(lectern), "The door shuts");
        Hunter hunter = new Hunter(lectern, player, boss);
        AABB arena = AABB.of(lectern.arena().bounds());
        helper.onEachTick(hunter::tick);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(boss.isDeadOrDying(), "He is still at " + boss.getHealth() + " in phase " + boss.phase()))
                .thenExecute(() -> {
                    Spellbeasts.LOGGER.info("Old Cinder fell after {} ticks: opened {} times, {} blows, {} damage taken by the player, attacks {}",
                            hunter.ticks, hunter.openings, hunter.blows, hunter.damageTaken, hunter.seen.stream().map(Attack::name).toList());
                    helper.assertValueEqual(hunter.phases, Set.of(0, 1, 2, 3), "phases");
                    helper.assertTrue(hunter.damageTaken > 0, "He hurt the player");
                    helper.assertTrue(hunter.seen.containsAll(List.of(OldCinder.HOWL, OldCinder.WILDFIRE, OldCinder.LUNGE)), "He used what he has");
                    helper.assertTrue(hunter.openings >= 2, "The tanks opened him");
                    helper.assertTrue(lectern.isBeaten() && BossTests.isDoorOpen(lectern), "The door opens");
                    helper.assertValueEqual(Fixtures.count(helper, ModItems.BEAST_ESSENCE), 16, "essence");
                    helper.assertFalse(helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, arena).isEmpty(), "He leaves experience");
                    helper.assertTrue(BeastItems.get(hunter.sword, EmberwolfModule.TYPE.id()).elder(), "The hot sword holds the Elder");
                    helper.assertTrue(helper.getLevel().getEntitiesOfClass(Emberwolf.class, arena, Entity::isAlive).isEmpty(), "His wolves go with him");
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    helper.assertTrue(boss.isRemoved(), "He is gone after his last animation");
                    BossTests.leave(player, lectern);
                })
                .thenSucceed();
    }

    /**
     * Plays as an ordinary player would who knows the trick but never dodges: waits behind a full tank until he stands under
     * it, shoots it, and hits him while he is open. Diamond gear, one Emberwolf in the sword.
     */
    private static final class Hunter {
        private static final double SPRINT = 0.28;
        /** How long it takes to aim at a tank. */
        private static final int AIMING = 15;
        private static final double REACH = 3;

        private final ArenaLecternBlockEntity lectern;
        private final ServerPlayer player;
        private final OldCinder boss;
        private final ItemStack sword = Fixtures.with(Items.DIAMOND_SWORD, EmberwolfModule.TYPE, 3);
        private final Set<Integer> phases = new HashSet<>();
        private final Set<Attack> seen = new HashSet<>();
        private int ticks;
        private int aiming;
        private int openings;
        private int blows;
        private float damageTaken;
        private boolean wasOpen;

        private Hunter(ArenaLecternBlockEntity lectern, ServerPlayer player, OldCinder boss) {
            this.lectern = lectern;
            this.player = player;
            this.boss = boss;
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
            player.setItemSlot(EquipmentSlot.MAINHAND, sword);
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
            if (boss.isOpen()) {
                aiming = 0;
                walkTo(boss.position(), 2.2);
            } else {
                lureUnderTank();
            }
            hitIfPossible();
        }

        private void lureUnderTank() {
            int tank = nearestFullTank();
            if (tank < 0) {
                return;
            }
            BlockPos at = OldCinderArena.TANKS.get(tank);
            Vec3 drain = lectern.arena().standAt(at.getX(), 1, at.getZ());
            // Behind the drain, seen from the middle.
            walkTo(lectern.arena().standAt(0, 1, 0).add(Integer.signum(at.getX()) * 10.2, 0, Integer.signum(at.getZ()) * 10.2), 0);
            boolean isUnderIt = Math.abs(boss.getX() - drain.x) < 2.3 && Math.abs(boss.getZ() - drain.z) < 2.3;
            aiming = isUnderIt ? aiming + 1 : 0;
            if (aiming == AIMING) {
                aiming = 0;
                // At the nearest edge of the tank, over his back.
                Vec3 from = player.getEyePosition();
                Vec3 edge = new Vec3(Math.clamp(from.x, drain.x - 1.4, drain.x + 1.4), drain.y + 5.1, Math.clamp(from.z, drain.z - 1.4, drain.z + 1.4));
                Arrow arrow = new Arrow(player.level(), player, new ItemStack(Items.ARROW), null);
                arrow.setPos(from);
                arrow.setDeltaMovement(edge.subtract(from).normalize().scale(2));
                player.level().addFreshEntity(arrow);
            }
        }

        private int nearestFullTank() {
            int nearest = -1;
            for (int i = 0; i < OldCinderArena.TANKS.size(); i++) {
                if (isFull(i) && (nearest < 0 || distanceTo(i) < distanceTo(nearest))) {
                    nearest = i;
                }
            }
            return nearest;
        }

        /** Its lever tells the player. */
        private boolean isFull(int tank) {
            BlockPos lever = OldCinderArena.leverOf(OldCinderArena.TANKS.get(tank));
            return !player.level().getBlockState(lectern.arena().at(lever.getX(), lever.getY(), lever.getZ())).getValue(LeverBlock.POWERED);
        }

        private double distanceTo(int tank) {
            BlockPos at = OldCinderArena.TANKS.get(tank);
            return player.position().distanceTo(lectern.arena().standAt(at.getX(), 1, at.getZ()));
        }

        /** One step at sprinting speed, along the floor. */
        private void walkTo(Vec3 goal, double stopAt) {
            Vec3 way = goal.subtract(player.position()).multiply(1, 0, 1);
            double step = Math.min(SPRINT, way.length() - stopAt);
            if (step > 0) {
                player.setPos(player.position().add(way.normalize().scale(step)));
            }
        }

        private void hitIfPossible() {
            boolean isNear = boss.getBoundingBox().distanceToSqr(player.getEyePosition()) < REACH * REACH;
            if (isNear && player.getAttackStrengthScale(0) >= 1) {
                blows++;
                // Hot, as after passing the campfire at the door, so that the last blow takes the Elder.
                BeastItems.heat(sword, player.level());
                player.attack(boss);
            }
        }
    }
}