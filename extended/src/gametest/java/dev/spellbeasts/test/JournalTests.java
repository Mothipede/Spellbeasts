package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.beast.ThrownChainedBook;
import dev.spellbeasts.beast.Tracks;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.quarrymole.QuarrymoleModule;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.config.ExtendedConfig;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.Essence;
import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.journal.Journal;
import dev.spellbeasts.journal.JournalItem;
import dev.spellbeasts.journal.Page;
import dev.spellbeasts.journal.Page.Note;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;
import static dev.spellbeasts.test.Fixtures.has;

/** What gets into the journal, and when; the hints of the first hour; the advancements. */
public final class JournalTests {
    private static final Vec3 NEXT = MIDDLE.add(1, 0, 0);

    // The journal

    @GameTest
    public void firstBlowBringsTheBook(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        helper.assertValueEqual(Journal.of(player), Journal.EMPTY, "journal of a new player");
        BeastEntity beast = Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT);
        hit(player, beast);
        hit(player, beast);
        helper.assertValueEqual(page(player).notes(), Set.of(Note.MET), "notes");
        helper.assertValueEqual(Journal.of(player).latest().orElse(null), ExtendedTestMod.testBeast.id(), "where it opens");
        helper.assertValueEqual(player.getInventory().countItem(JournalItem.JOURNAL), 1, "journals, only one ever");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "Not in the hand that is fighting");
        done(helper, player);
    }

    @GameTest
    public void fullInventoryDropsTheBook(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        for (int slot = 0; slot < player.getInventory().getNonEquipmentItems().size(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        hit(player, Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT));
        helper.assertValueEqual(Fixtures.count(helper, JournalItem.JOURNAL), 1, "journals on the ground");
        done(helper, player);
    }

    @GameTest
    public void beingHitIsMeetingToo(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        hurtBy(player, Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT), 1);
        helper.assertTrue(page(player).has(Note.MET), "Met");
        done(helper, player);
    }

    @GameTest
    public void printsAreNoted(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        expect(helper, player, "something_out_there",
                () -> Tracks.PRINT_FOUND.invoker().onPrintFound(player, Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT)));
        helper.assertValueEqual(page(player).notes(), Set.of(Note.TRACKED), "notes");
        helper.assertValueEqual(player.getInventory().countItem(JournalItem.JOURNAL), 1, "journals");
        done(helper, player);
    }

    @GameTest
    public void helpersAndLentBeastsAreNotForTheJournal(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity lent = Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT);
        ExtendedFixtures.borrow(lent);
        hit(player, lent);
        hurtBy(player, lent, 1);
        lent.open(20);
        BeastEntity helping = Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT);
        ExtendedBeast.of(helping).startHelping(player, 3, 1000);
        hit(player, helping);
        helper.assertValueEqual(Journal.of(player), Journal.EMPTY, "journal");
        done(helper, player);
    }

    @GameTest
    public void deathBringsAHintAndTheJournalSurvivesIt(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        hurtBy(player, Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT), 10000);
        helper.assertTrue(player.isDeadOrDying(), "Dead");
        ServerPlayer again = helper.getLevel().getServer().getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
        helper.assertTrue(page(again).has(Note.HINT), "Hint after a death");
        helper.assertValueEqual(Fixtures.count(helper, JournalItem.JOURNAL), 1, "journals lying with the other things");
        done(helper, again);
    }

    @GameTest
    public void whoKnowsTheTrickGetsNoHint(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity beast = Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT);
        beast.open(20);
        Journal before = Journal.of(player);
        hurtBy(player, beast, 10000);
        helper.assertTrue(player.isDeadOrDying(), "Dead");
        helper.assertValueEqual(Journal.of(player), before, "journal after a death that teaches nothing new");
        done(helper, player);
    }

    @GameTest
    public void deathByFireCountsForWhoLitIt(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        hurtBy(player, Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT), 1);
        helper.assertFalse(page(player).has(Note.HINT), "No hint yet");
        player.damageCooldownTime = 0;
        player.hurtServer(helper.getLevel(), player.damageSources().onFire(), 10000);
        helper.assertTrue(page(player).has(Note.HINT), "Hint");
        done(helper, player);
    }

    /** One blow a second for 61 seconds. */
    @GameTest(maxTicks = 1400)
    public void aLongFightBringsAHint(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity beast = Fixtures.beast(helper, ExtendedTestMod.testBeast, 7, NEXT);
        for (int second = 0; second <= 61; second++) {
            boolean early = second == 58;
            helper.runAfterDelay(1 + second * 20, () -> {
                beast.setHealth(beast.getMaxHealth());
                hit(player, beast);
                if (early) {
                    helper.assertFalse(page(player).has(Note.HINT), "Too early for a hint");
                }
            });
        }
        helper.runAfterDelay(1 + 61 * 20 + 1, () -> {
            helper.assertTrue(page(player).has(Note.HINT), "Hint after a minute");
            done(helper, player);
        });
    }

    @GameTest
    public void trickIsLearnedByThoseWhoSeeIt(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ServerPlayer friend = Fixtures.player(helper, MIDDLE.add(0, 0, 2));
        ServerPlayer ghost = Fixtures.player(helper, MIDDLE);
        ghost.setGameMode(GameType.SPECTATOR);
        ServerPlayer far = Fixtures.player(helper, MIDDLE.add(0, 40, 0));
        BeastEntity beast = Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT);
        beast.open(20);
        for (ServerPlayer witness : new ServerPlayer[] {player, friend}) {
            helper.assertTrue(page(witness).has(Note.TRICK) && page(witness).has(Note.MET), "Trick for those who saw it");
        }
        helper.assertValueEqual(Journal.of(ghost), Journal.EMPTY, "journal of a spectator");
        helper.assertValueEqual(Journal.of(far), Journal.EMPTY, "journal of someone far away");
        Fixtures.leave(friend);
        Fixtures.leave(ghost);
        Fixtures.leave(far);
        done(helper, player);
    }

    @GameTest
    public void trickIsNotLearnedThroughAWall(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        for (int y = 2; y < 6; y++) {
            for (int x = 0; x < 8; x++) {
                helper.setBlock(x, y, 6, Blocks.STONE);
            }
        }
        Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, new Vec3(4, 2, 7.5)).open(20);
        helper.assertFalse(page(player).has(Note.TRICK), "Not through a wall");
        done(helper, player);
    }

    /** It opens nothing, so this one has to tell the journal itself. */
    @GameTest
    public void waterIsTheTrickOfTheWolf(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity wolf = Fixtures.beast(helper, EmberwolfModule.TYPE, 3, NEXT);
        wolf.onSplash(new PotionContents(Potions.WATER));
        helper.assertTrue(Journal.of(player).page(EmberwolfModule.TYPE.id()).has(Note.TRICK), "Trick");
        done(helper, player);
    }

    @GameTest
    public void coldKillAndHotKill(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Fixtures.hold(player, Items.IRON_SWORD);
        Fixtures.kill(player, Fixtures.beast(helper, ExtendedTestMod.testBeast, 2, NEXT));
        helper.assertValueEqual(page(player).notes(), Set.of(Note.MET, Note.LOST), "notes after a cold kill");
        ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
        Fixtures.kill(player, Fixtures.beast(helper, ExtendedTestMod.testBeast, 2, NEXT));
        helper.assertTrue(page(player).has(Note.TAKEN), "Taken");
        helper.assertFalse(page(player).has(Note.CLEAN), "Level II is too easy for the mark");
        helper.assertValueEqual(page(player).level(), 2, "best level");
        done(helper, player);
    }

    @GameTest
    public void cleanOnlyWithoutAScratch(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity beast = Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT);
        hurtBy(player, beast, 1);
        Fixtures.kill(player, beast);
        helper.assertFalse(page(player).has(Note.CLEAN), "Hurt once");
        // The next fight starts afresh, and cold kills count as well.
        Fixtures.kill(player, Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT));
        helper.assertTrue(page(player).has(Note.CLEAN), "Not hurt this time");
        done(helper, player);
    }

    @GameTest
    public void fallingToDeathAfterAColdBlowIsAColdKill(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Fixtures.hold(player, Items.IRON_SWORD);
        BeastEntity beast = Fixtures.beast(helper, ExtendedTestMod.testBeast, 2, NEXT);
        hit(player, beast);
        // Nobody is named as the killer here.
        beast.die(helper.getLevel().damageSources().fall());
        helper.assertValueEqual(page(player).notes(), Set.of(Note.MET, Note.LOST), "notes");
        done(helper, player);
    }

    @GameTest
    public void fallingToDeathAfterAHotBlowIsNoColdKill(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
        BeastEntity beast = Fixtures.beast(helper, ExtendedTestMod.testBeast, 2, NEXT);
        hit(player, beast);
        beast.die(helper.getLevel().damageSources().fall());
        helper.assertFalse(page(player).has(Note.LOST), "The weapon was hot");
        // But who changes to a cold one for the last blow has to learn why there is no beast in it.
        BeastEntity next = Fixtures.beast(helper, ExtendedTestMod.testBeast, 2, NEXT);
        hit(player, next);
        Fixtures.hold(player, Items.IRON_SWORD);
        Fixtures.kill(player, next);
        helper.assertTrue(page(player).has(Note.LOST), "The last blow was cold");
        done(helper, player);
    }

    @GameTest
    public void fullWeaponIsNoColdKill(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
        for (BeastType<?> type : BeastTypes.all()) {
            if (type != ExtendedTestMod.testBeast && BeastItems.freePlaces(sword) > 0) {
                BeastItems.put(sword, new BoundBeast(type, 1));
            }
        }
        Fixtures.kill(player, Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT));
        helper.assertFalse(page(player).has(Note.LOST) || page(player).has(Note.TAKEN), "The weapon was hot, only full");
        done(helper, player);
    }

    @GameTest
    public void chainedBookTakesTooAndLimpingIsNoted(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity beast = Fixtures.beast(helper, ExtendedTestMod.testBeast, 4, NEXT);
        beast.setHealth(beast.getMaxHealth() / 5);
        hit(player, beast);
        helper.assertTrue(page(player).has(Note.LIMPED), "Limped");
        helper.assertTrue(has(player, "recipes/chained_book"), "The recipe of the chained book is known now");
        throwBook(player, beast);
        helper.assertTrue(page(player).has(Note.TAKEN), "Taken");
        helper.assertValueEqual(page(player).level(), 4, "best level");
        done(helper, player);
    }

    @GameTest
    public void usingAPowerWritesItsLine(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_SWORD, ExtendedTestMod.testBeast, 3));
        helper.assertTrue(page(player).families().isEmpty(), "Holding it isn't using it");
        hit(player, Fixtures.beast(helper, EmberwolfModule.TYPE, 3, NEXT));
        helper.assertValueEqual(page(player).families(), Set.of(Family.MELEE), "families");
        helper.assertValueEqual(page(player).level(), 3, "level of a beast that somebody else gave them");
        helper.assertFalse(page(player).has(Note.TAKEN), "But they haven't taken it");
        done(helper, player);
    }

    @GameTest
    public void pairIsNotedOnce(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack pick = ExtendedFixtures.hold(player, Items.DIAMOND_PICKAXE, true);
        BeastItems.put(pick, new BoundBeast(AnvilbackModule.TYPE, 2));
        Fixtures.kill(player, Fixtures.beast(helper, QuarrymoleModule.TYPE, 2, NEXT));
        helper.assertTrue(BeastItems.level(pick, QuarrymoleModule.TYPE.id()) > 0, "Both in the pickaxe");
        helper.assertValueEqual(Journal.of(player).pairs().keySet(), Set.of("power.spellbeasts.pair.wide_bore"), "pairs");
        helper.assertTrue(has(player, "better_together") && has(player, "not_just_for_swords"), "Both advancements");
        done(helper, player);
    }

    /** What this pair does depends on the lower of the two levels. */
    @GameTest
    public void pairGetsItsNewNumbers(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = ExtendedFixtures.hold(player, Items.DIAMOND_SWORD, true);
        BeastItems.put(sword, new BoundBeast(StormheronModule.TYPE, 5));
        Fixtures.kill(player, holder(helper, EmberwolfModule.TYPE));
        for (int level = 3; level <= 4; level++) {
            helper.assertValueEqual(BeastItems.level(sword, EmberwolfModule.TYPE.id()), level, "level of the wolf");
            String line = BeastTraits.of(EmberwolfModule.TYPE).power().describePair(sword, Family.MELEE, level).getString();
            helper.assertValueEqual(Journal.of(player).pairs().get("power.spellbeasts.thunderhead").getString(), line, "the pair at this level");
            feed(player, sword, EmberwolfModule.TYPE, 64);
        }
        done(helper, player);
    }

    /** The curses are left out on purpose: the book turns to gold without them. */
    @GameTest
    public void goldOnlyForEverything(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        helper.assertTrue(Journal.counted().size() < BeastTypes.all().size(), "The curses don't count");
        for (BeastType<?> type : Journal.counted()) {
            helper.assertFalse(Journal.of(player).isComplete(), "Not yet");
            ExtendedFixtures.hold(player, Items.NETHERITE_SWORD, true);
            Fixtures.kill(player, holder(helper, type));
        }
        helper.assertTrue(Journal.of(player).isComplete(), "Every beast taken and clean");
        helper.assertTrue(has(player, "the_whole_alphabet"), "Advancement");
        Journal.counted().forEach(type -> Fixtures.beast(helper, type, 1, NEXT).open(20));
        helper.assertTrue(has(player, "old_hand"), "All tricks seen");
        ItemStack book = new ItemStack(JournalItem.JOURNAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        book.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(book.get(DataComponents.ITEM_MODEL).getPath(), "journal_gold", "look of the book");
        ServerPlayer friend = Fixtures.player(helper, MIDDLE);
        book.use(helper.getLevel(), friend, InteractionHand.MAIN_HAND);
        Fixtures.leave(friend);
        done(helper, player);
    }

    @GameTest
    public void savedAndLoaded(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack pick = ExtendedFixtures.hold(player, Items.DIAMOND_PICKAXE, true);
        BeastItems.put(pick, new BoundBeast(AnvilbackModule.TYPE, 2));
        Fixtures.kill(player, Fixtures.beast(helper, QuarrymoleModule.TYPE, 3, NEXT));
        ServerPlayer loaded = reload(helper, player, saved -> { });
        helper.assertValueEqual(Journal.of(loaded), Journal.of(player), "journal after loading");
        helper.assertFalse(Journal.of(loaded).pages().isEmpty(), "Something was saved");
        Fixtures.leave(loaded);
        done(helper, player);
    }

    /** From a newer version, or with a beast of a mod that is gone: only what nobody knows may be missing. */
    @GameTest
    public void unknownNamesDoNotSpoilTheRest(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack pick = ExtendedFixtures.hold(player, Items.DIAMOND_PICKAXE, true);
        BeastItems.put(pick, new BoundBeast(AnvilbackModule.TYPE, 2));
        Fixtures.kill(player, Fixtures.beast(helper, QuarrymoleModule.TYPE, 3, NEXT));
        Identifier gone = Identifier.fromNamespaceAndPath("another_mod", "gone_beast");
        ServerPlayer loaded = reload(helper, player, saved -> {
            CompoundTag journal = saved.getCompoundOrEmpty("spellbeasts:journal");
            CompoundTag pages = journal.getCompoundOrEmpty("pages");
            CompoundTag page = pages.getCompoundOrEmpty(QuarrymoleModule.TYPE.id().toString());
            pages.put(gone.toString(), page.copy());
            page.getListOrEmpty("notes").add(StringTag.valueOf("a_later_note"));
            journal.putString("latest", gone.toString());
        });
        Page mole = Journal.of(player).page(QuarrymoleModule.TYPE.id());
        helper.assertTrue(mole.has(Note.TAKEN), "Taken");
        helper.assertValueEqual(Journal.of(loaded).page(QuarrymoleModule.TYPE.id()), mole, "page with an unknown note");
        helper.assertValueEqual(Journal.of(loaded).page(gone), mole, "page of a beast that isn't installed");
        helper.assertValueEqual(Journal.of(loaded).pairs(), Journal.of(player).pairs(), "pairs");
        helper.assertValueEqual(Journal.of(loaded).count(Note.TAKEN), 1, "beasts that count");
        Fixtures.leave(loaded);
        done(helper, player);
    }

    /** A beast without texts would have an empty page, which nobody notices when it is added. */
    @GameTest
    public void everyBeastHasItsTexts(GameTestHelper helper) {
        for (BeastType<?> type : BeastTypes.all()) {
            boolean isBoss = type.entity().create(helper.getLevel(), EntitySpawnReason.COMMAND).isBoss();
            for (String part : isBoss ? List.of("signs") : List.of("signs", "hint", "trick")) {
                String key = "journal." + type.id().toLanguageKey() + "." + part;
                helper.assertTrue(type.id().getPath().startsWith("test_") || Language.getInstance().has(key), "No text for " + key);
            }
        }
        helper.succeed();
    }

    /** In a tooltip a missing text shows its key. */
    @GameTest
    public void everyPowerHasItsTexts(GameTestHelper helper) {
        for (BeastType<?> type : BeastTypes.all()) {
            for (Family family : Family.values()) {
                String key = ((TranslatableContents) BeastTraits.of(type).power().describe(type, family, 1).getContents()).getKey();
                helper.assertTrue(type.id().getPath().startsWith("test_") || Language.getInstance().has(key), "No text for " + key);
            }
        }
        helper.succeed();
    }

    // Hints

    @GameTest
    public void coldBladeSaysSoOnce(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity beast = Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT);
        hit(player, beast);
        helper.assertValueEqual(told(player, "cold"), 0L, "hints for a bare fist");
        Fixtures.hold(player, Items.IRON_SWORD);
        hit(player, beast);
        hit(player, beast);
        helper.assertValueEqual(told(player, "cold"), 1L, "hints");
        Fixtures.kill(player, beast);
        Fixtures.kill(player, Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT));
        helper.assertValueEqual(told(player, "lost"), 1L, "hints after two cold kills");
        ServerPlayer loaded = reload(helper, player, saved -> { });
        Fixtures.hold(loaded, Items.IRON_SWORD);
        Fixtures.kill(loaded, Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT));
        helper.assertValueEqual(told(loaded, "cold") + told(loaded, "lost"), 0L, "hints after leaving the game and coming back");
        Fixtures.leave(loaded);
        done(helper, player);
    }

    /** It must not wipe out the line about the cold weapon, so it waits until the blows have stopped. */
    @GameTest(maxTicks = 300)
    public void journalLineWaitsForAQuietMoment(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity beast = Fixtures.beast(helper, ExtendedTestMod.testBeast, 7, NEXT);
        for (int blow = 0; blow < 4; blow++) {
            helper.runAfterDelay(1 + blow * 50, () -> hit(player, beast));
        }
        helper.runAfterDelay(160, () -> helper.assertValueEqual(told(player, "journal"), 0L, "lines during the fight"));
        helper.runAfterDelay(260, () -> {
            helper.assertValueEqual(told(player, "journal"), 1L, "lines after it");
            done(helper, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void journalLineComesAfterADeathToo(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        hurtBy(player, Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT), 10000);
        ServerPlayer again = helper.getLevel().getServer().getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
        helper.runAfterDelay(25, () -> {
            // The new player object doesn't write down what it is told, but the connection is still the old one.
            String text = Component.translatable("spellbeasts.hint.journal").getString();
            long lines = Fixtures.take(player, ClientboundSystemChatPacket.class).stream()
                    .filter(packet -> packet.overlay() && packet.content().getString().equals(text)).count();
            helper.assertValueEqual(lines, 1L, "lines");
            done(helper, again);
        });
    }

    @GameTest(maxTicks = 500)
    public void fireTeachesHeatingThreeTimesAtMost(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Vec3 fire = campfire(helper);
        Fixtures.hold(player, Items.IRON_SWORD);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, fire);
        helper.runAfterDelay(25, () -> {
            helper.assertValueEqual(told(player, "heat"), 0L, "hints before there is anything to catch");
            hit(player, Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT));
        });
        // By then the line about the journal has come and gone.
        helper.runAfterDelay(275, () -> helper.assertValueEqual(told(player, "heat"), 1L, "hints for one long look"));
        for (int look = 2; look <= 4; look++) {
            int expected = Math.min(look, 3);
            helper.runAfterDelay(200 + look * 50, () -> player.setXRot(-90));
            helper.runAfterDelay(225 + look * 50, () -> player.lookAt(EntityAnchorArgument.Anchor.EYES, fire));
            helper.runAfterDelay(249 + look * 50, () -> helper.assertValueEqual(told(player, "heat"), (long) expected, "hints"));
        }
        helper.runAfterDelay(460, () -> done(helper, player));
    }

    @GameTest(maxTicks = 400)
    public void whoHasHeatedKnowsHowButIsStillWarnedOfTheCold(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Vec3 fire = campfire(helper);
        BeastEntity beast = Fixtures.beast(helper, ExtendedTestMod.testBeast, 7, NEXT);
        hit(player, beast);
        Fixtures.hold(player, Items.IRON_SWORD);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, fire);
        player.setShiftKeyDown(true);
        UseItemCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND);
        helper.assertTrue(BeastItems.isHot(player.getMainHandItem(), helper.getLevel()), "Heated");
        helper.assertTrue(has(player, "red_hot"), "Advancement");
        BeastItems.quench(player.getMainHandItem());
        helper.runAfterDelay(260, () -> {
            helper.assertValueEqual(told(player, "journal"), 1L, "lines about the journal");
            helper.assertValueEqual(told(player, "heat"), 0L, "hints after they have done it");
            hit(player, beast);
            helper.assertValueEqual(told(player, "cold"), 1L, "warnings when it has gone cold");
            done(helper, player);
        });
    }

    @GameTest
    public void hintsCanBeTurnedOff(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Fixtures.hold(player, Items.IRON_SWORD);
        ExtendedConfig.get().hints = false;
        try {
            Fixtures.kill(player, Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT));
        } finally {
            ExtendedConfig.get().hints = true;
        }
        helper.assertValueEqual(told(player, "cold") + told(player, "lost"), 0L, "hints");
        helper.assertTrue(page(player).has(Note.LOST), "The journal is written all the same");
        done(helper, player);
    }

    // Advancements

    @GameTest
    public void advancementsOfAHunt(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Fixtures.hold(player, Items.IRON_SWORD);
        expect(helper, player, "gone_cold", () -> Fixtures.kill(player, Fixtures.beast(helper, ExtendedTestMod.testBeast, 1, NEXT)));
        ItemStack sword = ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
        expect(helper, player, "into_the_blade", () -> Fixtures.kill(player, Fixtures.beast(helper, ExtendedTestMod.testBeast, 1, NEXT)));
        helper.assertFalse(has(player, "not_just_for_swords"), "A sword is a sword");
        expect(helper, player, "good_appetite", () -> feed(player, sword, ExtendedTestMod.testBeast, 4));
        helper.assertValueEqual(page(player).level(), 2, "level after feeding");
        BeastEntity open = Fixtures.beast(helper, ExtendedTestMod.testBeast, 1, NEXT);
        expect(helper, player, "so_thats_how", () -> open.open(20));
        open.discard();
        expect(helper, player, "on_a_short_chain", () -> {
            BeastEntity weak = Fixtures.beast(helper, ExtendedTestMod.testBeast, 1, NEXT);
            weak.setHealth(1);
            throwBook(player, weak);
        });
        expect(helper, player, "it_remembers_you", () -> {
            BeastEntity loose = Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT);
            ExtendedBeast.of(loose).escapeFrom(player.getUUID(), new BoundBeast(ExtendedTestMod.testBeast, 3), List.of());
            ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
            Fixtures.kill(player, loose);
        });
        done(helper, player);
    }

    @GameTest
    public void somebodyElsesLooseBeastRemembersNobody(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ServerPlayer other = Fixtures.player(helper, MIDDLE);
        BeastEntity loose = Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, NEXT);
        ExtendedBeast.of(loose).escapeFrom(other.getUUID(), new BoundBeast(ExtendedTestMod.testBeast, 3), List.of());
        ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
        Fixtures.kill(player, loose);
        helper.assertFalse(has(player, "it_remembers_you"), "It broke out of somebody else's gear");
        Fixtures.leave(other);
        done(helper, player);
    }

    /** Each one the tab shows, so that a file with a mistake doesn't just go missing. */
    @GameTest
    public void everyAdvancementLoads(GameTestHelper helper) {
        for (String name : new String[] {"something_out_there", "red_hot", "gone_cold", "into_the_blade", "good_appetite", "so_thats_how",
                "not_just_for_swords", "better_together", "it_remembers_you", "on_a_short_chain", "old_hand", "the_whole_alphabet",
                "between_the_lines", "rune_key", "runesilver", "tablet", "all_tablets", "founder"}) {
            var advancement = helper.getLevel().getServer().getAdvancements().get(id(name));
            helper.assertTrue(advancement != null, "Didn't load: " + name);
            var tree = helper.getLevel().getServer().getAdvancements().tree();
            helper.assertValueEqual(tree.get(advancement).root().holder().id(), id("root"), "the tab of " + name);
            var display = advancement.value().display().orElseThrow();
            for (Component text : new Component[] {display.title(), display.description()}) {
                helper.assertFalse(text.getString().startsWith("advancements."), "No text: " + text.getString());
            }
        }
        helper.succeed();
    }

    // Helpers

    private static void expect(GameTestHelper helper, ServerPlayer player, String advancement, Runnable deed) {
        helper.assertFalse(has(player, advancement), "Too early for " + advancement);
        deed.run();
        helper.assertTrue(has(player, advancement), "Not granted: " + advancement);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("spellbeasts", path);
    }

    private static Page page(ServerPlayer player) {
        return Journal.of(player).page(ExtendedTestMod.testBeast.id());
    }

    private static long told(ServerPlayer player, String hint) {
        String text = Component.translatable("spellbeasts.hint." + hint, Component.keybind("key.sneak"), Component.keybind("key.use"))
                .getString();
        return Fixtures.messages(player).stream().filter(message -> message.getString().equals(text)).count();
    }

    /** One of this kind that carries the power: some packs come with members that don't. */
    private static BeastEntity holder(GameTestHelper helper, BeastType<?> type) {
        BeastEntity beast = Fixtures.beast(helper, type, 3, NEXT);
        helper.assertTrue(beast.holdsPower(), type.id() + " carries its power");
        return beast;
    }

    /** A lit one within reach. */
    private static Vec3 campfire(GameTestHelper helper) {
        Fixtures.floor(helper);
        helper.setBlock(4, 2, 6, Blocks.CAMPFIRE);
        return helper.absoluteVec(new Vec3(4.5, 2.2, 6.5));
    }

    private static void hit(ServerPlayer player, BeastEntity beast) {
        beast.damageCooldownTime = 0;
        beast.hurtServer(player.level(), player.damageSources().playerAttack(player), 1);
    }

    private static void hurtBy(ServerPlayer player, BeastEntity beast, float damage) {
        player.damageCooldownTime = 0;
        player.hurtServer(player.level(), player.damageSources().mobAttack(beast), damage);
    }

    /** Clicks on the item with this much essence. */
    private static void feed(ServerPlayer player, ItemStack holder, BeastType<?> type, int count) {
        Slot slot = new Slot(new SimpleContainer(holder), 0, 0, 0, Slot.Section.CONTAINER);
        Essence.of(type, count).overrideStackedOnOther(slot, ClickAction.PRIMARY, player);
    }

    /** A new player with everything that is saved with this one, after a change to the file. */
    private static ServerPlayer reload(GameTestHelper helper, ServerPlayer player, Consumer<CompoundTag> change) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, player.registryAccess());
        player.saveWithoutId(output);
        CompoundTag saved = output.buildResult();
        change.accept(saved.getCompoundOrEmpty("fabric:attachments"));
        ServerPlayer loaded = Fixtures.player(helper, MIDDLE);
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, player.registryAccess(), saved));
        return loaded;
    }

    /** From right beside it, so that it can't miss. */
    private static void throwBook(ServerPlayer player, BeastEntity beast) {
        ThrownChainedBook book = new ThrownChainedBook(player.level(), player, new ItemStack(ExtendedItems.CHAINED_BOOK));
        book.snapTo(beast.getX(), beast.getY(0.5), beast.getZ() - 1.5);
        player.level().addFreshEntity(book);
        book.shoot(0, 0, 1, 3, 0);
        book.tick();
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        Fixtures.leave(player);
        helper.succeed();
    }
}
