package dev.spellbeasts.trophy;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.SpellBoss;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Remembers the beast of a trophy. On the client it also has a small one that is only looked at: it is never part of the world. */
public final class TrophyBlockEntity extends BlockEntity {
    static final int ACT = 1;
    /** Blocks. */
    private static final double SEES = 8;
    private static final float NECK = 45;

    private @Nullable Trophy trophy;
    private @Nullable BeastEntity figure;
    /** Ticks until its attack is over. */
    private int acting;

    TrophyBlockEntity(BlockPos pos, BlockState state) {
        super(Trophies.BLOCK_ENTITY, pos, state);
    }

    public @Nullable Trophy trophy() {
        return trophy;
    }

    public float yRot() {
        return getBlockState().getValue(TrophyBlock.ROTATION) * 22.5F;
    }

    /** Client: the small beast, or null if there is none. */
    public @Nullable BeastEntity figure() {
        if (figure == null && trophy != null && level != null && level.isClientSide()) {
            figure = figure(trophy, level);
        }
        return figure;
    }

    /** A beast to look at. It is never ticked. */
    public static @Nullable BeastEntity figure(Trophy trophy, Level level) {
        if (trophy.type() == null) {
            return null;
        }
        BeastEntity beast = trophy.type().entity().create(level, EntitySpawnReason.LOAD);
        if (beast != null) {
            // It never gets one from a world, and the renderers ask for it.
            beast.setId(Integer.MAX_VALUE);
            beast.setRare(trophy.isRare());
            beast.setOnGround(true);
            beast.setYBodyRot(0);
            beast.yBodyRotO = 0;
            beast.setYHeadRot(0);
            beast.yHeadRotO = 0;
        }
        return beast;
    }

    void clientTick() {
        BeastEntity beast = figure();
        if (beast == null) {
            return;
        }
        beast.tickCount++;
        if (beast instanceof SpellBoss boss) {
            boss.turnHalo();
        }
        if (trophy.isGreat()) {
            watch(beast);
        }
        if (acting > 0 && --acting == 0) {
            beast.showAttack(null);
        }
    }

    /** It looks at whoever is near, as far as its neck turns. */
    private void watch(BeastEntity beast) {
        Vec3 eyes = Vec3.atCenterOf(worldPosition).add(0, 1.2, 0);
        Player player = level.getNearestPlayer(eyes.x, eyes.y, eyes.z, SEES, false);
        float yaw = 0;
        float pitch = 0;
        if (player != null) {
            Vec3 way = player.getEyePosition().subtract(eyes);
            yaw = Mth.wrapDegrees((float) Math.toDegrees(Mth.atan2(-way.x, way.z)) - yRot());
            // Whoever stands behind it is out of its sight.
            yaw = Math.abs(yaw) > 130 ? 0 : Math.clamp(yaw, -NECK, NECK);
            pitch = Math.clamp((float) Math.toDegrees(-Mth.atan2(way.y, way.horizontalDistance())), -20, 20);
        }
        beast.yHeadRotO = beast.getYHeadRot();
        beast.xRotO = beast.getXRot();
        beast.setYHeadRot(Mth.lerp(0.15F, beast.getYHeadRot(), yaw));
        beast.setXRot(Mth.lerp(0.15F, beast.getXRot(), pitch));
    }

    @Override
    public boolean triggerEvent(int event, int random) {
        if (event != ACT) {
            return super.triggerEvent(event, random);
        }
        if (level != null && level.isClientSide() && acting == 0 && figure() != null) {
            List<Attack> attacks = figure.attacks().stream().filter(attack -> trophy.isRare() || !trophy.type().rareAttacks().contains(attack)).toList();
            Attack attack = attacks.get(random % attacks.size());
            figure.showAttack(attack);
            acting = attack.length();
        }
        return true;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("Trophy", Trophy.CODEC, trophy);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        trophy = input.read("Trophy", Trophy.CODEC).orElse(null);
        figure = null;
        acting = 0;
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        trophy = components.get(Trophies.COMPONENT);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(Trophies.COMPONENT, trophy);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return saveCustomOnly(registries);
    }
}
