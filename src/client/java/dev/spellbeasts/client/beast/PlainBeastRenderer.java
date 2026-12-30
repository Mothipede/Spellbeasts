package dev.spellbeasts.client.beast;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Fighter;
import java.util.List;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.Identifier;

/** Draws one that has nothing to show beyond what is in {@link BeastRenderState}. */
public class PlainBeastRenderer<T extends Fighter> extends BeastRenderer<T, BeastRenderState> {
    public PlainBeastRenderer(EntityRendererProvider.Context context, BeastType<?> type, BeastModel<BeastRenderState> model, float shadow) {
        super(context, type, model, shadow);
    }

    /** For those that aren't beasts. */
    public PlainBeastRenderer(EntityRendererProvider.Context context, Identifier id, List<Attack> attacks,
                              BeastModel<BeastRenderState> model, float shadow) {
        super(context, id, attacks, model, shadow);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }
}
