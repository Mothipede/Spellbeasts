package dev.spellbeasts.beast.thousandshard;

import dev.spellbeasts.util.Fleeting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** A piece of its long back that can be hit. It can't be seen, because the body that lies there is drawn with the rest of it. */
public final class TailPiece extends Fleeting {
    private @Nullable Thousandshard body;

    TailPiece(EntityType<? extends TailPiece> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    static TailPiece grow(Thousandshard body) {
        TailPiece piece = new TailPiece(ThousandshardModule.TAIL, body.level());
        piece.body = body;
        piece.snapTo(body.position());
        body.level().addFreshEntity(piece);
        return piece;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && (body == null || body.isRemoved() || !body.isAlive())) {
            discard();
        }
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return body != null && body.hurtServer(level, source, damage);
    }
}
