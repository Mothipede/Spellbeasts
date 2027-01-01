package dev.spellbeasts.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.SpellBoss;
import dev.spellbeasts.boss.Show;
import dev.spellbeasts.client.ThingRenderer;
import dev.spellbeasts.client.beast.nineblades.NineBladesClientModule;
import dev.spellbeasts.client.beast.nineblades.OldBladeRenderer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.sprite.AtlasManager;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Draws the big things in the fights of the spell bosses out of the game's own blocks. The moths and eyes are in {@link MothShow}. */
final class ShowRenderer extends EntityRenderer<Show, ShowRenderer.State> {
    private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();
    /** A wave: how wide it is, how high its middle is, and how far up and down it finds the floor. */
    private static final float WAVE_WIDTH = 2.2F;
    private static final float WAVE_HEIGHT = 0.95F;
    private static final int STEPS = 2;
    /** Ticks in which something shoots up, and in which it sinks again. */
    private static final float UP_IN = 4;
    private static final float DOWN_IN = 10;
    private static final double LINK = 1.9;
    /** How high one layer of a flame is, and how much higher the next one begins, for a flame one block wide. */
    private static final float LAYER = 1.4F;
    private static final float LAYER_STEP = 0.45F;
    private static final RenderType FLAMES = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);
    private static final SpriteId SOUL_FIRE = Sheets.BLOCKS_MAPPER.defaultNamespaceApply("soul_fire_0");

    /** How much of the old blade in its model file sticks out, in blocks. The hilt stays in the ground. */
    private static final float BLADE = 13 / 16F;

    private final BlockModelResolver models;
    private final ThingRenderer.Model<State> bladeModel;

    ShowRenderer(EntityRendererProvider.Context context) {
        super(context);
        models = context.getBlockModelResolver();
        bladeModel = new ThingRenderer.Model<>(context.bakeLayer(NineBladesClientModule.BLADE_LAYER), root -> state -> { });
    }

    /** One block of it: its middle, and how it is turned, in degrees. */
    private record Piece(BlockModelRenderState block, Vec3 at, float yaw, float pitch, float roll, float width, float height, boolean glows) {
    }

    /** A flame that stands here, always seen from its broad side, as on whoever burns. */
    private record Flame(Vec3 at, float width, float height, boolean isSoul) {
    }

    /** One of them in one frame. */
    static final class State extends EntityRenderState {
        private final List<Piece> pieces = new ArrayList<>();
        private final List<Flame> flames = new ArrayList<>();
        private final Map<BlockState, BlockModelRenderState> blocks = new HashMap<>();
        MothShow.@Nullable Look moths;
        private @Nullable EntityRenderState echo;
        /** How large the blade is, or 0 for none, how far it is out of the ground, and how it leans. */
        private float blade;
        private float bladeOut;
        private float bladeYaw;
        private float bladeLean;
        private boolean isGolden;
        private Vec3 echoAt = Vec3.ZERO;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(Show show, float partialTicks) {
        return super.getBoundingBoxForCulling(show, partialTicks).inflate(show.size() + 2 + new Vec3(show.from()).length());
    }

    @Override
    public void extractRenderState(Show show, State state, float partialTicks) {
        super.extractRenderState(show, state, partialTicks);
        state.pieces.clear();
        state.flames.clear();
        state.blocks.clear();
        state.moths = null;
        state.echo = null;
        state.blade = 0;
        float age = state.ageInTicks;
        switch (show.kind()) {
            case WAVE -> wave(show, state, age);
            case SPIKE -> spike(show, state, age);
            case BLADE -> blade(show, state, age);
            case FALL -> fall(show, state, age);
            case HOVER -> hover(show, state, age);
            case CHAIN -> chain(show, state, age);
            case TWISTER -> {
                twister(show, state, age);
                state.moths = MothShow.look(show, age);
            }
            case ECHO -> echo(show, state, partialTicks);
            case SLASH, SWARM, EYE, BEAM -> state.moths = MothShow.look(show, age);
        }
    }

    /** From 0 to 1, always the same for the same numbers. */
    static float chance(int seed, int index) {
        return (Mth.murmurHash3Mixer(seed * 131 + index) & 0xFFFF) / 65535F;
    }

    private void add(State state, BlockState block, Vec3 at, float yaw, float pitch, float roll, float width, float height) {
        if (block.getBlock() instanceof BaseFireBlock) {
            state.flames.add(new Flame(at.subtract(0, height / 2, 0), width, height, block.is(Blocks.SOUL_FIRE)));
            return;
        }
        BlockModelRenderState model = state.blocks.computeIfAbsent(block, key -> {
            BlockModelRenderState made = new BlockModelRenderState();
            models.update(made, key, CONTEXT);
            return made;
        });
        state.pieces.add(new Piece(model, at, yaw, pitch, roll, width, height, block.getLightEmission() > 0 || block.getBlock() instanceof ChainBlock));
    }

    private void wave(Show show, State state, float age) {
        float far = show.size() * age / show.life();
        // It runs out at the end instead of stopping there.
        float strength = Math.min(1, 2.5F * (1 - age / (show.life() + 1)) + 0.25F);
        boolean isFire = show.block().getBlock() instanceof BaseFireBlock;
        int cells = Mth.ceil(show.size()) + 1;
        BlockPos middle = show.blockPosition();
        for (BlockPos cell : BlockPos.betweenClosed(middle.offset(-cells, 0, -cells), middle.offset(cells, 0, cells))) {
            Vec3 to = Vec3.atBottomCenterOf(cell).subtract(show.position()).multiply(1, 0, 1);
            double behind = far - to.length();
            if (behind < -WAVE_WIDTH / 2 || behind > WAVE_WIDTH / 2 || to.length() > show.size() + 0.5
                    || show.wide() < 180 && Math.abs(Mth.wrapDegrees((float) Math.toDegrees(Mth.atan2(-to.x, to.z)) - show.getYRot())) > show.wide()) {
                continue;
            }
            BlockPos floor = floor(show.level(), cell);
            if (floor == null) {
                continue;
            }
            float up = strength * Mth.cos((float) (behind / WAVE_WIDTH * Math.PI)) * (0.8F + 0.4F * chance(cell.getX(), cell.getZ()));
            Vec3 on = Vec3.atBottomCenterOf(floor.above()).subtract(show.position());
            if (isFire) {
                add(state, show.block(), on.add(0, up * 0.9, 0), 0, 0, 0, 1, 1.8F * up);
            } else {
                add(state, show.level().getBlockState(floor), on.add(0, up * WAVE_HEIGHT - 0.5, 0), 0, 0, 0, 0.99F, 0.99F);
            }
        }
    }

    /** The block of the floor in this column, or null if there is none near. */
    private static @Nullable BlockPos floor(Level level, BlockPos cell) {
        for (int down = -STEPS + 1; down <= STEPS + 1; down++) {
            BlockPos pos = cell.below(down);
            if (level.getBlockState(pos).isCollisionShapeFullBlock(level, pos)) {
                return level.getBlockState(pos.above()).isCollisionShapeFullBlock(level, pos.above()) ? null : pos;
            }
        }
        return null;
    }

    /** How far something is out of the ground: it shoots up a little too far, and sinks in the end. */
    private static float risen(float age, int life) {
        float up = Math.min(1, age / UP_IN);
        float over = 1 + 0.25F * Mth.sin(up * Mth.PI) * up;
        return Math.min(up * (2 - up) * over, Math.clamp((life - age) / DOWN_IN, 0, 1));
    }

    private void spike(Show show, State state, float age) {
        float risen = risen(age, show.life());
        if (show.block().getBlock() instanceof BaseFireBlock) {
            float flickers = 1 + 0.12F * Mth.sin(age * 1.3F + show.getId());
            float height = 1.2F * show.size() * risen * flickers;
            add(state, show.block(), new Vec3(0, height / 2, 0), 0, 0, 0, Math.min(3, 1.1F + 0.2F * show.size()), height);
            return;
        }
        Vec3 up = Vec3.directionFromRotation(show.wide() - 90, show.getYRot());
        // Narrower towards the top, each piece turned a little, and all of it sunk by what isn't out yet.
        int pieces = Math.max(1, Mth.ceil(show.size()));
        float height = show.size() / pieces;
        for (int i = 0; i < pieces; i++) {
            float width = show.thickness() * (0.95F - 0.4F * i / pieces) * Math.min(1.25F, 0.75F + show.size() * 0.1F);
            Vec3 at = up.scale((i + 0.5) * height - (1 - risen) * (show.size() + 0.3));
            add(state, show.block(), at, show.getYRot() + (chance(show.getId(), i) - 0.5F) * 24, show.wide(), 0, width, height * 1.03F);
        }
    }

    private static void blade(Show show, State state, float age) {
        state.blade = show.size();
        state.bladeOut = risen(age, show.life());
        state.bladeYaw = show.getYRot();
        state.bladeLean = show.wide();
        state.isGolden = show.owner() instanceof SpellBoss boss && boss.isRare();
    }

    private void drawBlade(State state, PoseStack pose, SubmitNodeCollector collector) {
        float scale = state.blade / BLADE;
        pose.pushPose();
        pose.rotateDegrees(Axis.YP, -state.bladeYaw);
        pose.rotateDegrees(Axis.XP, state.bladeLean);
        pose.translate(0, state.blade * (state.bladeOut - 1), 0);
        // Point up, the other way round than any other model.
        pose.scale(-scale, scale, -scale);
        pose.translate(0, BLADE - 1.501F, 0);
        collector.submitModel(bladeModel, state, pose, state.isGolden ? OldBladeRenderer.GOLD : OldBladeRenderer.TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
    }

    /** A lump of a few blocks grown together. Fire trails behind one that burns. */
    private void lump(Show show, State state, Vec3 at, float turned) {
        float size = show.size();
        add(state, show.block(), at, turned * 0.7F, turned, 0, size, size);
        add(state, show.block(), at, turned * 0.7F + 40, turned + 35, 20, size * 0.8F, size * 0.8F);
    }

    private void fall(Show show, State state, float age) {
        float done = Math.min(1, age / show.life());
        Vec3 from = new Vec3(show.from());
        Vec3 way = from.scale(-1);
        // Slow at first, and then all at once.
        lump(show, state, bow(from, done), age * 14);
        if (show.block().getLightEmission() > 0) {
            for (int i = 1; i <= 8; i++) {
                float before = Math.max(0, done - 0.02F * i);
                float width = show.size() * (1.15F - 0.11F * i);
                Vec3 at = bow(from, before).subtract(way.normalize().scale(0.12 * i));
                add(state, Blocks.FIRE.defaultBlockState(), at, show.getId() * 37F + 30 * i, 0, 0, width, width * 1.4F);
            }
        }
    }

    private static Vec3 bow(Vec3 from, float done) {
        double left = 1 - done * done;
        return new Vec3(from.x * (1 - done), from.y * left, from.z * (1 - done));
    }

    private void hover(Show show, State state, float age) {
        float up = Math.min(1, age / 14);
        up = up * up * (3 - 2 * up);
        double bob = 0.12 * Mth.sin(age * 0.2F + show.getId());
        lump(show, state, new Vec3(show.from()).scale(1 - up).add(0, bob * up, 0), age * 3 + show.getId() * 50);
    }

    private void chain(Show show, State state, float age) {
        Vec3 way = Vec3.directionFromRotation(0, show.chainYaw(age));
        float out = Math.min(1, age / 4) * Math.clamp((show.life() - age) / 3, 0.2F, 1);
        float yaw = show.chainYaw(age);
        BlockState links = Blocks.COPPER_CHAIN.weathering().unaffected().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        double length = show.size() * out;
        // From its collar down to the floor, sagging behind the whirl.
        for (double at = 0.6; at < length - 0.4; at += LINK) {
            double done = at / length;
            float lags = (float) (18 * done * (1 - done));
            Vec3 place = Vec3.directionFromRotation(0, yaw - lags).scale(at).add(0, Mth.lerp(Math.sqrt(done), 1.3, 0.45), 0);
            add(state, links, place, yaw - lags, (float) (14 * (1 - done)), (int) (at / LINK) % 2 * 90, 2, 2);
        }
        add(state, show.block(), way.scale(length).add(0, 0.55, 0), yaw, age * 40, 0, 1.15F, 1.15F);
        // Fire streams from the ball, lower and lower.
        for (int i = 0; i < 7; i++) {
            Vec3 behind = Vec3.directionFromRotation(0, yaw - 11 * i).scale(length);
            float height = 2.1F - 0.24F * i;
            add(state, Blocks.FIRE.defaultBlockState(), behind.add(0, 0.4 + height / 2, 0), 0, 0, 0, 1.3F - 0.1F * i, height);
        }
    }

    /** Rings of small pieces, wider and slower towards the top. */
    private void twister(Show show, State state, float age) {
        float grown = Math.min(1, age / 6) * Math.clamp((show.life() - age) / 6, 0, 1);
        Vec3 middle = show.way().scale(show.size() * Math.min(1, age / show.life()));
        for (int ring = 0; ring < 9; ring++) {
            float width = show.wide() * (0.25F + 0.1F * ring) * grown;
            int around = 4 + ring;
            double sway = 0.25 * Mth.sin(age * 0.3F + ring * 0.7F) * ring / 9;
            for (int i = 0; i < around; i++) {
                float angle = i * Mth.TWO_PI / around + age * (0.75F - 0.045F * ring) + ring;
                float size = 0.16F + 0.16F * chance(show.getId() + ring, i);
                Vec3 at = middle.add(Mth.cos(angle) * width + sway, 0.2 + ring * 0.42 * grown, Mth.sin(angle) * width);
                add(state, show.block(), at, angle * Mth.RAD_TO_DEG, 25, age * 11 + 40 * i, size, size);
            }
        }
    }

    /** The owner once more, in the middle of the attack it is in. */
    private void echo(Show show, State state, float partialTicks) {
        BeastEntity likeness = show.likeness();
        if (likeness == null) {
            return;
        }
        state.echo = Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(likeness, partialTicks);
        state.echo.lightCoords = state.lightCoords;
        state.echo.nameTag = null;
        state.echoAt = show.way().scale(show.size() * Math.min(1, state.ageInTicks / show.life()));
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (Piece piece : state.pieces) {
            pose.pushPose();
            pose.translate(piece.at.x, piece.at.y, piece.at.z);
            pose.rotateDegrees(Axis.YP, -piece.yaw);
            pose.rotateDegrees(Axis.XP, piece.pitch);
            pose.rotateDegrees(Axis.ZP, piece.roll);
            pose.scale(piece.width, piece.height, piece.width);
            pose.translate(-0.5F, -0.5F, -0.5F);
            piece.block.submit(pose, collector, piece.glows ? LightCoordsUtil.FULL_BRIGHT : state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            pose.popPose();
        }
        if (!state.flames.isEmpty()) {
            Vec3 right = Vec3.directionFromRotation(0, camera.yRot + 90);
            collector.submitCustomGeometry(pose, FLAMES, (last, buffer) -> state.flames.forEach(flame -> draw(flame, right, last, buffer)));
        }
        if (state.blade > 0) {
            drawBlade(state, pose, collector);
        }
        if (state.moths != null) {
            MothShow.draw(state.moths, state.lightCoords, pose, collector);
        }
        if (state.echo != null) {
            Minecraft.getInstance().getEntityRenderDispatcher().submit(state.echo, camera, state.echoAt.x, state.echoAt.y, state.echoAt.z, pose, collector);
        }
        super.submit(state, pose, collector, camera);
    }

    /** In layers, each smaller and nearer than the one below it. */
    private static void draw(Flame flame, Vec3 right, PoseStack.Pose pose, VertexConsumer buffer) {
        if (flame.height <= 0.02F) {
            return;
        }
        int layers = Math.max(1, Math.round((flame.height / flame.width - LAYER) / LAYER_STEP) + 1);
        float unit = flame.height / (LAYER + LAYER_STEP * (layers - 1));
        Vec3 nearer = right.yRot(-Mth.HALF_PI).scale(0.04);
        AtlasManager sprites = Minecraft.getInstance().getAtlasManager();
        for (int i = 0; i < layers; i++) {
            TextureAtlasSprite sprite = sprites.get(flame.isSoul ? SOUL_FIRE : i % 2 == 0 ? ModelBakery.FIRE_0 : ModelBakery.FIRE_1);
            Vec3 half = right.scale(flame.width * 0.7 * (1 - 0.6 * i / layers));
            // Every other pair looks the other way.
            boolean isTurned = i / 2 % 2 == 1;
            float left = isTurned ? sprite.getU1() : sprite.getU0();
            float far = isTurned ? sprite.getU0() : sprite.getU1();
            Vec3 low = flame.at.add(nearer.scale(i)).add(0, unit * LAYER_STEP * i, 0);
            Vec3 high = low.add(0, unit * LAYER, 0);
            vertex(low.subtract(half), left, sprite.getV1(), pose, buffer);
            vertex(low.add(half), far, sprite.getV1(), pose, buffer);
            vertex(high.add(half), far, sprite.getV0(), pose, buffer);
            vertex(high.subtract(half), left, sprite.getV0(), pose, buffer);
        }
    }

    private static void vertex(Vec3 at, float u, float v, PoseStack.Pose pose, VertexConsumer buffer) {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }
}
