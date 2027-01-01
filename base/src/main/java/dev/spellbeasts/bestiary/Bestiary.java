package dev.spellbeasts.bestiary;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.binder.Binder;
import dev.spellbeasts.lair.LairKeeper;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jspecify.annotations.Nullable;

/**
 * What a player has found out about the beasts. It belongs to the player and not to the book, so losing that costs nothing. Only
 * the player's own client gets a copy.
 *
 * @param finds one short text for each thing that is known, made by the methods below
 */
public record Bestiary(Set<String> finds) {
    private static final Bestiary EMPTY = new Bestiary(Set.of());
    private static final Codec<Bestiary> CODEC = Codec.STRING.listOf().xmap(list -> new Bestiary(Set.copyOf(list)), one -> List.copyOf(new TreeSet<>(one.finds)));
    static final AttachmentType<Bestiary> TYPE = AttachmentRegistry.create(Spellbeasts.id("bestiary"), builder -> builder
            .persistent(CODEC).copyOnDeath()
            .syncWith(ByteBufCodecs.fromCodecWithRegistries(CODEC), AttachmentSyncPredicate.targetOnly()));

    public static void register() {
        LorePageItem.register();
        ArchivistDrawing.register();
        ReadPages.register();
        // A blow that kills is not among the first ones. A win is noted with its reward.
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> blow(victim, source.getEntity()));
        ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> blow(victim, source.getEntity()));
    }

    private static void blow(Entity victim, @Nullable Entity attacker) {
        if (victim instanceof ServerPlayer player && attacker instanceof BeastEntity beast) {
            meet(player, beast);
        } else if (attacker instanceof ServerPlayer player && victim instanceof BeastEntity beast) {
            meet(player, beast);
        } else if (victim instanceof ServerPlayer player && attacker instanceof Binder archivist) {
            note(player, Set.of(metArchivist(archivist.getType())));
        } else if (attacker instanceof ServerPlayer player && victim instanceof Binder archivist) {
            note(player, Set.of(metArchivist(archivist.getType())));
        }
    }

    // The things one can know

    public static String met(BeastType<?> type) {
        return "met/" + type.id();
    }

    public static String livesIn(BeastType<?> type, BeastGroup land) {
        return "lives/" + type.id() + "/" + land.getSerializedName();
    }

    public static String gives(BeastType<?> type, ResourceKey<Enchantment> enchantment) {
        return "gives/" + type.id() + "/" + enchantment.identifier();
    }

    /** That there is a rare one of its kind, by having fought it. */
    public static String metRare(BeastType<?> type) {
        return "rare/" + type.id();
    }

    /** One of the Archivists, who get their colours in the book like the beasts. */
    public static String metArchivist(EntityType<?> type) {
        return "met/" + BuiltInRegistries.ENTITY_TYPE.getKey(type);
    }

    /** @param page one of {@link LorePageItem#all} */
    public static String lorePage(String page) {
        return "lore/" + page;
    }

    // What is found out

    /** On the client, only that of the player who sits there is known. */
    public static Bestiary of(Player player) {
        return player.getAttachedOrElse(TYPE, EMPTY);
    }

    public boolean knows(String find) {
        return finds.contains(find);
    }

    /** The player fights this beast. If that is in its lair, they also know now where it lives. */
    public static void meet(ServerPlayer player, BeastEntity beast) {
        if (!beast.beastType().hasLairs() || beast.isBorrowed() || beast.isHelper()) {
            return;
        }
        Set<String> news = new TreeSet<>(Set.of(met(beast.beastType())));
        if (beast.isRare()) {
            news.add(metRare(beast.beastType()));
        }
        BeastGroup land = LairKeeper.landOf((ServerLevel) beast.level(), beast);
        if (land != null) {
            news.add(livesIn(beast.beastType(), land));
        }
        note(player, news);
    }

    /** @return how much of it was new. The very first find brings the book itself, unless the player has made one */
    public static int note(ServerPlayer player, Set<String> news) {
        Set<String> old = of(player).finds;
        if (old.containsAll(news)) {
            return 0;
        }
        Set<String> all = new TreeSet<>(old);
        all.addAll(news);
        player.setAttached(TYPE, new Bestiary(Set.copyOf(all)));
        player.connection.send(new ClientboundSoundEntityPacket(SoundEvents.BOOK_PAGE_TURN,
                SoundSource.PLAYERS, player, 1, 1, player.getRandom().nextLong()));
        for (String page : LorePageItem.PAGES) {
            if (all.contains(lorePage(page))) {
                award(player, "lore_page", page);
                award(player, "all_lore_pages", page);
            }
        }
        return all.size() - old.size();
    }

    private static void award(ServerPlayer player, String advancement, String page) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(Spellbeasts.id(advancement));
        if (holder != null) {
            player.getAdvancements().award(holder, "page_" + page);
        }
    }

    // What there is to find out

    /** The lands in which it can have a lair. */
    public static List<BeastGroup> landsOf(BeastType<?> type) {
        return Arrays.stream(BeastGroup.values()).filter(land -> land.beasts().contains(type) || type.bossOf().contains(land)).toList();
    }
}
