package dev.spellbeasts.places;

import dev.spellbeasts.places.PlaceStructure.Kind;
import dev.spellbeasts.test.Gallery;
import dev.spellbeasts.test.Gallery.Exhibit;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.Direction;

/** Every look of the small places: {@code -Pbeast=place_gallery}, or only one kind: {@code -Pbeast=place_gallery:broken_wagon}. */
public final class PlaceGallery implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Gallery.isAskedFor("place_gallery")) {
            return;
        }
        List<Exhibit> exhibits = new ArrayList<>();
        for (Kind kind : Kind.values()) {
            boolean isLake = kind == Kind.DROWNED_READING_ROOM;
            int up = isLake ? ReadingRoomPiece.DEPTH : 0;
            for (int look = 0; look < PlacePiece.LOOKS; look++) {
                int chosen = look;
                exhibits.add(new Exhibit(kind.getSerializedName() + " " + look, PlacePiece.SIZE, isLake ? ReadingRoomPiece.DEPTH : 0,
                        corner -> kind.maker.make(corner, Direction.SOUTH, chosen), List.of(
                        new int[] {-5, up + 7, -6, 7, up + 3, 7}, new int[] {-7, up + 3, 10, 6, up + 3, 6},
                        new int[] {18, up + 5, 18, 6, up + 3, 6}, new int[] {6, up + 2, -8, 6, up + 3, 6})));
            }
        }
        Gallery.show(context, "place_gallery", exhibits);
    }
}
