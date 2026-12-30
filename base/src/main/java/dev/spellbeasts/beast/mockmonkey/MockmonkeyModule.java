package dev.spellbeasts.beast.mockmonkey;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModEntities;
import dev.spellbeasts.util.ModSounds;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Mockmonkey: three mandrills that hunt together and copy the player, and fall when they do it at the wrong moment. */
public final class MockmonkeyModule {
    static final SoundEvent AMBIENT = beastSound("ambient");
    static final SoundEvent HURT = beastSound("hurt");
    static final SoundEvent DEATH = beastSound("death");
    /** The warning before an attack. */
    static final SoundEvent CHATTER = beastSound("chatter");
    /** Both fists on the ground, and a scream. */
    static final SoundEvent SCREAM = beastSound("scream");
    static final SoundEvent RUSTLE = beastSound("rustle");
    static final SoundEvent THROW = beastSound("throw");
    static final SoundEvent CRACK = beastSound("crack");
    /** Both fists come down, or claws go through the air. */
    static final SoundEvent SLAM = beastSound("slam");
    static final SoundEvent CLAWS = beastSound("claws");
    /** It has caught an arrow. */
    static final SoundEvent CATCH = beastSound("catch");
    /** The power at work: a thrown weapon, ghost shots, a second jump, a blow given back. */
    static final SoundEvent POWER = ModSounds.register("power.mockmonkey");

    public static final BeastType<Mockmonkey> TYPE = BeastType.builder("mockmonkey", Mockmonkey::new)
            .size(0.9F, 1).health(44).speed(5.5F)
            .sounds(AMBIENT, HURT, DEATH)
            .color(0xE8542A)
            .attacks(Mockmonkey.STONE, Mockmonkey.THREE, Mockmonkey.DROP, Mockmonkey.HOP, Mockmonkey.WOBBLE, Mockmonkey.SLIP,
                    Mockmonkey.JUMP, Mockmonkey.RAGE, Mockmonkey.CATCH, Mockmonkey.POUNCE, Mockmonkey.RAKE, Mockmonkey.SWING,
                    Mockmonkey.BARRAGE, Mockmonkey.SLAM, Mockmonkey.FRENZY)
            .rareAttacks(Mockmonkey.BARRAGE, Mockmonkey.SLAM, Mockmonkey.FRENZY).rareScale(1.4F)
            .spawns((level, pos, hunter) -> Perches.above(level, pos).size() >= Mockmonkey.TROOP)
            .bait(Items.MELON_SLICE)
            .gives(BeastGroup.JUNGLE, Enchantments.MULTISHOT)
            .power(new MockmonkeyPower())
            .register();

    // None of these is ever saved: they fly for a few seconds at most.

    public static final EntityType<MonkeyStone> STONE = ModEntities.fleeting("mockmonkey_stone", MonkeyStone::new, 0.3F, 0.3F, 6, 20);
    /** The client only follows it, so it needs to hear of every step. */
    public static final EntityType<ThrownWeapon> THROWN_WEAPON = ModEntities.fleeting("mockmonkey_thrown_weapon", ThrownWeapon::new, 0.5F, 0.5F, 6, 1);
    public static final EntityType<GhostShot> GHOST_SHOT = ModEntities.fleeting("mockmonkey_ghost_shot", GhostShot::new, 0.5F, 0.5F, 4, 20);

    private static SoundEvent beastSound(String name) {
        return ModSounds.register("beast.mockmonkey." + name);
    }

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(ThrowPayload.TYPE, ThrowPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ThrowPayload.TYPE, (payload, context) -> ThrownWeapon.throwFor(context.player()));
    }

    private MockmonkeyModule() {
    }
}
