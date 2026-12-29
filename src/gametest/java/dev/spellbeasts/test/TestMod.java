package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.emberwolf.Emberwolf;
import dev.spellbeasts.boss.TestBoss;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.power.AirMoves;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.power.ExtraBlocks;
import dev.spellbeasts.power.Hit;
import dev.spellbeasts.power.Hurt;
import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.power.PowerUse;
import dev.spellbeasts.power.Targets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import org.jspecify.annotations.Nullable;

/** Adds a beast whose power uses every hook, and a boss, so that the tests don't depend on what the real ones do. */
public final class TestMod implements ModInitializer {
    static BeastType<Emberwolf> testBeast;
    static BeastType<Emberwolf> testCurse;

    @Override
    public void onInitialize() {
        // Only for the server tests. It has no renderer, so a client couldn't show it.
        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.SERVER) {
            testBeast = BeastType.builder("test_beast", Emberwolf::new).health(30).speed(5).noticesWithin(0).power(new TestPower()).register();
            TestBoss.register();
            // The test world is kept between runs. Without this, noon, when beasts leave, or rain could come in the middle of any.
            ServerLifecycleEvents.SERVER_STARTED.register(server -> {
                for (String command : List.of("gamerule advance_time false", "time set day", "gamerule advance_weather false", "weather clear")) {
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
                }
            });
            testCurse = BeastType.builder("test_curse", Emberwolf::new).health(30).speed(5).noticesWithin(0).power(new BeastPower() {
            }).curse().register();
        }
    }

    /** Writes down which hooks were called, and does one simple thing in each. */
    static final class TestPower extends BeastPower {
        static final List<String> CALLS = new ArrayList<>();
        /** How many blocks below a mined one it mines too. */
        static int depth = 1;
        /** Whether it takes all wear off the item. */
        static boolean savesDurability = true;
        /** How much damage it adds to a blow. */
        static float extra = 3;
        static @Nullable Hit lastHit;

        @Override
        public void onHit(PowerUse use, Hit hit) {
            CALLS.add("hit");
            lastHit = hit;
            hit.add(extra);
            // Both of these would call onHit again without the guard.
            hit.afterwards(() -> {
                CALLS.add("landed");
                for (LivingEntity other : Targets.hostilesNear(use.world(), hit.target().position(), 4)) {
                    PowerDamage.hurt(use.player(), other, 1);
                    other.hurtServer(use.world(), use.player().damageSources().playerAttack(use.player()), 1);
                }
            });
        }

        @Override
        public void onProjectileHit(PowerUse use, Hit hit) {
            CALLS.add("projectile");
        }

        @Override
        public void onFriendHit(PowerUse use, Hit hit) {
            CALLS.add("friend");
        }

        @Override
        public void onKill(PowerUse use, LivingEntity victim) {
            CALLS.add("kill");
        }

        @Override
        public void onBlockMined(PowerUse use, BlockPos pos, BlockState state) {
            CALLS.add("mined");
            ExtraBlocks.mine(use, IntStream.rangeClosed(1, depth).mapToObj(pos::below).toList());
        }

        @Override
        public void onGuard(PowerUse use, LivingEntity creature) {
            CALLS.add("guard");
        }

        @Override
        public void onHurt(PowerUse use, Hurt hurt) {
            CALLS.add("hurt " + use.level());
            hurt.multiply(0.5F);
        }

        @Override
        public void onAirKey(PowerUse use, AirMoves.Key key) {
            CALLS.add(key + " " + AirMoves.start(use));
        }

        @Override
        public void onLanding(PowerUse use) {
            CALLS.add("down");
        }

        @Override
        public void wornTick(PowerUse use) {
            if (use.family() == Family.MELEE) {
                use.modify(Attributes.MOVEMENT_SPEED, 0.1 * use.level(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            }
        }

        @Override
        public void modifyDrops(PowerUse use, LootContext loot, List<ItemStack> drops) {
            drops.add(new ItemStack(Items.STICK));
        }

        @Override
        public int dropEnchantment(PowerUse use, ResourceKey<Enchantment> enchantment, @Nullable BlockState block) {
            // So much Looting that luck no longer matters.
            return enchantment == Enchantments.SILK_TOUCH ? 1 : enchantment == Enchantments.LOOTING ? 100 : 0;
        }

        @Override
        public int onDurabilityLoss(ItemStack stack, int level, int amount) {
            return savesDurability ? 0 : amount;
        }
    }
}
