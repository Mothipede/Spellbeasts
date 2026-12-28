package dev.spellbeasts.item;

import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.power.Weapon;
import dev.spellbeasts.util.ModSounds;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** How items get red hot, what that does to whoever they hit, and how they cool down again. */
public final class Heating {
    private static final int BURN_SECONDS = 4;
    /** Every how many seconds rain takes heat away, and how much. Seldom, because each change makes the hand bob. */
    private static final int RAIN_INTERVAL = 5;
    private static final int RAIN_TAKES = 30 * 20;

    public static void register() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> use(player, level, hand));
        // Lava alone isn't a block that can be clicked, so then the game only reports the use of the item.
        UseItemCallback.EVENT.register(Heating::use);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, dealt, taken, blocked) -> {
            Weapon weapon = taken <= 0 || blocked || source.is(PowerDamage.BEAST_POWER) ? null : Weapon.of(source);
            if (weapon != null && BeastItems.isHot(weapon.stack(), victim.level())) {
                victim.igniteForSeconds(BURN_SECONDS);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 == 0) {
                boolean rainCounts = server.getTickCount() / 20 % RAIN_INTERVAL == 0;
                server.getPlayerList().getPlayers().forEach(player -> cool(player, rainCounts));
            }
        });
    }

    /** Sneaking and using an item on something hot heats it. */
    private static InteractionResult use(Player player, Level level, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isSecondaryUseActive() || player.isSpectator() || !BeastItems.canHold(stack)) {
            return InteractionResult.PASS;
        }
        Vec3 eye = player.getEyePosition();
        BlockHitResult look = level.clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(player.blockInteractionRange())),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));
        if (!isHeatSource(level.getBlockState(look.getBlockPos()))) {
            return InteractionResult.PASS;
        }
        // The game repeats this while the button is held; once a second is enough.
        if (level instanceof ServerLevel server
                && BeastItems.heatLeft(stack, level) < SpellbeastsConfig.get().heatSeconds * 20 - 20) {
            BeastItems.heat(stack, level);
            Vec3 at = look.getLocation();
            server.playSound(null, at.x, at.y, at.z, ModSounds.ITEM_HEAT, SoundSource.PLAYERS, 1, 1);
            server.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0);
        }
        return InteractionResult.SUCCESS;
    }

    private static boolean isHeatSource(BlockState state) {
        return CampfireBlock.isLitCampfire(state) || state.getBlock() instanceof BaseFireBlock
                || state.is(Blocks.LAVA_CAULDRON) || state.getFluidState().is(FluidTags.LAVA);
    }

    /** Once a second for each player: water cools everything they carry, rain slowly, and time does in the end. */
    private static void cool(ServerPlayer player, boolean rainCounts) {
        ServerLevel level = player.level();
        boolean inWater = player.isInWater();
        boolean inRain = rainCounts && !inWater && player.isInWaterOrRain();
        boolean wentCold = false;
        for (ItemStack stack : player.getInventory()) {
            if (!stack.has(ModComponents.HEAT)) {
                continue;
            }
            if (inWater || !BeastItems.isHot(stack, level)) {
                BeastItems.quench(stack);
                wentCold = true;
            } else if (inRain) {
                wentCold |= BeastItems.coolBy(stack, level, RAIN_TAKES);
            }
        }
        if (wentCold) {
            level.playSound(null, player.blockPosition(), ModSounds.ITEM_QUENCH, SoundSource.PLAYERS, 1, 1);
            level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY(0.6), player.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
        }
    }

    private Heating() {
    }
}
