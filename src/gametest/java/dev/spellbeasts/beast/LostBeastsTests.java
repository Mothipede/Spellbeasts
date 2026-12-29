package dev.spellbeasts.beast;

import com.mojang.serialization.JsonOps;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.test.Fixtures;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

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

    /** Or a crash before the next autosave would lose the beast: the player's own file is written at once. */
    @GameTest
    public void isWrittenWhenAPlayerLeaves(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        LostBeasts lost = server.getDataStorage().computeIfAbsent(LostBeasts.TYPE);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        BoundBeast beast = new BoundBeast(EmberwolfModule.TYPE, 4);
        LostBeasts.lend(server, player.getUUID(), beast);
        helper.assertTrue(lost.isDirty(), "The change should be noticed");
        Fixtures.leave(player);
        helper.assertFalse(lost.isDirty(), "It should have been written");
        LostBeasts.repay(server, player.getUUID(), beast);
        helper.succeed();
    }
}
