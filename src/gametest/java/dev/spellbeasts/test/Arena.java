package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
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
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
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
     * Rolls its loot table 200 times without and with Looting III, always with the same seeds, so that luck plays no part.
     *
     * @param most how many of the item one of them drops at most without looting
     */
    static void checkDrops(GameTestHelper helper, ServerPlayer player, BeastType<?> type, Item item, int most) {
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD, false);
        BeastEntity beast = Fixtures.beast(helper, type, 1, CENTRE.add(3, 0, 0));
        double plain = dropped(helper, player, beast, item);
        helper.assertTrue(Math.abs(plain - most / 2.0) < 0.25 * most, plain + " pieces of " + item + " on average");
        sword.enchant(helper.getLevel().registryAccess().getOrThrow(Enchantments.LOOTING), 3);
        double extra = dropped(helper, player, beast, item) - plain;
        // Half a piece for each level of looting.
        helper.assertTrue(Math.abs(extra - 1.5) < 0.4, extra + " more pieces of " + item + " on average with Looting III");
        beast.discard();
    }

    private static double dropped(GameTestHelper helper, ServerPlayer player, BeastEntity beast, Item item) {
        LootParams params = new LootParams.Builder(helper.getLevel())
                .withParameter(LootContextParams.THIS_ENTITY, beast)
                .withParameter(LootContextParams.ORIGIN, beast.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, player.damageSources().playerAttack(player))
                .withParameter(LootContextParams.ATTACKING_ENTITY, player)
                .create(LootContextParamSets.ENTITY);
        LootTable table = helper.getLevel().getServer().reloadableRegistries().getLootTable(beast.getLootTable().orElseThrow());
        int rolls = 200;
        int count = 0;
        for (int seed = 1; seed <= rolls; seed++) {
            for (ItemStack drop : table.getRandomItems(params, seed)) {
                count += drop.is(item) ? drop.getCount() : 0;
            }
        }
        return count / (double) rolls;
    }

    private Arena() {
    }
}
