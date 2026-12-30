package dev.spellbeasts.client.journal;

import dev.spellbeasts.journal.JournalItem;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;

/** Opens the journal's screen when its item is used. */
public final class JournalClientModule {
    public static void register() {
        UseItemCallback.EVENT.register((player, level, hand) -> {
            // In singleplayer the server calls this too.
            if (level.isClientSide() && !player.isSpectator() && player.getItemInHand(hand).is(JournalItem.JOURNAL)) {
                Minecraft.getInstance().gui.setScreen(new JournalScreen(player));
            }
            return InteractionResult.PASS;
        });
    }

    private JournalClientModule() {
    }
}
