package beasts;

import java.util.List;
import kit.Creature;
import kit.Tex;

/** The bone that a Bone Vulture has let fall. */
public final class GreatBone implements Creature {
    @Override public String id() { return "great_bone"; }

    @Override public List<Look> looks() {
        return List.of(new Look("usual", "great_bone", null, 1));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        BoneVulture.bone(t);
    }
}
