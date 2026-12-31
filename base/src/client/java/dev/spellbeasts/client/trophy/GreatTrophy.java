package dev.spellbeasts.client.trophy;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.client.ThingRenderer;
import dev.spellbeasts.trophy.Trophy;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** The black and gold plinth of a super rare spell boss, with a small piece of the place where it fights and a plaque. */
final class GreatTrophy {
    private static final Identifier SKIN = Spellbeasts.id("textures/entity/boss_trophy/boss_trophy.png");
    private static final Identifier GLOW = Spellbeasts.id("textures/entity/boss_trophy/boss_trophy_glow.png");
    /** The parts that show such a place are called after the beast. With them, how many blocks the largest side of its box takes up. */
    private static final Map<String, Float> PLACES = Map.of("stormheron", 1.5F, "nine_blades", 1.2F, "thousandshard", 1.05F,
            "cinder", 1.15F, "quiet_one", 1.3F, "mother_shell", 0.95F);
    /** The plinth is a little larger in the model file, to have room for its edges. */
    private static final float SCALE = 16 / 18F;
    /** The top of the plinth, in blocks. */
    static final float TOP = 17 / 16F * SCALE;
    private static final float PLAQUE_FRONT = 8 / 16F * SCALE;
    private static final float PLAQUE_MIDDLE = 8.5F / 16 * SCALE;
    private static final float PLAQUE_WIDTH = 0.52F;
    private static final float LETTERS = 0.0105F;
    private static final int GOLD = 0xFFF3CE6A;

    private final ThingRenderer.Model<Look> model;

    GreatTrophy(EntityModelSet models) {
        model = new ThingRenderer.Model<>(models.bakeLayer(TrophyClientModule.GREAT), GreatTrophy::movements);
    }

    /** One of them in one frame. */
    private static final class Look extends EntityRenderState {
        private String place;
    }

    private static Consumer<Look> movements(ModelPart root) {
        KeyframeAnimation idle = BossTrophyAnimations.IDLE.bake(root);
        ModelPart whole = root.getChild("whole");
        return look -> {
            PLACES.keySet().forEach(place -> whole.getChild(place).visible = place.equals(look.place));
            idle.apply(ThingRenderer.age(look), 1);
        };
    }

    static float scale(BeastEntity beast) {
        return PLACES.getOrDefault(beast.beastType().id().getPath(), 1F) / Math.max(beast.getBbWidth(), beast.getBbHeight());
    }

    /** In a block whose corner is at 0. */
    void draw(Trophy trophy, float age, float yRot, int light, PoseStack poses, SubmitNodeCollector collector) {
        Look look = new Look();
        look.place = trophy.beast().getPath();
        look.ageInTicks = age;
        poses.pushPose();
        poses.translate(0.5F, 0, 0.5F);
        poses.rotateDegrees(Axis.YP, -yRot);
        trophy.win().ifPresent(win -> write(win, light, poses, collector));
        poses.rotateDegrees(Axis.YP, 180);
        poses.scale(-SCALE, -SCALE, SCALE);
        poses.translate(0, -1.501F, 0);
        collector.submitModel(model, look, poses, SKIN, light, OverlayTexture.NO_OVERLAY, 0);
        collector.order(1).submitModel(model, look, poses, RenderTypes.eyes(GLOW), light, OverlayTexture.NO_OVERLAY, 0);
        poses.popPose();
    }

    /** Who won it, and under that the day. */
    private static void write(Trophy.Win win, int light, PoseStack poses, SubmitNodeCollector collector) {
        Font font = Minecraft.getInstance().font;
        List<Component> lines = List.of(Component.literal(win.player()), Component.translatable("spellbeasts.trophy.day", win.day()));
        for (int i = 0; i < lines.size(); i++) {
            int width = font.width(lines.get(i));
            float size = Math.min(LETTERS, PLAQUE_WIDTH / width);
            poses.pushPose();
            poses.translate(0, PLAQUE_MIDDLE + (i == 0 ? 0.055F : -0.055F), PLAQUE_FRONT);
            poses.scale(size, -size, size);
            collector.submitText(poses, -width / 2F, -font.lineHeight / 2F, lines.get(i).getVisualOrderText(), false,
                    Font.DisplayMode.POLYGON_OFFSET, light, GOLD, 0, 0);
            poses.popPose();
        }
    }
}
