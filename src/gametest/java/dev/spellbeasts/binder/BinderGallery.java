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
                    new int[] {-6, 16, -7, 12, 1, 13}, new int[] {12, 2, -7, 12, 3, 12},
                    new int[] {31, 14, 31, 12, 1, 11}, new int[] {12, 2, 9, 12, 2, 22})));
        }
        exhibits.add(new Exhibit("hold", HoldPiece.SIZE, 0, corner -> new HoldPiece(corner, Direction.SOUTH), List.of(
                new int[] {15, 2, -9, 15, 7, 8}, new int[] {-7, 15, -8, 15, 5, 14}, new int[] {38, 16, 38, 15, 5, 15},
                new int[] {15, 3, 7, 15, 4, 28}, new int[] {15, 4, 20, 15, 3, 27}, new int[] {10, 3, 24, 20, 5, 8})));
        Gallery.show(context, "binder_gallery", exhibits);
    }
}
