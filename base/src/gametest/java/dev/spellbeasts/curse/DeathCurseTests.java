package dev.spellbeasts.curse;

import com.mojang.authlib.GameProfile;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.beast.riptail.RiptailModule;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.binder.Scribe;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.rune.Runes;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/** What a player who was killed by a beast or a Binder suffers, and how it ends. In this package to see the list of curses. */
public final class DeathCurseTests {
    /** One effect, nothing on the armour, and a use of every rune. Death and milk don't end it. */
    @GameTest
    public void aBeastCursesWhomItKills(GameTestHelper helper) {
        ServerPlayer player = victim(helper);
        player.setItemSlot(EquipmentSlot.HEAD, runed(Items.DIAMOND_HELMET));
        player.getInventory().setItem(20, runed(Items.DIAMOND_BOOTS));
        player = dieBy(helper, RazorbackModule.TYPE, player);
        helper.assertValueEqual(DeathCurse.of(player).size(), 1, "curses");
        Holder<MobEffect> effect = DeathCurse.of(player).getFirst().affliction().orElseThrow().effect();
        helper.assertTrue(player.hasEffect(effect), "It should have its effect at once");
        assertRunesLostAUse(helper);
        helper.assertTrue(lying(helper).stream().noneMatch(stack -> stack.has(CurseMark.COMPONENT)), "Beasts leave the items alone");
        // What a bucket of milk does.
        player.removeAllEffects();
        helper.assertTrue(player.hasEffect(effect), "Milk must not help");
        player = respawn(player, () -> { }, helper);
        helper.assertTrue(player.hasEffect(effect), "Nor another death");
        done(helper, player);
    }

    @GameTest
    public void aWinOverTheSameKindLiftsIt(GameTestHelper helper) {
        ServerPlayer player = dieBy(helper, RazorbackModule.TYPE, victim(helper));
        Fixtures.kill(player, Fixtures.beast(helper, RiptailModule.TYPE, 1, Fixtures.MIDDLE));
        helper.assertValueEqual(DeathCurse.of(player).size(), 1, "curses after a win over another kind");
        Fixtures.kill(player, Fixtures.beast(helper, RazorbackModule.TYPE, 1, Fixtures.MIDDLE));
        helper.assertTrue(DeathCurse.of(player).isEmpty() && player.getActiveEffects().isEmpty(), "It should be lifted");
        done(helper, player);
    }

    /** Vanishing on a sword, which is still there to be fetched, and gone if they die with it again. The Keymaster counts as well. */
    @GameTest(maxTicks = 60)
    public void aBinderCursesAnItem(GameTestHelper helper) {
        ServerPlayer first = victim(helper);
        first.getInventory().setItem(0, runed(Items.DIAMOND_SWORD));
        first.getInventory().setItem(20, runed(Items.DIAMOND_PICKAXE));
        ServerPlayer player = dieBy(helper, BinderModule.KEYMASTER, first);
        helper.assertTrue(player.getActiveEffects().isEmpty(), "A Binder leaves no affliction");
        assertRunesLostAUse(helper);
        ItemStack sword = find(helper, Items.DIAMOND_SWORD);
        helper.assertFalse(find(helper, Items.DIAMOND_PICKAXE).has(CurseMark.COMPONENT), "It wasn't at hand");
        clear(helper);
        player.getInventory().setItem(3, sword);
        // Before the Scribe in the next test dies, whose defeat counts for everyone within 32 blocks.
        helper.runAfterDelay(21, () -> {
            helper.assertTrue(has(helper, sword, Enchantments.VANISHING_CURSE), "The sword should have Curse of Vanishing");
            ServerPlayer again = respawn(player, () -> { }, helper);
            helper.assertTrue(lying(helper).isEmpty(), "The sword should be gone");
            done(helper, again);
        });
    }

    /** Binding on armour. The armour is put on again only after the win, so it can't have been freed with the rest. */
    @GameTest(maxTicks = 90)
    public void aWinOverAnyBinderLiftsIt(GameTestHelper helper) {
        ServerPlayer first = victim(helper);
        first.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        ServerPlayer player = dieBy(helper, BinderModule.GUARD, first);
        ItemStack chest = lying(helper).getFirst();
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(has(helper, chest, Enchantments.BINDING_CURSE), "The chestplate should have Curse of Binding");
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            Fixtures.kill(player, Fixtures.beast(helper, RazorbackModule.TYPE, 1, Fixtures.MIDDLE));
            helper.assertValueEqual(DeathCurse.of(player).size(), 1, "curses after a win over a beast");
            Scribe scribe = helper.spawn(BinderModule.SCRIBE, Fixtures.MIDDLE);
            scribe.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000);
            helper.assertTrue(DeathCurse.of(player).isEmpty(), "It should be lifted");
            player.setItemSlot(EquipmentSlot.CHEST, chest);
        });
        helper.runAfterDelay(50, () -> {
            helper.assertFalse(has(helper, chest, Enchantments.BINDING_CURSE), "The chestplate should come off");
            helper.assertFalse(chest.has(CurseMark.COMPONENT), "Nothing should be left on it");
            done(helper, player);
        });
    }

    /** One that was bound by the game itself stays so, and somebody else's armour isn't freed by who carries it. */
    @GameTest(maxTicks = 60)
    public void otherBindingsStay(GameTestHelper helper) {
        ServerPlayer first = victim(helper);
        ItemStack old = new ItemStack(Items.IRON_HELMET);
        old.enchant(enchantment(helper, Enchantments.BINDING_CURSE), 1);
        first.setItemSlot(EquipmentSlot.HEAD, old);
        first.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        ServerPlayer player = dieBy(helper, BinderModule.CATCHER, first);
        ItemStack helmet = find(helper, Items.IRON_HELMET);
        ItemStack legs = find(helper, Items.IRON_LEGGINGS);
        helper.assertTrue(!helmet.has(CurseMark.COMPONENT) && legs.has(CurseMark.COMPONENT), "It should take the free piece");
        ServerPlayer friend = Fixtures.player(helper, Fixtures.MIDDLE);
        friend.setItemSlot(EquipmentSlot.LEGS, legs.copy());
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        Fixtures.run(player, "spellbeasts uncurse");
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(has(helper, player.getItemBySlot(EquipmentSlot.HEAD), Enchantments.BINDING_CURSE), "The old curse is none of its business");
            helper.assertTrue(friend.getItemBySlot(EquipmentSlot.LEGS).has(CurseMark.COMPONENT), "These belong to somebody else");
            Fixtures.leave(friend);
            done(helper, player);
        });
    }

    /** A pack isn't beaten while one with its power is left. Friends in the fight share the win. */
    @GameTest
    public void aPackMustBeBeaten(GameTestHelper helper) {
        ServerPlayer player = dieBy(helper, RazorbackModule.TYPE, victim(helper));
        ServerPlayer friend = Fixtures.player(helper, Fixtures.MIDDLE);
        BeastEntity first = Fixtures.beast(helper, RazorbackModule.TYPE, 1, Fixtures.MIDDLE);
        BeastEntity second = Fixtures.beast(helper, RazorbackModule.TYPE, 1, Fixtures.MIDDLE);
        Fixtures.kill(friend, first);
        helper.assertValueEqual(DeathCurse.of(player).size(), 1, "curses while one is left");
        Fixtures.kill(friend, second);
        helper.assertTrue(DeathCurse.of(player).isEmpty(), "The friend's win should count");
        Fixtures.leave(friend);
        done(helper, player);
    }

    /** Neither by other deaths, nor when it is switched off, which also ends those there are. All in one tick. */
    @GameTest
    public void othersDontCurse(GameTestHelper helper) {
        ServerPlayer player = respawn(victim(helper), () -> { }, helper);
        helper.assertTrue(DeathCurse.of(player).isEmpty(), "Only beasts and Binders curse");
        player = dieBy(helper, RazorbackModule.TYPE, player);
        SpellbeastsConfig config = SpellbeastsConfig.get();
        config.deathCurse = false;
        try {
            player = dieBy(helper, RiptailModule.TYPE, player);
        } finally {
            config.deathCurse = true;
        }
        helper.assertTrue(DeathCurse.of(player).isEmpty() && player.getActiveEffects().isEmpty(), "Switched off, it should be over");
        done(helper, player);
    }

    static ServerPlayer victim(GameTestHelper helper) {
        Fixtures.floor(helper);
        return Fixtures.player(helper, Fixtures.MIDDLE, new GameProfile(UUID.randomUUID(), "victim"));
    }

    static ServerPlayer dieBy(GameTestHelper helper, BeastType<?> type, ServerPlayer player) {
        return dieBy(helper, type.entity(), player);
    }

    /** By a blow that kills through armour, but doesn't wear it out. */
    static ServerPlayer dieBy(GameTestHelper helper, EntityType<? extends Fighter> type, ServerPlayer player) {
        Fighter killer = helper.spawn(type, Fixtures.MIDDLE);
        ServerPlayer next = respawn(player, () -> player.hurtServer(player.level(), killer.damageSources().mobAttack(killer), 100), helper);
        killer.discard();
        return next;
    }

    private static ItemStack runed(Item item) {
        ItemStack stack = new ItemStack(item);
        Runes.apply(stack);
        return stack;
    }

    /** Of the two items with a rune, one at hand and one deep in the bag. A new rune has three uses. */
    private static void assertRunesLostAUse(GameTestHelper helper) {
        helper.assertValueEqual(lying(helper).stream().map(Runes::uses).toList(), List.of(2, 2), "uses left");
    }

    /** Lets the player die, by this or else by a command, and returns them after coming back to the same place. */
    static ServerPlayer respawn(ServerPlayer player, Runnable blow, GameTestHelper helper) {
        blow.run();
        if (!player.isDeadOrDying()) {
            player.kill(player.level());
        }
        player.connection.handleClientCommand(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
        ServerPlayer next = player.connection.player;
        next.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        next.setPos(helper.absoluteVec(Fixtures.MIDDLE));
        return next;
    }

    private static List<ItemStack> lying(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2)).stream()
                // Only gear. Another mod may give every player something to start with.
                .map(ItemEntity::getItem).filter(ItemStack::isDamageableItem).toList();
    }

    private static ItemStack find(GameTestHelper helper, Item item) {
        return lying(helper).stream().filter(stack -> stack.is(item)).findFirst().orElseThrow();
    }

    private static Holder<Enchantment> enchantment(GameTestHelper helper, ResourceKey<Enchantment> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    private static boolean has(GameTestHelper helper, ItemStack stack, ResourceKey<Enchantment> key) {
        return stack.getEnchantments().getLevel(enchantment(helper, key)) > 0;
    }

    static void clear(GameTestHelper helper) {
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2)).forEach(ItemEntity::discard);
    }

    static void done(GameTestHelper helper, ServerPlayer player) {
        clear(helper);
        Fixtures.leave(player);
        helper.succeed();
    }
}
