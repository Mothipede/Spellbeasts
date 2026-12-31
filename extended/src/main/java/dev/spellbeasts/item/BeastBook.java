package dev.spellbeasts.item;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.config.ExtendedConfig;
import dev.spellbeasts.util.Abyss;
import dev.spellbeasts.util.ByLevel;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A book that holds one beast. Use it and the beast helps you for a while, unless it is a curse or an Elder; sneak and use it
 * and the beast goes free.
 * While it helps, the book still holds it, so it can never be lost.
 */
public final class BeastBook extends Item {
    // Both in seconds, from docs/POWERS.md.
    private static final ByLevel TIME_OUT = new ByLevel(20, 22, 25, 28, 32, 36, 40);
    private static final ByLevel REST = new ByLevel(180, 170, 160, 150, 140, 120, 100);
    /** Game time at which the player may call a beast again. Saved, because the vanilla item cooldown isn't. */
    private static final AttachmentType<Long> RESTED_AT = AttachmentRegistry.create(Spellbeasts.id("book_rested_at"),
            builder -> builder.persistent(Codec.LONG).copyOnDeath());

    BeastBook(Properties properties) {
        super(properties);
    }

    public static ItemStack of(BoundBeast beast) {
        ItemStack book = new ItemStack(ExtendedItems.BEAST_BOOK);
        BeastItems.put(book, beast);
        BeastType<?> type = beast.resolve();
        if (type != null) {
            book.set(DataComponents.CUSTOM_MODEL_DATA, type.itemTint());
        }
        return book;
    }

    public static void register() {
        ServerPlayerEvents.JOIN.register(BeastBook::showRest);
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> showRest(newPlayer));
    }

    @Override
    public Component getName(ItemStack stack) {
        return BeastItems.beasts(stack).stream().findFirst()
                .<Component>map(beast -> Component.translatable("item.spellbeasts.beast_book.of", beast.displayName()))
                .orElseGet(() -> super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines,
                                TooltipFlag flag) {
        // First, because a book whose beast is unknown opens a page as well.
        if (ExtendedConfig.get().bookshelfDoorways) {
            lines.accept(Component.translatable("spellbeasts.tooltip.book.page").withStyle(ChatFormatting.GRAY));
        }
        BoundBeast beast = BeastItems.beasts(stack).stream().findFirst().orElse(null);
        BeastType<?> type = beast == null ? null : beast.resolve();
        if (type == null) {
            return;
        }
        if (canHelp(beast, type)) {
            lines.accept(Component.translatable("spellbeasts.tooltip.book.use", ticks(TIME_OUT, beast.level()) / 20)
                    .withStyle(ChatFormatting.GRAY));
        }
        lines.accept(Component.translatable("spellbeasts.tooltip.book.free").withStyle(ChatFormatting.GRAY));
    }

    /** Curses and Elders serve nobody; they can only be set free. */
    private static boolean canHelp(BoundBeast beast, BeastType<?> type) {
        return !BeastTraits.of(type).curse() && !beast.elder();
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack book = player.getItemInHand(hand);
        BoundBeast beast = BeastItems.beasts(book).stream().findFirst().orElse(null);
        BeastType<?> type = beast == null ? null : beast.resolve();
        if (type == null) {
            return InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }
        if (player.isSecondaryUseActive()) {
            return setFree(server, serverPlayer, hand, beast, type);
        }
        if (!canHelp(beast, type)) {
            serverPlayer.sendOverlayMessage(Component.translatable("spellbeasts.book.refuses"));
            return InteractionResult.FAIL;
        }
        return call(server, serverPlayer, beast, type);
    }

    private static InteractionResult call(ServerLevel level, ServerPlayer player, BoundBeast beast, BeastType<?> type) {
        BeastEntity helper = type.entity().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (helper == null) {
            return InteractionResult.FAIL;
        }
        place(helper, player, 1.5);
        int ticks = ticks(TIME_OUT, beast.level());
        ExtendedBeast.of(helper).startHelping(player, beast.level(), ticks);
        level.addFreshEntity(helper);
        level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1, 0.7F);
        // Covers the time out as well: only one beast at a time, and leaving the game early gains nothing.
        rest(player, ticks + ticks(REST, beast.level()));
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult setFree(ServerLevel level, ServerPlayer player, InteractionHand hand, BoundBeast beast,
                                             BeastType<?> type) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            // Wild beasts vanish at once in Peaceful, so it would be lost.
            player.sendOverlayMessage(Component.translatable("spellbeasts.book.peaceful"));
            return InteractionResult.FAIL;
        }
        BeastEntity wild = type.entity().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (wild == null) {
            return InteractionResult.FAIL;
        }
        place(wild, player, 3);
        ExtendedBeast.of(wild).release(beast);
        if (!level.addFreshEntity(wild)) {
            return InteractionResult.FAIL;
        }
        player.setItemInHand(hand, new ItemStack(Items.BOOK));
        level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1, 0.5F);
        return InteractionResult.SUCCESS;
    }

    /** In front of the player, or on the same spot if there is no room, or if it would fall into lava or the void there. */
    private static void place(BeastEntity beast, ServerPlayer player, double distance) {
        Vec3 ahead = player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(distance));
        beast.snapTo(ahead.x, ahead.y, ahead.z, player.getYRot(), 0);
        if (!player.level().noCollision(beast) || Abyss.isBelow(player.level(), ahead)) {
            beast.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
        }
    }

    /** Called when a helper has gone back into its book. It rests longer after losing all its health. */
    public static void startRest(ServerPlayer player, int beastLevel, boolean beaten) {
        rest(player, ticks(REST, beastLevel) * (beaten ? 2 : 1));
    }

    private static int ticks(ByLevel table, int level) {
        return Math.round(table.at(level) * 20);
    }

    /** One rest for all books, so carrying ten of them doesn't help. */
    private static void rest(ServerPlayer player, int ticks) {
        player.setAttached(RESTED_AT, player.level().getGameTime() + ticks);
        showRest(player);
    }

    private static void showRest(ServerPlayer player) {
        long left = player.getAttachedOrElse(RESTED_AT, 0L) - player.level().getGameTime();
        if (left > 0) {
            player.getCooldowns().addCooldown(ExtendedItems.BEAST_BOOK.getDefaultInstance(), (int) left);
        }
    }
}
