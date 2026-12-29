package dev.spellbeasts.beast;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.test.Fixtures;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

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
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BoundBeast beast = new BoundBeast(EmberwolfModule.TYPE, 4);
        LostBeasts.lend(server, player.getUUID(), beast);
        helper.assertTrue(lost.isDirty(), "The change should be noticed");
        Fixtures.leave(player);
        helper.assertFalse(lost.isDirty(), "It should have been written");
        LostBeasts.repay(server, player.getUUID(), beast);
        helper.succeed();
    }

    @GameTest
    public void playerWhoIsAwayGetsItAtTheNextLogin(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        GameProfile profile = new GameProfile(UUID.randomUUID(), "tester");
        Fixtures.leave(Fixtures.player(helper, MIDDLE, profile));
        LostBeasts.giveBack(server, profile.id(), new BoundBeast(EmberwolfModule.TYPE, 4));
        helper.assertTrue(isSaved(server, profile.id()), "It has to wait");
        ServerPlayer back = Fixtures.player(helper, MIDDLE, profile);
        helper.assertValueEqual(books(back), 1, "books");
        helper.assertFalse(isSaved(server, profile.id()), "It must not come twice");
        Fixtures.leave(back);
        helper.succeed();
    }

    @GameTest
    public void escapedBeastStillBelongsToItsPlayerAfterLoading(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BoundBeast elder = new BoundBeast(EmberwolfModule.TYPE.id(), 4, true);
        // Never added to the world: the saved one is what counts.
        BeastEntity before = EmberwolfModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.TRIGGERED);
        before.snapTo(player.position());
        before.escapeFrom(player, elder);
        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        before.saveWithoutId(saved);

        BeastEntity after = EmberwolfModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.LOAD);
        after.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved.buildResult()));
        helper.assertValueEqual(after.asBound(), elder, "the beast");
        after.remove(Entity.RemovalReason.KILLED);
        helper.assertValueEqual(books(player), 1, "books after it was lost");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void escapedBeastGivesItselfBackInPeaceful(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity wild = Fixtures.beast(helper, EmberwolfModule.TYPE, 2, MIDDLE);
        BeastEntity escaped = Fixtures.beast(helper, EmberwolfModule.TYPE, 4, MIDDLE);
        escaped.escapeFrom(player, new BoundBeast(EmberwolfModule.TYPE, 4));
        Difficulty before = helper.getLevel().getDifficulty();
        // Back again within the same tick, so that the other tests don't notice.
        server.setDifficulty(Difficulty.PEACEFUL, true);
        wild.checkDespawn();
        escaped.checkDespawn();
        boolean stayed = !escaped.isRemoved();
        escaped.mobInteract(player, InteractionHand.MAIN_HAND);
        server.setDifficulty(before, true);
        helper.assertTrue(wild.isRemoved() && stayed, "Only the one that belongs to somebody stays");
        helper.assertTrue(escaped.isRemoved(), "A touch sends it home");
        helper.assertValueEqual(books(player), 1, "books");
        Fixtures.leave(player);
        helper.succeed();
    }

    private static int books(ServerPlayer player) {
        return player.getInventory().countItem(ModItems.BEAST_BOOK);
    }
}
