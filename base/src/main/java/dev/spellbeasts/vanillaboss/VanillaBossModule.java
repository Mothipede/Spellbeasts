package dev.spellbeasts.vanillaboss;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;

/** Makes the Ender Dragon and the Wither tougher and gives them new attacks. Each has its own setting. */
public final class VanillaBossModule {
    private static final Identifier HEALTH = Spellbeasts.id("stronger_boss");
    /** 400 instead of 200. */
    private static final double DRAGON_HEALTH = 1;
    /** 450 instead of 300. */
    private static final double WITHER_HEALTH = 0.5;

    private static final AttachmentType<DragonAttacks> DRAGON = AttachmentRegistry.create(Spellbeasts.id("dragon_attacks"));
    private static final AttachmentType<WitherAttacks> WITHER = AttachmentRegistry.create(Spellbeasts.id("wither_attacks"));
    /** In how many ticks a Wither may call skeletons again. Saved, or it would call them each time it is loaded. */
    static final AttachmentType<Integer> NEXT_CALL =
            AttachmentRegistry.createPersistent(Spellbeasts.id("wither_next_call"), Codec.INT);
    /** On a skeleton: the Wither that has called it. */
    static final AttachmentType<UUID> CALLED_BY =
            AttachmentRegistry.createPersistent(Spellbeasts.id("called_by_wither"), UUIDUtil.CODEC);

    public static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof EnderDragon dragon) {
                setHealth(dragon, DRAGON_HEALTH);
            } else if (entity instanceof WitherBoss wither) {
                setHealth(wither, WITHER_HEALTH);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof WitherBoss wither && VanillaBosses.isStronger(wither)) {
                BossRewards.wither(wither);
            }
        });
        BossRewards.register();
    }

    /** Raises its health when it is new or from an older version of the mod, or takes that back if the setting has been turned off since. */
    private static void setHealth(LivingEntity boss, double more) {
        AttributeInstance health = boss.getAttribute(Attributes.MAX_HEALTH);
        if (!VanillaBosses.isStronger(boss)) {
            health.removeModifier(HEALTH);
            boss.setHealth(boss.getHealth());
        } else if (!health.hasModifier(HEALTH) || health.getModifier(HEALTH).amount() != more) {
            float share = boss.getHealth() / boss.getMaxHealth();
            health.addOrReplacePermanentModifier(new AttributeModifier(HEALTH, more, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            boss.setHealth(share * boss.getMaxHealth());
        }
    }

    public static DragonAttacks attacks(EnderDragon dragon) {
        return dragon.getAttachedOrCreate(DRAGON, () -> new DragonAttacks(dragon));
    }

    public static WitherAttacks attacks(WitherBoss wither) {
        return wither.getAttachedOrCreate(WITHER, () -> new WitherAttacks(wither));
    }

    /** Every tick of a dragon on the server. */
    public static void tick(EnderDragon dragon, ServerLevel level) {
        if (VanillaBosses.isStronger(dragon)) {
            attacks(dragon).tick(level);
        }
    }

    /** Every tick of a Wither on the server. */
    public static void tick(WitherBoss wither, ServerLevel level) {
        if (VanillaBosses.isStronger(wither)) {
            attacks(wither).tick(level);
        }
    }

    /** The dragon has begun to fall apart. */
    public static void onDragonDeath(EnderDragon dragon) {
        if (VanillaBosses.isStronger(dragon)) {
            BossRewards.dragon(dragon);
        }
    }

    private VanillaBossModule() {
    }
}
