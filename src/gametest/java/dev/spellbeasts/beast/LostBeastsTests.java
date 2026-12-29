package dev.spellbeasts.beast;

import com.mojang.serialization.JsonOps;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.item.BoundBeast;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;

/** What the world remembers of beasts that are out of their items. In this package to look at the saved data itself. */
public final class LostBeastsTests {
    private static boolean isSaved(MinecraftServer server, UUID player) {
        LostBeasts lost = server.getDataStorage().computeIfAbsent(LostBeasts.TYPE);
        return LostBeasts.CODEC.encodeStart(JsonOps.INSTANCE, lost).getOrThrow().getAsJsonObject().has(player.toString());
    }

    @GameTest
    public void lentBeastIsOwedIfTheServerStops(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        UUID player = UUID.randomUUID();
        BoundBeast beast = new BoundBeast(EmberwolfModule.TYPE, 4);
        LostBeasts.lend(server, player, beast);
        helper.assertTrue(isSaved(server, player), "A beast that is out should be in the saved data at once");
        LostBeasts.repay(server, player, beast);
        helper.assertFalse(isSaved(server, player), "Once it is back in its item nothing should be left");
        helper.succeed();
    }
}
