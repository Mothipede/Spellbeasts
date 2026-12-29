package dev.spellbeasts.binder;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.item.ModItems;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** What the Keymaster of a hold leaves behind. It opens the locked cage there, wherever one touches it, and is used up by that. */
final class CageKey extends Item {
    CageKey(Properties properties) {
        super(properties);
    }

    static void register() {
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> output.accept(BinderModule.CAGE_KEY));
        // Bars that anyone can knock out would make the lock a joke.
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
            if (player.isCreative() || !(level instanceof ServerLevel server) || BeastEntity.lockedBehind(server, pos) == null) {
                return true;
            }
            if (player instanceof ServerPlayer) {
                player.sendOverlayMessage(Component.translatable("spellbeasts.cage.locked"));
            }
            return false;
        });
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) {
            // Only the server knows which cages are locked.
            return InteractionResult.PASS;
        }
        BeastEntity captive = BeastEntity.lockedBehind(level, context.getClickedPos());
        if (captive == null) {
            return InteractionResult.PASS;
        }
        captive.unlock(level);
        context.getItemInHand().shrink(1);
        level.playSound(null, context.getClickedPos(), BinderSounds.CLICK, SoundSource.BLOCKS, 1.2F, 0.9F);
        return InteractionResult.SUCCESS_SERVER;
    }
}
