package dev.spellbeasts.test;

import com.mojang.authlib.GameProfile;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Things that most tests need. */
public final class Fixtures {
    public static final Vec3 MIDDLE = new Vec3(4, 2, 4);
    /** What the server has sent to each player that a test made. */
    private static final Map<ServerPlayer, EmbeddedChannel> CHANNELS = new WeakHashMap<>();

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
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "tester"), false);
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        CHANNELS.put(player, new EmbeddedChannel(connection));
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        // Until a client says this, the game protects its player from all damage.
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        Vec3 pos = helper.absoluteVec(at);
        player.snapTo(pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    /** The packets of this kind that the mod has sent to the player so far, oldest first. */
    public static <T extends CustomPacketPayload> List<T> sent(ServerPlayer player, Class<T> kind) {
        CHANNELS.get(player).runPendingTasks();
        return CHANNELS.get(player).outboundMessages().stream()
                .filter(ClientboundCustomPayloadPacket.class::isInstance)
                .map(packet -> ((ClientboundCustomPayloadPacket) packet).payload())
                .filter(kind::isInstance).map(kind::cast).toList();
    }

    public static void leave(ServerPlayer player) {
        player.level().getServer().getPlayerList().remove(player);
    }

    /** Gives the player this item, hot or cold. */
    public static ItemStack hold(ServerPlayer player, Item item, boolean hot) {
        ItemStack stack = new ItemStack(item);
        if (hot) {
            BeastItems.heat(stack, player.level());
        }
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

    public static int count(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                helper.getBounds().inflate(1), entity -> entity.getItem().is(item)).stream()
                .mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    public static ItemStack with(Item item, BeastType<?> type, int level) {
        ItemStack stack = new ItemStack(item);
        BeastItems.put(stack, new BoundBeast(type, level));
        return stack;
    }

    public static BlockPos middleBlock() {
        return BlockPos.containing(MIDDLE);
    }

    private Fixtures() {
    }
}
