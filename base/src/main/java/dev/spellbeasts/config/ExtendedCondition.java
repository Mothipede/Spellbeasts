package dev.spellbeasts.config;

import com.mojang.serialization.MapCodec;
import dev.spellbeasts.Spellbeasts;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.minecraft.core.HolderGetter;

/** {@code {"condition": "spellbeasts:extended"}} in a data file: it only counts with the parts for the add-on. */
public record ExtendedCondition() implements ResourceCondition {
    private static final ResourceConditionType<ExtendedCondition> TYPE =
            ResourceConditionType.create(Spellbeasts.id("extended"), MapCodec.unit(new ExtendedCondition()));

    public static void register() {
        ResourceConditions.register(TYPE);
    }

    @Override
    public ResourceConditionType<?> getType() {
        return TYPE;
    }

    @Override
    public boolean test(HolderGetter.Provider registries) {
        return SpellbeastsConfig.isExtended();
    }
}
