package dev.spellbeasts.client.beast.webspider;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.Spellbeasts;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** The pieces of silk that the thread and the webs are drawn from. */
final class Silk {
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/spider_silk/spider_silk.png");
    /** It is never darker than this, or nobody would see it in a cave. */
    private static final int LEAST_LIGHT = 9;
    /** The piece of thread on the model is 8 pixels long. */
    private static final float STRAND = 0.5F;

    private final ModelPart strand;
    private final ModelPart knot;
    private final ModelPart web;

    Silk(EntityRendererProvider.Context context) {
        ModelPart root = context.bakeLayer(WebSpiderClientModule.SILK_LAYER);
        strand = piece(root, "strand");
        knot = piece(root, "knot");
        web = piece(root, "web");
    }

    /** One piece of the model, moved to the origin. */
    private static ModelPart piece(ModelPart root, String name) {
        ModelPart part = root.createPartLookup().apply(name);
        part.setPos(0, 0, 0);
        return part;
    }

    void submitKnot(PoseStack pose, SubmitNodeCollector collector, int light) {
        submit(knot, pose, collector, light);
    }

    /** Flat on the ground. */
    void submitWeb(PoseStack pose, SubmitNodeCollector collector, int light) {
        pose.pushPose();
        // Up is down in a model.
        pose.scale(1, -1, -1);
        submit(web, pose, collector, light);
        pose.popPose();
    }

    /** A thread from one place to another, both as seen from where the pose stands. */
    void submitThread(Vec3 from, Vec3 to, PoseStack pose, SubmitNodeCollector collector, int light) {
        Vec3 way = to.subtract(from);
        double length = way.length();
        if (length < 0.05) {
            return;
        }
        pose.pushPose();
        pose.translate((float) from.x, (float) from.y, (float) from.z);
        Vec3 ahead = way.scale(1 / length);
        // The piece stands upright in the model, which is minus Y there.
        pose.rotate(new Quaternionf().rotationTo(0, -1, 0, (float) ahead.x, (float) ahead.y, (float) ahead.z));
        // Whole pieces, stretched a little so that the last one ends in the right place. Thinner than on the model.
        int pieces = Math.max(1, (int) Math.round(length / STRAND));
        pose.scale(0.6F, (float) length / (pieces * STRAND), 0.6F);
        for (int i = 0; i < pieces; i++) {
            submit(strand, pose, collector, light);
            pose.translate(0, -STRAND, 0);
        }
        pose.popPose();
    }

    private static void submit(ModelPart piece, PoseStack pose, SubmitNodeCollector collector, int light) {
        int lit = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(light), LEAST_LIGHT), LightCoordsUtil.sky(light));
        collector.submitModelPart(piece, pose, RenderTypes.entityCutout(TEXTURE), lit, OverlayTexture.NO_OVERLAY, null);
    }
}
