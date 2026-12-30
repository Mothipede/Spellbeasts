package dev.spellbeasts.beast;

import com.google.gson.JsonElement;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.test.Fixtures;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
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
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What the world remembers of beasts that are out of their items. In this package to look at the saved data itself. */
public final class LostBeastsTests {
    /** What this player would have to get back after a restart: saved and loaded again. */
    private static List<BoundBeast> owedAfterRestart(MinecraftServer server, UUID player) {
        LostBeasts before = server.getDataStorage().computeIfAbsent(LostBeasts.TYPE);
        JsonElement saved = LostBeasts.CODEC.encodeStart(JsonOps.INSTANCE, before).getOrThrow();
        return LostBeasts.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow().owed().getOrDefault(player, List.of());
    }

    @GameTest
    public void lentBeastIsOwedIfTheServerStops(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        UUID player = UUID.randomUUID();
        BoundBeast beast = new BoundBeast(EmberwolfModule.TYPE, 4);
        LostBeasts.lend(server, player, beast);
        helper.assertValueEqual(owedAfterRestart(server, player), List.of(beast), "owed while it is out");
        LostBeasts.repay(server, player, beast);
        helper.assertValueEqual(owedAfterRestart(server, player), List.of(), "owed once it is back in its item");
        helper.succeed();
    }

    /** Or a crash before the next autosave would lose or double a beast: the player's own file is written at once. */
    @GameTest
    public void isWrittenWithAllPlayersWhenOneLeaves(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        LostBeasts lost = server.getDataStorage().computeIfAbsent(LostBeasts.TYPE);
        ServerPlayer leaves = Fixtures.player(helper, MIDDLE);
        ServerPlayer robbed = Fixtures.player(helper, MIDDLE);
        BoundBeast beast = new BoundBeast(EmberwolfModule.TYPE, 4);
        LostBeasts.lend(server, robbed.getUUID(), beast);
        helper.assertTrue(lost.isDirty(), "The change should be noticed");
        Path file = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(robbed.getUUID() + ".dat");
        helper.assertFalse(Files.exists(file), "The one who stays was never written so far");
        Fixtures.leave(leaves);
        helper.assertFalse(lost.isDirty(), "It should have been written");
        helper.assertTrue(Files.exists(file), "What the one who stays carries should have been written with it");
        LostBeasts.repay(server, robbed.getUUID(), beast);
        Fixtures.leave(robbed);
        helper.succeed();
    }

    @GameTest
    public void playerWhoIsAwayGetsItAtTheNextLogin(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        GameProfile profile = new GameProfile(UUID.randomUUID(), "tester");
        Fixtures.leave(Fixtures.player(helper, MIDDLE, profile));
        // One of each kind of thing that has to survive the restart: level, count and Elder.
        List<BoundBeast> beasts = List.of(new BoundBeast(EmberwolfModule.TYPE, 4), new BoundBeast(EmberwolfModule.TYPE.id(), 5, true));
        beasts.forEach(beast -> LostBeasts.giveBack(server, profile.id(), beast));
        helper.assertValueEqual(owedAfterRestart(server, profile.id()), beasts, "owed while the player is away");
        ServerPlayer back = Fixtures.player(helper, MIDDLE, profile);
        helper.assertValueEqual(books(back), 2, "books");
        helper.assertValueEqual(owedAfterRestart(server, profile.id()), List.of(), "owed after the delivery");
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
        ExtendedBeast.of(before).escapeFrom(player.getUUID(), elder, List.of(new BoundBeast(EmberwolfModule.TYPE, 2)));
        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        before.saveWithoutId(saved);

        BeastEntity after = EmberwolfModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.LOAD);
        after.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved.buildResult()));
        helper.assertValueEqual(ExtendedBeast.of(after).asBound(), elder, "the beast");
        after.remove(Entity.RemovalReason.KILLED);
        helper.assertValueEqual(books(player), 2, "books after it was lost, with one for the beast that was still to come");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void escapedBeastGivesItselfBackInPeaceful(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity wild = Fixtures.beast(helper, EmberwolfModule.TYPE, 2, MIDDLE);
        BeastEntity escaped = Fixtures.beast(helper, EmberwolfModule.TYPE, 4, MIDDLE);
        ExtendedBeast.of(escaped).escapeFrom(player.getUUID(), new BoundBeast(EmberwolfModule.TYPE, 4), List.of());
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
        return player.getInventory().countItem(ExtendedItems.BEAST_BOOK);
    }
}
