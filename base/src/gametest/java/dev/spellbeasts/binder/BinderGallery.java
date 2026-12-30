package dev.spellbeasts.binder;

import dev.spellbeasts.test.Gallery;
import dev.spellbeasts.test.Gallery.Exhibit;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.Direction;

/** Every layout of the Binders' camp, and the Keymaster's hold: {@code -Pbeast=binder_gallery}, or only {@code -Pbeast=binder_gallery:hold}. */
public final class BinderGallery implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Gallery.isAskedFor("binder_gallery")) {
            return;
        }
        List<Exhibit> exhibits = new ArrayList<>();
        for (int look = 0; look < CampPiece.LOOKS; look++) {
            int chosen = look;
            exhibits.add(new Exhibit("camp " + look, CampPiece.SIZE, 0, corner -> new CampPiece(corner, Direction.SOUTH, chosen, chosen != 1), List.of(
                    new int[] {-2, 20, -5, 19, 0, 19}, new int[] {19, 2, -5, 19, 4, 19},
                    new int[] {41, 16, 41, 19, 1, 18}, new int[] {19, 34, 18, 19, 0, 19}, new int[] {19, 6, 23, 29, 0, 14}, new int[] {19, 6, 16, 9, 0, 26}, new int[] {19, 1, 24, 19, 1, 32})));
        }
        exhibits.add(new Exhibit("hold", HoldPiece.SIZE, 0, corner -> new HoldPiece(corner, Direction.SOUTH), List.of(
                new int[] {21, 3, -14, 21, 9, 8}, new int[] {-4, 20, -10, 21, 6, 21}, new int[] {48, 22, 48, 21, 5, 23},
                new int[] {21, 3, 13, 21, 5, 32}, new int[] {21, 5, 24, 21, 4, 32}, new int[] {21, 2, 23, 30, 13, 30}, new int[] {21, 3, 26, 21, 6, 8}, new int[] {27, 3, 19, 10, 4, 25})));
        Gallery.show(context, "binder_gallery", exhibits);
    }
}
