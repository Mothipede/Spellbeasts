package dev.spellbeasts.beast;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Whom the attacks of beasts hurt, and how. In this package because only a fighter itself may strike in the game. */
public final class StrikeTests {
    private static final Attack ATTACK = EmberwolfModule.TYPE.attacks().getFirst();

    /** A mob that stands still and hasn't been hurt. */
    private static <T extends Mob> T mob(GameTestHelper helper, EntityType<T> type, Vec3 at) {
        T mob = helper.spawn(type, at);
        mob.setNoAi(true);
        return mob;
    }

    private static boolean isHurt(LivingEntity creature) {
        return creature.getHealth() < creature.getMaxHealth();
    }

    @GameTest
    public void shieldStopsTheBodyButNotAnAttackFromElsewhere(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        // The player looks to the south, straight at the beast.
        BeastEntity beast = Fixtures.beast(helper, EmberwolfModule.TYPE, 3, MIDDLE.add(0, 0, 3));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.MAIN_HAND);
        Fixtures.tick(player, 10);
        helper.assertTrue(player.isBlocking(), "The shield should be up");
        beast.strike(player, ATTACK);
        helper.assertFalse(isHurt(player), "The shield should stop the beast itself");

        beast.nextStrike();
        Mob behind = mob(helper, EntityTypes.COW, MIDDLE.add(0, 0, -3));
        var type = helper.getLevel().damageSources().mobAttack(beast).typeHolder();
        beast.strike(player, ATTACK, new DamageSource(type, behind, beast));
        helper.assertTrue(isHurt(player), "A shield turned to the beast doesn't stop what comes from behind");
        helper.assertTrue(player.getLastHurtByMob() == beast, "It is still the beast's attack");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void sparesPetsAndVillagersOutsideTheFight(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(3, 0, 3));
        BeastEntity beast = Fixtures.beast(helper, EmberwolfModule.TYPE, 3, MIDDLE);
        Villager villager = mob(helper, EntityTypes.VILLAGER, MIDDLE.add(1.5, 0, 0));
        Wolf pet = mob(helper, EntityTypes.WOLF, MIDDLE.add(-1.5, 0, 0));
        pet.tame(player);
        Mob cow = mob(helper, EntityTypes.COW, MIDDLE.add(0, 0, -1.5));
        beast.strikeAround(beast.position(), 2, ATTACK);
        helper.assertTrue(isHurt(cow), "Anything else in reach is hit");
        helper.assertFalse(isHurt(villager) || isHurt(pet), "They have nothing to do with it");

        beast.nextStrike();
        beast.setTarget(villager);
        pet.setTarget(beast);
        beast.strikeAround(beast.position(), 2, ATTACK);
        helper.assertTrue(isHurt(villager), "The villager is its target now");
        helper.assertTrue(isHurt(pet), "The pet attacks it now");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void doesNotStrikeThroughWalls(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int y = 1; y < 6; y++) {
                helper.setBlock(x, y, 4, Blocks.STONE);
            }
        }
        BeastEntity beast = Fixtures.beast(helper, EmberwolfModule.TYPE, 3, new Vec3(4, 2, 3));
        Mob behind = mob(helper, EntityTypes.COW, new Vec3(4, 2, 6));
        beast.startAttack(ATTACK);
        beast.strike(behind, ATTACK);
        beast.strikeInFront(ATTACK, 360);
        beast.strikeAround(beast.position(), 4, ATTACK);
        helper.assertFalse(isHurt(behind), "There is a wall between them");
        helper.setBlock(4, 2, 4, Blocks.AIR);
        beast.strike(behind, ATTACK);
        helper.assertTrue(isHurt(behind), "Now there is a hole in it");
        helper.succeed();
    }
}
