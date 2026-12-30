package dev.spellbeasts.client.beast.webspider;

import dev.spellbeasts.beast.webspider.WebSpider;
import dev.spellbeasts.beast.webspider.WebSpiderModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts the Shroudspinner's shape, animations and textures together, lights up its mark and hatches its eggs. */
final class WebSpiderRenderer extends BeastRenderer<WebSpider, WebSpiderRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            WebSpiderAnimations.IDLE,
            new Gait(WebSpiderAnimations.WALK, 14, 0.55F),
            null,
            WebSpiderAnimations.OPEN,
            WebSpiderAnimations.DEATH,
            Map.of("bite", WebSpiderAnimations.BITE, "pounce", WebSpiderAnimations.POUNCE, "snare", WebSpiderAnimations.SNARE,
                    "web", WebSpiderAnimations.WEB, "flurry", WebSpiderAnimations.FLURRY, "net", WebSpiderAnimations.NET,
                    "brood", WebSpiderAnimations.BROOD));

    WebSpiderRenderer(EntityRendererProvider.Context context) {
        super(context, WebSpiderModule.TYPE,
                new Model(context.bakeLayer(WebSpiderClientModule.LAYER)), 1);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(WebSpider spider, State state, float partialTicks) {
        super.extractRenderState(spider, state, partialTicks);
        state.isSpinning = spider.isSpinning();
        // While it hatches, the animation breaks the eggs.
        state.hasEggs = spider.hasEggs() || state.attack != null && state.attack.equals("brood");
    }

    @Override
    protected String glowEnding(State state) {
        return state.isSpinning ? "_silk" : "";
    }

    /** Adds what it does with its silk. */
    static final class State extends BeastRenderState {
        private boolean isSpinning;
        private boolean hasEggs;
    }

    /** Leaves out the eggs of a rare one after they have hatched. */
    private static final class Model extends BeastModel<State> {
        private final ModelPart eggs;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            eggs = root.createPartLookup().apply("rare_5");
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            eggs.visible = state.isRare && state.hasEggs;
        }
    }
}
