package dev.spellbeasts.bestiary;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.BookwildItems;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.bookwild.CaveBlocks;
import dev.spellbeasts.curse.Affliction;
import dev.spellbeasts.runesilver.Runesilver;
import dev.spellbeasts.shapeshifter.Lands;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;
import org.jspecify.annotations.Nullable;

/** What the {@link Bestiary} can know besides the beasts of the base mod: the Rune Wilds, the curse beasts and runesilver. */
public final class WildFinds {
    /** That somebody has been at one of these. */
    public static final String RUIN = "been/ruin";
    public static final String ARENA = "been/arena";
    public static final String TEMPLE = "been/temple";
    /** That one of them has turned into a beast before their eyes. */
    public static final String SHAPESHIFTER = "been/shapeshifter";

    /** The one about the old portal, which is a chapter of its own. Camps in the overworld have it, and far more often than any other page. */
    public static final String PORTAL_PAGE = "portal";
    /** The other lore pages of Extended, all in the chapter about the Rune Wilds. */
    public static final String THOSE_IN_WHITE = "those_in_white", RUINS_PAGE = "ruins", ARENAS_PAGE = "arenas", TEMPLE_PAGE = "temple", PRAYER_PAGE = "prayer";

    /** That somebody has had one of these. */
    public static final String RUNESILVER = "found/runesilver";
    public static final String RUNEROOT = "found/runeroot";
    public static final String UPGRADE = "found/runesilver_upgrade";

    private static final ResourceKey<LootTable> CAMP = table("chests/binder_camp"), PAGE_IN_CAMP = table("old_portal_page");

    private static final int LOOKS_EVERY = 20;

    public static void register() {
        List.of(PORTAL_PAGE, THOSE_IN_WHITE, RUINS_PAGE, ARENAS_PAGE, TEMPLE_PAGE, PRAYER_PAGE).forEach(LorePageItem::add);
        LootTableEvents.MODIFY.register((key, builder, source, registries) -> {
            if (key.equals(CAMP)) {
                builder.withPool(LootPool.lootPool().add(NestedLootTable.lootTableReference(registries.lookupOrThrow(Registries.LOOT_TABLE).getOrThrow(PAGE_IN_CAMP))));
            }
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
            blow(victim, source.getEntity());
            if (victim instanceof ServerPlayer player && taken > 0 && source.getEntity() instanceof BeastEntity beast && isWildCurseBeast(beast)) {
                Bestiary.note(player, Set.of(cursedBy(beast.beastType())));
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> blow(victim, source.getEntity()));
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            if (level.getGameTime() % LOOKS_EVERY != 0) {
                return;
            }
            List.copyOf(level.players()).forEach(WildFinds::lookIntoPockets);
            if (level.dimension() == BookwildModule.DIMENSION) {
                List.copyOf(level.players()).forEach(player -> lookAround(level, player));
            }
        });
    }

    private static ResourceKey<LootTable> table(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id(path));
    }

    // The things one can know

    public static String been(Lands lands) {
        return "been/" + lands.getSerializedName();
    }

    public static String livesIn(BeastType<?> type, Lands lands) {
        return "lives/" + type.id() + "/wilds_" + lands.getSerializedName();
    }

    /** What its blows do to a player, by having felt one. */
    public static String cursedBy(BeastType<?> type) {
        return "cursed/" + type.id();
    }

    /** That the Shifters of these lands turn into this beast. */
    public static String shape(Lands lands, BeastType<?> type) {
        return "shape/" + lands.getSerializedName() + "/" + type.id();
    }

    /** That they have won this piece of the altar. */
    public static String piece(Lands lands) {
        return "piece/" + lands.getSerializedName();
    }

    /** That they have had this piece of runesilver gear. */
    public static String gear(Item item) {
        return "gear/" + BuiltInRegistries.ITEM.getKey(item).getPath();
    }

    // What is found out

    /** The Shifters are kin of theirs, but they leave no curse of their own. */
    public static boolean isCurseBeast(BeastType<?> type) {
        return BeastTraits.of(type).curse() && Affliction.of(type.id()) != null;
    }

    private static boolean isWildCurseBeast(BeastEntity beast) {
        return isCurseBeast(beast.beastType()) && !beast.isBorrowed();
    }

    private static void blow(Entity victim, @Nullable Entity attacker) {
        if (victim instanceof ServerPlayer player && attacker instanceof BeastEntity beast) {
            meet(player, beast);
        } else if (attacker instanceof ServerPlayer player && victim instanceof BeastEntity beast) {
            meet(player, beast);
        }
    }

    private static void meet(ServerPlayer player, BeastEntity beast) {
        if (!isWildCurseBeast(beast)) {
            return;
        }
        BeastType<?> type = beast.beastType();
        Set<String> news = new HashSet<>(Set.of(Bestiary.met(type)));
        ServerLevel level = (ServerLevel) beast.level();
        Lands lands = Lands.at(level, beast.blockPosition());
        if (lands != null && lands.isHomeOf(type, level.registryAccess())) {
            news.add(livesIn(type, lands));
        }
        Bestiary.note(player, news);
    }

    /** Once a second in the Rune Wilds. */
    public static void lookAround(ServerLevel level, ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }
        Set<String> news = new HashSet<>();
        BlockPos pos = player.blockPosition();
        String site = siteAt(level, pos);
        if (site != null) {
            news.add(site);
        }
        Lands lands = Lands.at(level, pos);
        // The dungeon below a ruin is not one of the caves.
        if (lands != null && !(lands == Lands.CAVES && RUIN.equals(site))) {
            news.add(been(lands));
        }
        Bestiary.note(player, news);
    }

    /** Once a second in every world, because most gear is made at home. */
    public static void lookIntoPockets(ServerPlayer player) {
        Set<String> news = new HashSet<>();
        for (ItemStack stack : player.getInventory()) {
            if (stack.is(BookwildItems.RAW_RUNESILVER) || stack.is(BookwildBlocks.RUNESILVER_ORE.asItem())) {
                news.add(RUNESILVER);
            } else if (stack.is(BookwildItems.RUNEROOT_STICK) || stack.is(CaveBlocks.RUNEROOT.asItem()) || stack.is(CaveBlocks.ROOTED_ROCK.asItem())) {
                news.add(RUNEROOT);
            } else if (stack.is(BookwildItems.RUNESILVER_UPGRADE)) {
                news.add(UPGRADE);
            } else if (Runesilver.isGear(stack)) {
                news.add(gear(stack.getItem()));
            }
        }
        Bestiary.note(player, news);
    }

    private static @Nullable String siteAt(ServerLevel level, BlockPos pos) {
        String[] site = {null};
        level.structureManager().getStructureWithPieceAt(pos, structure -> {
            site[0] = siteOf(structure);
            return site[0] != null;
        });
        return site[0];
    }

    private static @Nullable String siteOf(Holder<Structure> structure) {
        return structure.unwrapKey().map(ResourceKey::identifier).filter(id -> id.getNamespace().equals(Spellbeasts.MOD_ID)).map(Identifier::getPath).map(path -> switch (path) {
            case "archivist_ruin" -> RUIN;
            case "open_arena", "arena_in_lakes_or_spires", "cave_arena" -> ARENA;
            case "altar_temple" -> TEMPLE;
            default -> null;
        }).orElse(null);
    }

    public static void sawShape(ServerPlayer player, Lands lands, BeastType<?> shape) {
        Bestiary.note(player, Set.of(SHAPESHIFTER, shape(lands, shape)));
    }

    public static void wonPiece(ServerPlayer player, Lands lands) {
        Bestiary.note(player, Set.of(piece(lands)));
    }

    private WildFinds() {
    }
}
