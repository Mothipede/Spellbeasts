package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import com.mojang.authlib.GameProfile;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

/** Beasts that have killed a player and come back for them. */
public final class OldFoeTests {
    private static final UUID SOMEBODY = UUID.fromString("5b1d7a52-0000-4000-8000-000000000001");

    /** It gets a name, and comes back a level higher each time it wins. Three can wait for one player. */
    @GameTest
    public void aKillerIsRemembered(GameTestHelper helper) {
        Fixtures.floor(helper);
        GameProfile profile = new GameProfile(UUID.randomUUID(), "loser");
        ServerPlayer player = Fixtures.player(helper, MIDDLE, profile);
        BeastEntity killer = killer(helper, 3);
        player = dieBy(killer, player);
        List<BoundBeast> foes = Poses.oldFoes(player);
        helper.assertValueEqual(foes.size(), 1, "foes after a death");
        helper.assertValueEqual(foes.getFirst().level(), 4, "its next level");
        helper.assertValueEqual(killer.beastLevel(), 3, "its level now");
        helper.assertTrue(killer.givenName().isPresent() && killer.givenName().equals(foes.getFirst().name()), "It has its name at once");
        helper.assertValueEqual(killer.getCustomName().getString(), killer.givenName().get(), "name over its head");

        for (int i = 0; i < 3; i++) {
            killer.setBeastLevel(Poses.oldFoes(player).getFirst().level());
            player = dieBy(killer, player);
        }
        helper.assertValueEqual(Poses.oldFoes(player).size(), 1, "the same one again and again");
        helper.assertValueEqual(Poses.oldFoes(player).getFirst().level(), 5, "highest level");

        for (int i = 0; i < 4; i++) {
            player = dieBy(killer(helper, 1), player);
        }
        helper.assertValueEqual(Poses.oldFoes(player).size(), 3, "most foes");
        helper.assertValueEqual(Poses.oldFoes(player).stream().map(BoundBeast::name).distinct().count(), 3L, "different names");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void beastsFromItemsAreNotRemembered(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE, new GameProfile(UUID.randomUUID(), "loser"));
        BeastEntity pulled = killer(helper, 3);
        pulled.pullOut(new BoundBeast(EmberwolfModule.TYPE, 3), 1);
        player = dieBy(pulled, player);
        BeastEntity escaped = killer(helper, 3);
        // Of somebody who isn't here, so that it stays theirs.
        escaped.escapeFrom(SOMEBODY, new BoundBeast(EmberwolfModule.TYPE, 3), List.of());
        player = dieBy(escaped, player);
        helper.assertTrue(Poses.oldFoes(player).isEmpty(), "Those belong to an item");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Half of its kind that appear for its player are the one with the name, and none of another kind or for others. */
    @GameTest
    public void itComesBackHalfTheTime(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE, new GameProfile(UUID.randomUUID(), "loser"));
        ServerPlayer friend = Fixtures.player(helper, MIDDLE);
        player = dieBy(killer(helper, 2), player);
        int again = 0;
        for (int i = 0; i < 200; i++) {
            BeastEntity beast = killer(helper, 1);
            Poses.appearFor(beast, friend);
            helper.assertTrue(beast.givenName().isEmpty(), "It isn't their foe");
            Poses.appearFor(beast, player);
            if (beast.givenName().isPresent()) {
                again++;
                helper.assertValueEqual(beast.beastLevel(), 3, "level of the one that comes back");
            }
            beast.discard();
        }
        // Outside of this by bad luck: less than once in 100,000 runs.
        helper.assertTrue(again > 65 && again < 135, again + " of 200 came back");
        BeastEntity boar = Fixtures.beast(helper, RazorbackModule.TYPE, 1, MIDDLE);
        for (int i = 0; i < 20; i++) {
            Poses.appearFor(boar, player);
        }
        helper.assertTrue(boar.givenName().isEmpty(), "Another kind");
        boar.discard();
        Fixtures.leave(player);
        Fixtures.leave(friend);
        helper.succeed();
    }

    /** Whoever takes it is even with it, and has its name in the item for good. */
    @GameTest
    public void itsNameStaysInTheItem(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE, new GameProfile(UUID.randomUUID(), "loser"));
        BeastEntity killer = killer(helper, 3);
        player = dieBy(killer, player);
        Optional<String> name = killer.givenName();
        // What happens to it when its chunk is unloaded and loaded again.
        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        killer.saveWithoutId(saved);
        killer.discard();
        BeastEntity again = EmberwolfModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.LOAD);
        again.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved.buildResult()));
        helper.getLevel().addFreshEntity(again);
        helper.assertValueEqual(again.givenName(), name, "name after loading");

        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD, true);
        Fixtures.kill(player, again);
        BoundBeast taken = BeastItems.get(sword, EmberwolfModule.TYPE.id());
        helper.assertTrue(taken != null && taken.name().equals(name), "The name should be in the sword, not " + taken);
        helper.assertValueEqual(taken.displayName().getString(), "Emberwolf III, " + name.get(), "text on the item");
        helper.assertTrue(Poses.oldFoes(player).isEmpty(), "That is settled");

        // It keeps the name when another one joins it, and when it breaks out.
        helper.assertValueEqual(BeastItems.bind(sword, new BoundBeast(EmberwolfModule.TYPE, 3)), BeastItems.BindResult.MERGED, "a second wolf");
        BoundBeast merged = BeastItems.get(sword, EmberwolfModule.TYPE.id());
        helper.assertTrue(merged.level() == 4 && merged.name().equals(name), "Joined: " + merged);
        BeastEntity escaped = killer(helper, 1);
        escaped.release(merged);
        helper.assertValueEqual(escaped.asBound(), merged, "the beast that broke out");
        escaped.discard();
        Fixtures.leave(player);
        helper.succeed();
    }

    /** One that leads a pack, because only that one has the power. */
    private static BeastEntity killer(GameTestHelper helper, int level) {
        return Fixtures.beast(helper, EmberwolfModule.TYPE, level, MIDDLE);
    }

    /** Lets this beast kill the player, and returns the player after coming back. */
    private static ServerPlayer dieBy(BeastEntity beast, ServerPlayer player) {
        player.hurtServer(player.level(), beast.damageSources().mobAttack(beast), 10000);
        ServerPlayer next = player.level().getServer().getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
        // Until a client says this, the game protects its player from all damage.
        next.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        next.setPos(player.position());
        return next;
    }
}
