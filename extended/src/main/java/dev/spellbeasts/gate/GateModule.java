package dev.spellbeasts.gate;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.binder.WildSites;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.colosseum.ColosseumModule;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.rune.RuneStoneBlock;
import dev.spellbeasts.shapeshifter.Lands;
import dev.spellbeasts.util.ModBlocks;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The ways between the worlds: the portal to the Bookwild ({@link Gate}), and there the altar whose pieces open the way to the
 * colosseum ({@link ColosseumWay}). {@code art/bookwild/gate.py} makes the pictures and models that belong to it.
 */
public final class GateModule {
    public static final Block KEYSTONE = ModBlocks.register("keystone", KeystoneBlock::new, BlockBehaviour.Properties.of()
        .mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops().strength(10, 1200).sound(BlockSoundSets.DEEPSLATE_BRICKS)
        .lightLevel(state -> state.getValue(KeystoneBlock.LOCK) == KeystoneBlock.Lock.EMPTY ? 0 : 10));
    public static final BlockEntityType<KeystoneBlockEntity> KEYSTONE_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Spellbeasts.id("keystone"),
        new BlockEntityType<>(KeystoneBlockEntity::new, Set.of(KEYSTONE)));
    public static final Block PORTAL = ModBlocks.register("bookwild_portal", PortalBlock::new, unbreakable()
        .mapColor(MapColor.COLOR_RED).noCollision().lightLevel(state -> state.getValue(PortalBlock.IS_OPEN) ? 14 : 7));

    /** Can't be broken, or its tablets could be lost. */
    public static final Block ALTAR = ModBlocks.register("altar", AltarBlock::new, unbreakable()
        .mapColor(MapColor.TERRACOTTA_WHITE).noOcclusion().lightLevel(state -> state.getValue(AltarBlock.LIT) ? 15 : 0));
    public static final BlockEntityType<AltarBlockEntity> ALTAR_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Spellbeasts.id("altar"),
        new BlockEntityType<>(AltarBlockEntity::new, Set.of(ALTAR)));

    /** Every Keymaster of a hold leaves one. Four make a {@link #RUNE_KEY} on a {@link RuneStoneBlock}. */
    public static final Item KEY_FRAGMENT = ModItems.register("rune_key_fragment", Item::new, new Item.Properties().stacksTo(16).fireResistant());
    /** One is enough for all portals, because it is never used up. */
    public static final Item RUNE_KEY = ModItems.register("rune_key", Item::new, new Item.Properties().stacksTo(1).fireResistant());
    public static final Item KEYSTONE_ITEM = ModItems.register("keystone", p -> new BlockItem(KEYSTONE, p), new Item.Properties().useBlockDescriptionPrefix());
    static final Item SPLASH_DRAGON_BREATH = ModItems.register("splash_dragon_breath", DragonBreathItem::new, breath());
    static final Item LINGERING_DRAGON_BREATH = ModItems.register("lingering_dragon_breath", LingeringDragonBreathItem::new, breath());

    static final SoundEvent KEY_IN = sound("keystone.insert");
    static final SoundEvent KEY_OUT = sound("keystone.take");
    static final SoundEvent KEY_TURNS = sound("keystone.turn");
    static final SoundEvent KEYSTONE_HUMS = sound("keystone.hum");
    static final SoundEvent GROUND_TREMBLES = sound("bookwild_portal.tremble");
    static final SoundEvent PORTAL_FADES = sound("bookwild_portal.fade");
    static final SoundEvent PORTAL_OPENS = sound("bookwild_portal.open");
    static final SoundEvent PORTAL_HUMS = sound("bookwild_portal.hum");
    static final SoundEvent TABLET_LAID = sound("altar.lay");
    static final SoundEvent TABLETS_SHAKE = sound("altar.shake");
    static final SoundEvent TABLETS_JOIN = sound("altar.join");
    static final SoundEvent ALTAR_SHINES = sound("altar.shine");
    static final SoundEvent WAY_OPENS = sound("colosseum_way.open");

    /** What the Ender Dragon leaves, so that nobody has to have caught her breath during the fight. */
    private static final int BREATHS = 4;
    /** Beside the way home on the island in the End, where nothing falls into it. */
    private static final BlockPos BREATHS_AT = new BlockPos(6, 0, 0);
    /** In the game's own steps of chunks, as for {@code /locate}. */
    private static final int ALTAR_SEARCH = 100;
    private static final int PULL_AGAIN = 40;

    /** One of the old runes, which rises out of the portal. */
    public static final SimpleParticleType PORTAL_RUNE = FabricParticleTypes.simple();

    private static Item.Properties breath() {
        return new Item.Properties().stacksTo(1).component(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.of(0xC44BD6),
            List.of(new MobEffectInstance(MobEffects.INSTANT_DAMAGE)), Optional.empty()));
    }

    public static void register() {
        RuneStoneBlock.addRecipe(KEY_FRAGMENT, RUNE_KEY);
        // Their names up to version 37.
        for (Registry<?> registry : List.of(BuiltInRegistries.BLOCK, BuiltInRegistries.ITEM, BuiltInRegistries.BLOCK_ENTITY_TYPE)) {
            registry.addAlias(Spellbeasts.id("key_block"), Spellbeasts.id("keystone"));
        }
        BuiltInRegistries.ITEM.addAlias(Spellbeasts.id("gate_key"), Spellbeasts.id("rune_key"));
        BuiltInRegistries.ITEM.addAlias(Spellbeasts.id("gate_key_fragment"), Spellbeasts.id("rune_key_fragment"));
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, Spellbeasts.id("portal_rune"), PORTAL_RUNE);
        KeystoneBlock.register();
        Gate.register();
        Arrivals.register();
        WildBorder.register();
        ColosseumWay.register();
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> {
            output.accept(KEYSTONE_ITEM);
            output.accept(KEY_FRAGMENT);
            output.accept(RUNE_KEY);
            output.accept(SPLASH_DRAGON_BREATH);
            output.accept(LINGERING_DRAGON_BREATH);
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (level.dimension() == Level.END && entity instanceof EnderDragon dragon && dragon.getRemovalReason() == Entity.RemovalReason.KILLED) {
                BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, BREATHS_AT);
                ItemEntity breaths = new ItemEntity(level, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, new ItemStack(Items.DRAGON_BREATH, BREATHS), 0, 0.2, 0);
                breaths.setUnlimitedLifetime();
                level.addFreshEntity(breaths);
            }
        });
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (!player.getItemInHand(hand).is(Lands.PIECES) || level.dimension() != BookwildModule.DIMENSION) {
                return InteractionResult.PASS;
            }
            if (player instanceof ServerPlayer holder && !holder.getCooldowns().isOnCooldown(holder.getItemInHand(hand))) {
                holder.getCooldowns().addCooldown(holder.getItemInHand(hand), PULL_AGAIN);
                pull(holder);
            }
            return InteractionResult.SUCCESS;
        });
        registerCommands();
    }

    /** A piece in the hand shows the way to the nearest altar with a line of sparks. */
    private static void pull(ServerPlayer player) {
        BlockPos altar = nearestAltar(player);
        if (altar == null) {
            return;
        }
        Vec3 from = player.getEyePosition().add(0, -0.4, 0);
        Vec3 way = Vec3.atCenterOf(altar).subtract(from).multiply(1, 0, 1).normalize();
        for (double far = 1; far <= 10; far += 0.4) {
            Vec3 at = from.add(way.scale(far));
            player.level().sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0.03, 0.03, 0.03, 0);
        }
        player.level().playSound(null, player.blockPosition(), TABLET_LAID, SoundSource.PLAYERS, 0.4F, 1.4F);
    }

    /** The foot of the nearest temple with an altar, or null. Only in the Bookwild. */
    static @Nullable BlockPos nearestAltar(ServerPlayer player) {
        ServerLevel wild = player.level();
        var structure = wild.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, Spellbeasts.id("altar_temple")));
        BlockPos found = wild.findNearestMapStructure(HolderSet.direct(structure), player.blockPosition(), ALTAR_SEARCH, false);
        StructureStart start = found == null ? null : wild.getChunk(found).getStartForStructure(structure.value());
        return start == null ? null : WildSites.entrance(start);
    }

    // For trying it out

    private static void registerCommands() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
            Commands.literal(Spellbeasts.MOD_ID)
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.literal("portal").executes(context -> givePortal(context.getSource()))
                    .then(Commands.literal("open").executes(context -> openPortal(context.getSource()))))
                .then(Commands.literal("altar").executes(context -> visitAltar(context.getSource()))
                    .then(Commands.literal("pieces").executes(context -> givePieces(context.getSource()))))
                .then(Commands.literal("way_back").executes(context -> openWayBack(context.getSource())))));
    }

    /** {@code /spellbeasts portal}: everything one portal takes. */
    private static int givePortal(CommandSourceStack source) throws CommandSyntaxException {
        give(source, new ItemStack(KEYSTONE_ITEM, 4), new ItemStack(Items.POLISHED_BLACKSTONE_BRICKS, 8), new ItemStack(Items.REDSTONE_BLOCK, 4), new ItemStack(RUNE_KEY), new ItemStack(SPLASH_DRAGON_BREATH));
        return 1;
    }

    /** {@code /spellbeasts portal open}: a finished one, two blocks ahead. */
    private static int openPortal(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!GateTravel.canStandIn(player.level())) {
            source.sendFailure(Component.translatable("commands.spellbeasts.portal.wrong_place"));
            return 0;
        }
        Gate.build(player.level(), player.blockPosition().relative(player.getDirection(), 5));
        return 1;
    }

    /** {@code /spellbeasts altar pieces}: one of each shapeshifter. */
    private static int givePieces(CommandSourceStack source) throws CommandSyntaxException {
        for (Lands lands : Lands.values()) {
            give(source, new ItemStack(lands.piece()));
        }
        return 1;
    }

    /** {@code /spellbeasts altar}: goes to the nearest one, from anywhere in the Bookwild. */
    private static int visitAltar(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        BlockPos altar = player.level().dimension() == BookwildModule.DIMENSION ? nearestAltar(player) : null;
        if (altar == null) {
            source.sendFailure(Component.translatable("commands.spellbeasts.altar.none"));
            return 0;
        }
        player.teleportTo(player.level(), altar.getX() + 0.5, altar.getY() + 1, altar.getZ() + 0.5, Set.of(), 0, 0, true);
        return 1;
    }

    /** {@code /spellbeasts way_back}: opens the way out of the colosseum without a win. */
    private static int openWayBack(CommandSourceStack source) {
        ServerLevel colosseum = source.getServer().getLevel(ColosseumModule.DIMENSION);
        if (colosseum != null) {
            ColosseumWay.openWayBack(colosseum);
        }
        return 1;
    }

    private static void give(CommandSourceStack source, ItemStack... stacks) throws CommandSyntaxException {
        for (ItemStack stack : stacks) {
            source.getPlayerOrException().getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
        }
    }

    private static BlockBehaviour.Properties unbreakable() {
        return BlockBehaviour.Properties.of().strength(-1, 3600000).noLootTable().pushReaction(PushReaction.IMMOVEABLE).sound(BlockSoundSets.DEEPSLATE_BRICKS);
    }

    private static SoundEvent sound(String name) {
        Identifier id = Spellbeasts.id("block." + name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    private GateModule() {
    }
}
