package dev.spellbeasts.beast.goldwing;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** One feather of a Goldwing's fan, or one of the blades that a rare one wears between its feathers. Flies straight, and is gone after 16 blocks. */
public final class GoldFeather extends ThrowableItemProjectile {
    static final double SPEED = 0.8;
    private static final Identifier FEATHER = Spellbeasts.id("gold_feather");
    private static final Identifier BLADE = Spellbeasts.id("hoard_blade");
    private static final int STEEL = 0xCDD4D8;

    /** What it was thrown with. The server only needs it, and it is never saved. */
    private Attack attack = Goldwing.FEATHERS;

    GoldFeather(EntityType<? extends GoldFeather> type, Level level) {
        super(type, level);
    }

    GoldFeather(Level level, Goldwing thrower, Attack attack, Vec3 from, Vec3 way, boolean isBlade) {
        super(GoldwingModule.FEATHER, from.x, from.y, from.z, level, look(isBlade ? BLADE : FEATHER));
        setOwner(thrower);
        this.attack = attack;
        setDeltaMovement(way.scale(SPEED));
    }

    /** A vanilla feather that looks like something else, so it needs no item of its own. */
    private static ItemStack look(Identifier model) {
        ItemStack feather = new ItemStack(Items.FEATHER);
        feather.set(DataComponents.ITEM_MODEL, model);
        return feather;
    }

    @Override
    protected Item getDefaultItem() {
        return Items.FEATHER;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            // A thin line, golden or grey, shows where the gaps are.
            int color = BLADE.equals(getItem().get(DataComponents.ITEM_MODEL)) ? STEEL : GoldwingModule.GOLD;
            level().addParticle(new DustParticleOptions(color, 0.6F), getX(), getY(0.5), getZ(), 0, 0, 0);
        } else if (tickCount > Goldwing.FEATHERS.reach() / SPEED) {
            discard();
        }
    }

    @Override
    protected double getDefaultGravity() {
        return 0;
    }

    @Override
    protected float getAirDrag() {
        return 1;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return entity != getOwner() && super.canHitEntity(entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (getOwner() instanceof Goldwing thrower && hit.getEntity() instanceof LivingEntity victim) {
            thrower.featherHit(this, attack, victim);
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!level().isClientSide()) {
            discard();
        }
    }
}
