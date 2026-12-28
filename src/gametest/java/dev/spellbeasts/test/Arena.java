package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** A place big enough for one curse to fight one player, and what the tests of all curses need there. */
final class Arena {
    /** 24 x 8 x 24 blocks of air. */
    static final String STRUCTURE = "spellbeasts_test:arena";
    static final Vec3 CENTRE = new Vec3(12, 2, 12);
    private static final int SIZE = 24;

    /** A stone floor with a player in the middle who looks south. */
    static ServerPlayer enter(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, SIZE - 1, 1, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        return Fixtures.player(helper, CENTRE);
    }

    static void stand(GameTestHelper helper, ServerPlayer player, Vec3 at) {
        Vec3 pos = helper.absoluteVec(at);
        player.snapTo(pos.x, pos.y, pos.z, player.getYRot(), 0);
    }

    /** A beast at level III that is after the player. */
    static <T extends BeastEntity> T hunter(GameTestHelper helper, BeastType<T> type, ServerPlayer player, Vec3 at) {
        T beast = helper.spawn(type.entity(), at);
        beast.setBeastLevel(3);
        beast.setTarget(player);
        return beast;
    }

    static Attack attack(BeastType<?> type, String name) {
        return type.attacks().stream().filter(attack -> attack.name().equals(name)).findFirst().orElseThrow();
    }

    static void splash(GameTestHelper helper, Holder<Potion> potion, Vec3 at) {
        ItemStack bottle = PotionContents.createItemStack(Items.SPLASH_POTION, potion);
        ThrownSplashPotion thrown = new ThrownSplashPotion(helper.getLevel(), at.x, at.y, at.z, bottle);
        thrown.setDeltaMovement(0, -1, 0);
        helper.getLevel().addFreshEntity(thrown);
    }

    /**
     * Kills 40 of them with a plain sword and 40 with Looting III: far more than chance needs to show the difference.
     *
     * @param most how many of the item one of them drops at most without looting
     */
    static void checkDrops(GameTestHelper helper, ServerPlayer player, BeastType<?> type, Item item, int most) {
        int before = Fixtures.count(helper, item);
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD, false);
        kill40(helper, player, type);
        int plain = Fixtures.count(helper, item) - before;
        helper.assertTrue(plain > 40 * most / 4 && plain < 40 * most * 3 / 4, plain + " pieces of " + item + " from 40 of them");
        sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), 3);
        kill40(helper, player, type);
        int extra = Fixtures.count(helper, item) - before - 2 * plain;
        // Half a piece more on average for each level of looting.
        helper.assertTrue(extra > 25 && extra < 95, extra + " more pieces of " + item + " with Looting III");
    }

    private static void kill40(GameTestHelper helper, ServerPlayer player, BeastType<?> type) {
        for (int i = 0; i < 40; i++) {
            Fixtures.kill(player, Fixtures.beast(helper, type, 1, CENTRE.add(3, 0, 0)));
        }
    }

    private Arena() {
    }
}
