package dev.spellbeasts.mixin;

import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.map.LibrarianTrades;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Villager.class)
abstract class VillagerMixin {
    /** After a librarian has chosen new offers. Not in the data of the trades, so that it also holds for those of other mods and packs. */
    @Inject(method = "updateTrades", at = @At("TAIL"))
    private void spellbeasts$sellFragments(ServerLevel level, CallbackInfo info) {
        Villager villager = (Villager) (Object) this;
        if (SpellbeastsConfig.get().librarianRunes && villager.getVillagerData().profession().is(VillagerProfession.LIBRARIAN)) {
            LibrarianTrades.replaceBooks(villager.getOffers());
        }
    }
}
