package dev.spellbeasts.beast.lureangler;

import dev.spellbeasts.test.Fixtures;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.AABB;

/** How many anglers a lake gets. That they come to the black lakes at all is tested with the other beasts of the Bookwild. */
public final class AnglerLakeTests {
    @GameTest
    public void largerLakesHoldMoreGroups(GameTestHelper helper) {
        int last = 0;
        for (int measured = 0; measured <= 81; measured++) {
            int groups = AnglerLake.groupsFor(measured);
            helper.assertTrue(groups >= 1 && groups <= 3 && groups >= last, groups + " groups for a lake of size " + measured);
            last = groups;
        }
        helper.assertValueEqual(last, 3, "groups in the largest lake");
        helper.succeed();
    }

    /** One that appears brings the others: three to six in all. */
    @GameTest
    public void comesInAGroup(GameTestHelper helper) {
        Fixtures.floor(helper);
        for (int i = 0; i < 20; i++) {
            LureAngler first = helper.spawn(LureAnglerModule.TYPE.entity(), Fixtures.MIDDLE);
            AnglerLake.fill(helper.getLevel(), first);
            List<LureAngler> group = helper.getLevel().getEntitiesOfClass(LureAngler.class, new AABB(first.blockPosition()).inflate(5));
            helper.assertTrue(group.size() >= 3 && group.size() <= 6, "a group of " + group.size());
            helper.assertTrue(group.stream().allMatch(angler -> angler.beastLevel() == first.beastLevel()), "all should have the same level");
            group.forEach(LureAngler::discard);
        }
        helper.succeed();
    }
}
