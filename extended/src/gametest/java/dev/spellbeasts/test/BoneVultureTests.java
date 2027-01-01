package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.bonevulture.BoneVulture;
import dev.spellbeasts.beast.bonevulture.BoneVultureModule;
import dev.spellbeasts.beast.bonevulture.GreatBone;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;

import static dev.spellbeasts.test.Arena.CENTRE;

/** The Bone Vulture's fight and its curse, as {@code docs/FIGHTS.md} describes them. */
public final class BoneVultureTests {
    private static final Attack SWOOP = Arena.attack(BoneVultureModule.TYPE, "swoop");
    private static final Attack DROP = Arena.attack(BoneVultureModule.TYPE, "drop");
    private static final Attack BONES = Arena.attack(BoneVultureModule.TYPE, "bones");
    private static final Attack PECK = Arena.attack(BoneVultureModule.TYPE, "peck");

    /** The swoop throws people up, and leaves them with brittle bones. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80, skyAccess = true)
    public void swoopThrowsUpAndCurses(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        BoneVulture vulture = Arena.hunter(helper, BoneVultureModule.TYPE, player, CENTRE.add(0, 4, -6));
        Poses.attack(vulture, SWOOP);
        double[] fastest = new double[1];
        helper.onEachTick(() -> fastest[0] = Math.max(fastest[0], player.getDeltaMovement().y));
        helper.runAfterDelay(SWOOP.windUp() + SWOOP.active() + 21, () -> {
            Fixtures.assertTook(helper, player, BoneVultureModule.TYPE, 7, "health after the swoop");
            helper.assertTrue(fastest[0] > 0.75, "It should throw high: " + fastest[0]);
            helper.assertTrue(player.hasEffect(BoneVultureModule.CURSE.effect()), "It should leave its curse");
            helper.assertValueEqual(player.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER), 2.0, "falls");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** After a swoop it sits on the ground, where a sword reaches it. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80, skyAccess = true)
    public void landsAfterASwoop(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        BoneVulture vulture = Arena.hunter(helper, BoneVultureModule.TYPE, player, CENTRE.add(0, 4, -6));
        Poses.attack(vulture, SWOOP);
        helper.runAfterDelay(SWOOP.windUp() - 3, () -> Arena.stand(helper, player, CENTRE.add(3.5, 0, 0)));
        helper.runAfterDelay(SWOOP.windUp() + SWOOP.active() + 15, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health of the one who stepped aside");
            helper.assertTrue(vulture.onGround(), "It should have landed, and is at " + helper.relativeVec(vulture.position()));
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** The bone hurts where it lands. Whoever takes it brings the vulture down. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 160, skyAccess = true)
    public void comesDownForItsBone(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        BoneVulture vulture = Arena.hunter(helper, BoneVultureModule.TYPE, player, CENTRE.add(0, 5, -2));
        Poses.attack(vulture, DROP);
        helper.runAfterDelay(DROP.windUp() - 2, () -> Arena.stand(helper, player, CENTRE.add(4, 0, 0)));
        helper.runAfterDelay(DROP.windUp() + 34, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health of the one who stepped aside");
            helper.assertFalse(Fixtures.trickWorked(vulture), "Nobody has taken the bone yet");
            List<GreatBone> bones = helper.getLevel().getEntitiesOfClass(GreatBone.class, helper.getBounds());
            helper.assertValueEqual(bones.size(), 1, "bones on the ground");
            vulture.setHealth(vulture.getMaxHealth());
            player.snapTo(bones.getFirst().position());
        });
        helper.runAfterDelay(DROP.windUp() + 34 + 50, () -> {
            helper.assertTrue(Fixtures.trickWorked(vulture), "It should come down for its bone");
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(GreatBone.class, helper.getBounds()).isEmpty(), "The bone is taken");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80, skyAccess = true)
    public void boneHitsWhoStaysUnderIt(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        BoneVulture vulture = Arena.hunter(helper, BoneVultureModule.TYPE, player, CENTRE.add(0, 5, -2));
        Poses.attack(vulture, DROP);
        helper.runAfterDelay(DROP.windUp() + 20, () -> {
            Fixtures.assertTook(helper, player, BoneVultureModule.TYPE, 13, "health of the one who stayed");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Small bones rain where people stand. Nobody can take those. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 120, skyAccess = true)
    public void bonesRainOnWhoStandsStill(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        BoneVulture vulture = Arena.hunter(helper, BoneVultureModule.TYPE, player, CENTRE.add(0, 4, -6));
        Poses.attack(vulture, BONES);
        long start = helper.getTick();
        helper.onEachTick(() -> helper.assertTrue(player.getHealth() == 20 || helper.getTick() - start >= BONES.windUp() - 2, "It hit too soon"));
        helper.runAfterDelay(BONES.windUp() + BONES.active() + 4, () -> {
            Fixtures.assertTook(helper, player, BoneVultureModule.TYPE, 10, "health of the one who stayed");
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(GreatBone.class, helper.getBounds()).isEmpty(), "Small bones break");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void pecksFromTheGround(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        BoneVulture vulture = Arena.hunter(helper, BoneVultureModule.TYPE, player, CENTRE.add(0, 0, -2));
        Poses.attack(vulture, PECK);
        helper.runAfterDelay(PECK.length() - 1, () -> {
            Fixtures.assertTook(helper, player, BoneVultureModule.TYPE, 9, "health after the peck");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE)
    public void leavesBones(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Arena.checkDrops(helper, player, BoneVultureModule.TYPE, Items.BONE, 3);
        Fixtures.leave(player);
        helper.succeed();
    }
}
