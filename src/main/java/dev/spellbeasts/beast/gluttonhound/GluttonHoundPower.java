package dev.spellbeasts.beast.gluttonhound;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.power.Hit;
import dev.spellbeasts.power.PowerUse;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.ByLevel;
import java.util.List;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/** Feeds its owner, who gets hungry twice as fast in return. */
final class GluttonHoundPower extends BeastPower {
    private static final TagKey<Block> EDIBLE = TagKey.create(Registries.BLOCK, Spellbeasts.id("glutton_hound_edible"));

    private static final ByLevel FOOD = new ByLevel(1, 1, 1, 2, 2, 2, 3);
    private static final ByLevel SATURATION = new ByLevel(0.4F, 0.8F, 1.2F, 1.2F, 1.6F, 2.4F, 3);
    private static final int FEED_PAUSE = 30;
    private static final ByLevel BLOCKS = new ByLevel(24, 20, 16, 14, 12, 9, 6);
    /** In seconds. */
    private static final ByLevel MEAL_PAUSE = new ByLevel(20, 16, 12, 10, 8, 6, 4);
    private static final int FULL = 20;
    private static final int HUNGRY = FULL - 6;

    @Override
    public float exhaustionFactor(PowerUse use) {
        return 2;
    }

    @Override
    public void onHit(PowerUse use, Hit hit) {
        hit.afterwards(() -> bite(use, hit.target()));
    }

    @Override
    public void onProjectileHit(PowerUse use, Hit hit) {
        hit.afterwards(() -> bite(use, hit.target()));
    }

    @Override
    public void onGuard(PowerUse use, LivingEntity creature) {
        bite(use, creature);
    }

    private static void bite(PowerUse use, LivingEntity victim) {
        if (Targets.isHostile(victim) && use.tryUse(FEED_PAUSE)) {
            feed(use, (int) use.at(FOOD), use.at(SATURATION), new ItemStack(Items.ROTTEN_FLESH));
        }
    }

    /** @param crumbs what the particles look like */
    private static void feed(PowerUse use, int food, float saturation, ItemStack crumbs) {
        ServerPlayer player = use.player();
        FoodData data = player.getFoodData();
        data.setFoodLevel(Math.min(FULL, data.getFoodLevel() + food));
        data.setSaturation(Math.min(data.getFoodLevel(), data.getSaturationLevel() + saturation));
        use.world().sendParticles(new ItemParticleOption(ParticleTypes.ITEM, crumbs.getItem()),
                player.getX(), player.getY(0.8), player.getZ(), 6, 0.2, 0.1, 0.2, 0.05);
        use.world().playSound(null, player.blockPosition(), GluttonHoundModule.FEED, SoundSource.PLAYERS, 1, 1);
    }

    @Override
    public void modifyDrops(PowerUse use, LootContext loot, List<ItemStack> drops) {
        BlockState block = loot.getOptional(LootContextParams.BLOCK_STATE);
        if (block == null || !block.is(EDIBLE) || use.player().isShiftKeyDown()) {
            return;
        }
        drops.clear();
        if (use.count((int) use.at(BLOCKS)) == (int) use.at(BLOCKS)) {
            feed(use, 1, 0, new ItemStack(block.getBlock()));
        }
    }

    @Override
    public void armourTick(PowerUse use) {
        ServerPlayer player = use.player();
        if (player.getFoodData().getFoodLevel() > HUNGRY) {
            return;
        }
        Food.findInHotbar(player, Food::isOrdinary).ifPresent(stack -> {
            if (use.tryUse((int) (use.at(MEAL_PAUSE) * 20))) {
                Inventory inventory = player.getInventory();
                int slot = inventory.getNonEquipmentItems().indexOf(stack);
                // The game's own way of eating, with its sound, its statistics and the empty bowl.
                inventory.setItem(slot, stack.finishUsingItem(use.world(), player));
            }
        });
    }

    @Override
    protected Object[] numbers(Family family, int level) {
        return switch (family) {
            case MELEE, RANGED, GUARD -> new Object[] {FOOD.text(level)};
            case TOOLS -> new Object[] {BLOCKS.text(level)};
            case ARMOUR -> new Object[] {MEAL_PAUSE.text(level)};
        };
    }
}
