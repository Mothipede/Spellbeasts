package dev.spellbeasts.test;

import com.mojang.authlib.GameProfile;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.map.Pawprints;
import dev.spellbeasts.map.TrailRunes;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.locks.LockSupport;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Things that most tests need. */
public final class Fixtures {
    public static final Vec3 MIDDLE = new Vec3(4, 2, 4);

    /** A stone floor, so that nothing falls. */
    public static void floor(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
    }

    /** A real player in Survival, on the server's player list. Leaves again when the test calls {@link #leave}. */
    public static ServerPlayer player(GameTestHelper helper, Vec3 at) {
        return player(helper, at, new GameProfile(UUID.randomUUID(), "tester"));
    }

    /** The same for someone who has been here before. */
    public static ServerPlayer player(GameTestHelper helper, Vec3 at, GameProfile profile) {
        // The game only runs the plot itself: a beast that flies over its edge would hang in the air there.
        AABB plot = helper.getBounds().inflate(16);
        BoundingBox.fromCorners(BlockPos.containing(plot.getMinPosition()), BlockPos.containing(plot.getMaxPosition())).intersectingChunks()
                .forEach(chunk -> helper.getLevel().setChunkForced(chunk.x(), chunk.z(), true));
        return player(helper.getLevel(), helper.absoluteVec(at), profile);
    }

    /** The same anywhere in the world. */
    public static ServerPlayer player(ServerLevel level, Vec3 pos, GameProfile profile) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        ServerPlayer player = new TestPlayer(level, cookie, new EmbeddedChannel(connection));
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        // Until a client says this, the game protects its player from all damage.
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        player.snapTo(pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    /** The pawprints shown to the player since the last call, from the player to the beast. */
    public static List<ClientboundLevelParticlesPacket> prints(ServerPlayer player) {
        return particles(player, Pawprints.PAWPRINT);
    }

    /** The runes of a map shown to the player since the last call, from the player to the lair. */
    public static List<ClientboundLevelParticlesPacket> runes(ServerPlayer player) {
        return particles(player, TrailRunes.RUNE);
    }

    private static List<ClientboundLevelParticlesPacket> particles(ServerPlayer player, ParticleType<?> kind) {
        return take(player, ClientboundLevelParticlesPacket.class).stream().filter(packet -> packet.particle().getType() == kind).toList();
    }

    /** The packets of this kind sent to the player since the last call. Forgets all the others. */
    public static <T extends Packet<?>> List<T> take(ServerPlayer player, Class<T> kind) {
        List<T> packets = new ArrayList<>();
        for (Object sent; (sent = ((TestPlayer) player).channel.readOutbound()) != null; ) {
            if (kind.isInstance(sent)) {
                packets.add(kind.cast(sent));
            }
        }
        return packets;
    }

    /** The packets of this kind that the mod has sent to the player so far, oldest first. */
    public static <T extends CustomPacketPayload> List<T> sent(ServerPlayer player, Class<T> kind) {
        EmbeddedChannel channel = ((TestPlayer) player).channel;
        channel.runPendingTasks();
        return channel.outboundMessages().stream()
                .filter(ClientboundCustomPayloadPacket.class::isInstance)
                .map(packet -> ((ClientboundCustomPayloadPacket) packet).payload())
                .filter(kind::isInstance).map(kind::cast).toList();
    }

    /** The messages shown above the player's hotbar so far. */
    public static List<Component> messages(ServerPlayer player) {
        return ((TestPlayer) player).messages;
    }

    /** Lets time pass for the player alone. The game only does this for players with a real connection. */
    public static void tick(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) {
            player.doTick();
        }
    }

    public static void leave(ServerPlayer player) {
        player.level().getServer().getPlayerList().remove(player);
    }

    /** Whether the player has this advancement of the mod. */
    public static boolean has(ServerPlayer player, String advancement) {
        var holder = player.level().getServer().getAdvancements().get(Spellbeasts.id(advancement));
        return player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    /** Gives the player this item. */
    public static ItemStack hold(ServerPlayer player, Item item) {
        ItemStack stack = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return stack;
    }

    /** A beast that stands still. */
    public static BeastEntity beast(GameTestHelper helper, BeastType<?> type, int level, Vec3 at) {
        BeastEntity beast = helper.spawn(type.entity(), at);
        beast.setNoAi(true);
        beast.setBeastLevel(level);
        return beast;
    }

    /** Kills it with a blow from the player's main hand. */
    public static void kill(ServerPlayer player, BeastEntity beast) {
        beast.hurtServer(player.level(), player.damageSources().playerAttack(player), 10000);
    }

    /** A player's own blow that kills whatever it hits, however well it is protected. */
    public static DamageSource deadlyBlow(ServerPlayer player) {
        return new DamageSource(player.damageSources().genericKill().typeHolder(), player);
    }

    public static int count(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                helper.getBounds().inflate(1), entity -> entity.getItem().is(item)).stream()
                .mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    /** Whether the trick against it has worked at least once. */
    public static boolean trickWorked(Fighter fighter) {
        return TestMod.TRICKED.contains(fighter);
    }

    /**
     * For tests that may take many thousands of ticks. {@link GameTestHelper#onEachTick} would put every one of those ticks on a
     * list at the start and read all of it in each tick, which took most of the time of a fight report.
     */
    public static void onEachTick(GameTestHelper helper, int atMost, Runnable what) {
        helper.startSequence().thenExecuteFor(atMost, what);
    }

    /** Whether no other mod adds to Spellbeasts. Some tests describe what only the base mod by itself does. */
    public static boolean isAlone() {
        return FabricLoader.getInstance().getEntrypointContainers("spellbeasts", ModInitializer.class).isEmpty();
    }

    public static BlockPos middleBlock() {
        return BlockPos.containing(MIDDLE);
    }

    /** Runs a command as this player, but with the rights of an operator. */
    public static void run(ServerPlayer player, String command) {
        var server = player.level().getServer();
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withEntity(player).withLevel(player.level()).withPosition(player.position()), command);
    }

    /** A real player that also writes down what it is told. */
    private static final class TestPlayer extends ServerPlayer {
        private final List<Component> messages = new ArrayList<>();
        /** Keeps every packet that a client would get. */
        private final EmbeddedChannel channel;

        private TestPlayer(ServerLevel level, CommonListenerCookie cookie, EmbeddedChannel channel) {
            super(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
            this.channel = channel;
        }

        @Override
        public void sendOverlayMessage(Component message) {
            messages.add(message);
            super.sendOverlayMessage(message);
        }
    }

    private Fixtures() {
    }

    /**
     * For waiting until land or light is made. That happens in the background and in real time, but the test server runs thousands
     * of ticks in a second. So as long as it isn't done, a tick takes as long here as in play.
     */
    public static void assertInTime(GameTestHelper helper, boolean isDone, String otherwise) {
        if (!isDone) {
            LockSupport.parkNanos(50_000_000);
        }
        helper.assertTrue(isDone, otherwise);
    }

    /** The health of an ordinary wild one. It is set for a fair fight and changes now and then, so no test should know the number. */
    public static float healthOf(BeastType<?> type) {
        return (float) DefaultAttributes.getSupplier(type.entity()).getBaseValue(Attributes.MAX_HEALTH);
    }

    /** @param damage what its attacks say that they do, all together, to a player with 20 health and no armour */
    public static void assertTook(GameTestHelper helper, LivingEntity player, BeastType<?> by, float damage, String what) {
        float expected = 20 - damage * by.strength();
        helper.assertTrue(Math.abs(player.getHealth() - expected) < 0.01, what + ": expected " + expected + ", got " + player.getHealth());
    }
}
