package dev.spellbeasts.beast.clinger;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.power.Hit;
import dev.spellbeasts.power.PowerUse;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.ByLevel;
import dev.spellbeasts.util.Later;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/** Holds on to whatever the item touches: enemies, what is mined, and the item itself, see {@link Grip}. */
final class ClingerPower extends BeastPower {
    /** In percent. */
    private static final ByLevel SLOW = new ByLevel(10, 14, 18, 22, 28, 34, 42);
    private static final int SLOW_FOR = 40;
    private static final ByLevel ARMOUR = new ByLevel(1, 1, 1.5F, 1.5F, 2, 2.5F, 3);

    private static final Identifier SLOWED = Spellbeasts.id("clinger_slow");
    /** On a slowed creature: when it gets its speed back. */
    private static final AttachmentType<Long> SLOWED_UNTIL = AttachmentRegistry.create(Spellbeasts.id("clinger_slowed_until"));

    @Override
    public void onHit(PowerUse use, Hit hit) {
        hit.afterwards(() -> slow(use, hit.target()));
    }

    @Override
    public void onProjectileHit(PowerUse use, Hit hit) {
        hit.afterwards(() -> slow(use, hit.target()));
    }

    @Override
    public void onGuard(PowerUse use, LivingEntity creature) {
        slow(use, creature);
    }

    /** Not the vanilla effect, whose steps of 15 % are too coarse for the levels. Neither part of this is saved. */
    private static void slow(PowerUse use, LivingEntity target) {
        AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null || !target.isAlive() || !Targets.canControl(target)) {
            return;
        }
        long until = use.world().getGameTime() + SLOW_FOR;
        target.setAttached(SLOWED_UNTIL, until);
        speed.addOrUpdateTransientModifier(new AttributeModifier(SLOWED, -use.at(SLOW) / 100,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        Later.run(SLOW_FOR, () -> {
            // Another hit since then has its own end.
            if (target.getAttachedOrElse(SLOWED_UNTIL, until) == until) {
                speed.removeModifier(SLOWED);
                target.removeAttached(SLOWED_UNTIL);
            }
        });
        use.world().sendParticles(ParticleTypes.FALLING_HONEY, target.getX(), target.getY(0.5), target.getZ(), 8,
                target.getBbWidth() / 2, target.getBbHeight() / 4, target.getBbWidth() / 2, 0);
        use.world().playSound(null, target.blockPosition(), ClingerModule.GRIP, SoundSource.PLAYERS, 0.6F, 1);
    }

    @Override
    public void collectDrops(PowerUse use, List<ItemStack> drops) {
        boolean tookSome = false;
        for (ItemStack drop : drops) {
            tookSome |= use.player().getInventory().add(drop);
        }
        // What didn't fit still falls to the ground.
        drops.removeIf(ItemStack::isEmpty);
        if (tookSome) {
            use.world().playSound(null, use.player().blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F, 1.4F);
        }
    }

    @Override
    public void armourTick(PowerUse use) {
        use.modify(Attributes.ARMOR, use.at(ARMOUR), AttributeModifier.Operation.ADD_VALUE);
    }

    @Override
    public void wornTick(PowerUse use) {
        Grip.burn(use.player(), use.stack());
    }

    /** It repairs nothing, but it holds on to a worn out item as well, so fire must free that too. */
    @Override
    public boolean repairs() {
        return true;
    }

    @Override
    protected Object[] numbers(Family family, int level) {
        return switch (family) {
            case MELEE, RANGED, GUARD -> new Object[] {SLOW.text(level)};
            case ARMOUR -> new Object[] {ARMOUR.text(level)};
            case TOOLS -> new Object[0];
        };
    }
}
