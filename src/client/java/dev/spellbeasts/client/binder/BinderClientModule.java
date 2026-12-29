package dev.spellbeasts.client.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.binder.Catcher;
import dev.spellbeasts.binder.Guard;
import dev.spellbeasts.binder.Scribe;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Binders. */
public final class BinderClientModule {
    static final ModelLayerLocation BINDER = new ModelLayerLocation(Spellbeasts.id("binder"), "main");
    static final ModelLayerLocation KEYMASTER = new ModelLayerLocation(Spellbeasts.id("keymaster"), "main");
    private static final ModelLayerLocation INK_SHOT = new ModelLayerLocation(Spellbeasts.id("ink_shot"), "main");
    static final ModelLayerLocation FLYING_KEY = new ModelLayerLocation(Spellbeasts.id("flying_key"), "main");

    private static final BeastAnimations CATCHER = new BeastAnimations(
            BinderAnimations.IDLE,
            new Gait(BinderAnimations.WALK, 11, 0.58F),
            new Gait(BinderAnimations.RUN, 13, 0.42F),
            BinderAnimations.OPEN,
            BinderAnimations.DEATH,
            Map.of("slap", BinderAnimations.SLAP, "chain_throw", BinderAnimations.CHAIN_THROW));
    private static final BeastAnimations GUARD = new BeastAnimations(
            BinderAnimations.GUARD_IDLE,
            new Gait(BinderAnimations.GUARD_WALK, 11, 0.6F),
            null,
            BinderAnimations.OPEN,
            BinderAnimations.DEATH,
            Map.of("shove", BinderAnimations.SHOVE, "smash", BinderAnimations.SMASH));
    private static final BeastAnimations SCRIBE = new BeastAnimations(
            BinderAnimations.SCRIBE_IDLE,
            new Gait(BinderAnimations.SCRIBE_WALK, 8, 0.58F),
            null,
            BinderAnimations.OPEN,
            BinderAnimations.DEATH,
            Map.of("ink_shot", BinderAnimations.INK_SHOT, "blot", BinderAnimations.BLOT, "burn", BinderAnimations.BURN));

    public static void register() {
        ModelLayerRegistry.registerModelLayer(BINDER, BinderShape::createLayer);
        ModelLayerRegistry.registerModelLayer(KEYMASTER, KeymasterShape::createLayer);
        ModelLayerRegistry.registerModelLayer(INK_SHOT, InkShotShape::createLayer);
        ModelLayerRegistry.registerModelLayer(FLYING_KEY, FlyingKeyShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BinderModule.CATCHER,
                context -> new BinderRenderer<>(context, "catcher", Catcher.ATTACKS, CATCHER));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BinderModule.GUARD,
                context -> new BinderRenderer<>(context, "guard", Guard.ATTACKS, GUARD));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BinderModule.SCRIBE,
                context -> new BinderRenderer<>(context, "scribe", Scribe.ATTACKS, SCRIBE));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BinderModule.INK_SHOT,
                context -> new ShotRenderer<>(context, INK_SHOT, InkShotAnimations.IDLE));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BinderModule.KEYMASTER, KeymasterRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BinderModule.KEY_SHOT,
                context -> new ShotRenderer<>(context, FLYING_KEY, FlyingKeyAnimations.IDLE));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BinderModule.CHAIN_HOOK, ChainHookRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BinderModule.KEY_TRAP, KeyTrapRenderer::new);
        ChainsHud.register();
    }

    private BinderClientModule() {
    }
}
