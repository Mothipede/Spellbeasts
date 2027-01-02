package dev.spellbeasts.client.trophy;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.trophy.Trophies;
import dev.spellbeasts.trophy.Trophy;
import dev.spellbeasts.trophy.TrophyBlockEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/** The small beast on a trophy in a hand, on the ground or in the inventory. */
final class TrophyItemRenderer implements SpecialModelRenderer<Trophy> {
    /** One for each kind, because every slot that shows one asks in every frame. */
    private final Map<Trophy, BeastEntity> figures = new HashMap<>();
    private final GreatTrophy great;
    private @Nullable ClientLevel level;

    private TrophyItemRenderer(GreatTrophy great) {
        this.great = great;
    }

    @Override
    public @Nullable Trophy extractArgument(ItemStack stack) {
        return Trophies.in(stack);
    }

    @Override
    public void submit(@Nullable Trophy trophy, PoseStack poses, SubmitNodeCollector collector, int light, int overlay, boolean hasFoil, int outline) {
        ClientLevel now = Minecraft.getInstance().level;
        if (trophy == null || now == null) {
            return;
        }
        if (now != level) {
            figures.clear();
            level = now;
        }
        BeastEntity beast = figures.computeIfAbsent(trophy, key -> TrophyBlockEntity.figure(key, now));
        if (beast != null) {
            float scale = trophy.isGreat() ? GreatTrophy.scale(beast) : TrophyRenderer.scale(beast);
            if (trophy.isGreat()) {
                great.draw(trophy, now.getGameTime() % 72, 0, light, poses, collector);
            }
            TrophyRenderer.draw(TrophyRenderer.look(beast, 0, light), trophy.isGreat() ? GreatTrophy.TOP : TrophyRenderer.PLINTH, scale, 0,
                    poses, collector, new CameraRenderState());
        }
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        output.accept(new Vector3f(0.1F, 0, 0.1F));
        output.accept(new Vector3f(0.9F, 1, 0.9F));
    }

    record Unbaked() implements SpecialModelRenderer.Unbaked<Trophy> {
        static final MapCodec<Unbaked> CODEC = MapCodec.unit(new Unbaked());

        @Override
        public SpecialModelRenderer<Trophy> bake(BakingContext context) {
            return new TrophyItemRenderer(new GreatTrophy(context.entityModelSet()));
        }

        @Override
        public MapCodec<Unbaked> type() {
            return CODEC;
        }
    }
}
