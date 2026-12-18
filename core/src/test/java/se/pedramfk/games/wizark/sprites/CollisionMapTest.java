package se.pedramfk.games.wizark.sprites;

import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.maps.objects.RectangleMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.maps.tiled.tiles.StaticTiledMapTile;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import org.junit.Test;

import static org.junit.Assert.*;

public class CollisionMapTest {
    private final TiledMap map = new TiledMap();
    private final Vector2 lip = new Vector2(80, 100);
    private final Vector2 down = new Vector2(0, -3);

    private TiledMapTileLayer layer(String name) {
        TiledMapTileLayer layer = new TiledMapTileLayer(6, 6, 32, 32);
        layer.setName(name);
        map.getLayers().add(layer);
        return layer;
    }

    private TiledMapTileLayer.Cell solid() {
        StaticTiledMapTile tile = new StaticTiledMapTile((TextureRegion) null);
        tile.getObjects().add(new RectangleMapObject(0, 0, 32, 32));
        return new TiledMapTileLayer.Cell().setTile(tile);
    }

    private TiledMapTileLayer.Cell cliff(int highNeighbors) {
        TiledMapTileLayer.Cell cell = solid();
        cell.getTile().getProperties().put("mode", "cliff");
        cell.getTile().getProperties().put("mask", highNeighbors);
        return cell;
    }

    @Test public void bankCanOnlyBeCrossedFromHighToLow() {
        layer("Banks").setCell(2, 2, cliff(155));
        CollisionMap collisions = new CollisionMap(map, 192, 192);
        assertFalse(collisions.move(lip, down));
        assertFalse(collisions.jumpDown(lip, Vector2.Y));
        assertTrue(collisions.jumpDown(lip, down));
        assertTrue(lip.y < 60 && collisions.walkable(lip.x, lip.y));
        assertFalse(collisions.jumpDown(lip, Vector2.Y));
        assertFalse(collisions.jumpDown(new Vector2(58, 80), new Vector2(3, 0)));
    }

    @Test public void northFacingBankAllowsNorthwardDescentAndBlocksSouthwardAscent() {
        layer("Banks").setCell(2, 2, cliff(110));
        CollisionMap collisions = new CollisionMap(map, 192, 192);
        Vector2 low = new Vector2(80, 100), high = new Vector2(80, 60);
        assertFalse(collisions.jumpDown(low, down));
        assertEquals(new Vector2(80, 100), low);
        assertTrue(collisions.jumpDown(high, new Vector2(0, 3)));
        assertEquals(new Vector2(80, 101), high);
    }

    @Test public void flippedBanksAndDiagonalApproachesFollowTheCliffEdge() {
        TiledMapTileLayer banks = layer("Banks");
        TiledMapTileLayer.Cell flipped = cliff(55).setFlipHorizontally(true);
        banks.setCell(2, 2, flipped);
        banks.setCell(2, 3, flipped);
        CollisionMap collisions = new CollisionMap(map, 192, 192);
        Vector2 high = new Vector2(56, 95), low = new Vector2(102, 96);
        assertFalse(collisions.jumpDown(low, new Vector2(-4, 0)));
        assertTrue(collisions.jumpDown(high, new Vector2(4, 2)));
        assertEquals(new Vector2(103, 96), high);
    }

    @Test public void rotatedBankUsesItsRenderedHighSide() {
        layer("Banks").setCell(2, 2, cliff(110).setRotation(TiledMapTileLayer.Cell.ROTATE_90));
        CollisionMap collisions = new CollisionMap(map, 192, 192);
        Vector2 high = new Vector2(102, 80);
        assertTrue(collisions.jumpDown(high, new Vector2(-4, 0)));
        assertEquals(new Vector2(57, 80), high);
        assertFalse(collisions.jumpDown(high, new Vector2(4, 0)));
    }

    @Test public void walkableTilesOnTheBanksLayerLeaveTheBridgeOpen() {
        StaticTiledMapTile grass = new StaticTiledMapTile((TextureRegion) null);
        grass.getProperties().put("mode", "walk");
        TiledMapTileLayer banks = layer("Banks");
        banks.setCell(1, 2, new TiledMapTileLayer.Cell().setTile(grass));
        banks.setCell(4, 2, new TiledMapTileLayer.Cell().setTile(grass));
        layer("Water").setCell(2, 1, new TiledMapTileLayer.Cell()
                .setTile(new StaticTiledMapTile((TextureRegion) null)));
        banks.setCell(4, 3, solid());

        CollisionMap collisions = new CollisionMap(map, 192, 192);
        Vector2 west = new Vector2(16, 80), east = new Vector2(176, 80);
        GrovePaths paths = new GrovePaths(collisions);
        paths.target(west);
        assertTrue(paths.reachable(east.x, east.y));
        assertTrue(collisions.move(west, new Vector2(160, 0)));
        assertEquals(east, west);
        assertTrue(collisions.move(east, new Vector2(-160, 0)));
        assertEquals(new Vector2(16, 80), east);
        assertFalse(collisions.walkable(80, 48));
        assertFalse(collisions.walkable(144, 112));
    }

    @Test public void jumpChecksWaterWallsAndTheWholeCrossing() {
        layer("Banks").setCell(2, 2, cliff(155));
        TiledMapTileLayer water = layer("Water");
        water.setCell(2, 1, solid());
        assertFalse(new CollisionMap(map, 192, 192).jumpDown(lip, down));
        water.setCell(2, 1, null);
        layer("Walls").setCell(2, 2, solid());
        assertFalse(new CollisionMap(map, 192, 192).jumpDown(lip, down));
        assertEquals(new Vector2(80, 100), lip);
    }

    @Test public void changingPropsAndWallsUpdatesRoutesWithAStationaryHero() {
        TiledMapTileLayer props = layer("Props");
        props.setCell(2, 2, solid());
        CollisionMap collisions = new CollisionMap(map, 192, 192);
        GrovePaths paths = new GrovePaths(collisions);
        paths.target(new Vector2(32, 80));
        assertFalse(paths.reachable(80, 80));
        Rectangle wall = new Rectangle(100, 0, 16, 192);
        collisions.addWall(wall);
        props.setCell(2, 2, null);
        collisions.refreshProps();
        assertTrue(paths.reachable(80, 80));
        assertFalse(paths.reachable(150, 80));
        collisions.removeWall(wall);
        assertTrue(paths.reachable(150, 80));
    }

    @Test public void diagonalMovementSlidesPastEveryFencePostWithoutStalling() {
        TiledMapTileLayer walls = layer("Walls");
        StaticTiledMapTile fence = new StaticTiledMapTile((TextureRegion) null);
        fence.getProperties().put("kind", "barrier");
        fence.getObjects().add(new RectangleMapObject(11, 5, 10, 18));
        fence.getObjects().add(new RectangleMapObject(0, 8, 12, 16));
        fence.getObjects().add(new RectangleMapObject(20, 8, 12, 16));
        for (int i = 0; i < walls.getWidth(); i++) {
            walls.setCell(i, 2, new TiledMapTileLayer.Cell().setTile(fence));
            walls.setCell(2, i, new TiledMapTileLayer.Cell().setTile(fence).setRotation(TiledMapTileLayer.Cell.ROTATE_90));
        }

        CollisionMap collisions = new CollisionMap(map, 192, 192);
        for (float step : new float[]{1.7f, -1.7f}) {
            Vector2 feet = new Vector2(step > 0 ? 108 : 180, 65);
            Vector2 diagonal = new Vector2(step, 1.7f);
            for (int i = 0; i < 40; i++) {
                float x = feet.x;
                assertTrue(collisions.move(feet, diagonal));
                assertEquals(step, feet.x - x, 0.001f);
                assertEquals(65, feet.y, 0.001f);
            }
        }
        Vector2 feet = new Vector2(97, 107);
        Vector2 diagonal = new Vector2(-1.7f, 1.7f);
        for (int i = 0; i < 40; i++) {
            float y = feet.y;
            assertTrue(collisions.move(feet, diagonal));
            assertEquals(1.7f, feet.y - y, 0.001f);
            assertEquals(97, feet.x, 0.001f);
        }
    }

    @Test public void connectedCornerKeepsGroundBetweenItsRailsWalkable() {
        TiledMapTileLayer walls = layer("Walls");
        StaticTiledMapTile fence = new StaticTiledMapTile((TextureRegion) null);
        fence.getProperties().put("kind", "barrier");
        fence.getObjects().add(new RectangleMapObject(11, 5, 10, 18));
        fence.getObjects().add(new RectangleMapObject(20, 8, 12, 16));
        fence.getObjects().add(new RectangleMapObject(10, 22, 12, 10));
        walls.setCell(2, 2, new TiledMapTileLayer.Cell().setTile(fence));
        CollisionMap collisions = new CollisionMap(map, 192, 192);

        assertTrue(collisions.walkable(94, 95));
        assertFalse(collisions.walkable(92, 82));
        assertFalse(collisions.walkable(80, 95));
    }

    @Test public void temporaryWallsCannotBeJumpedOrTrapThePlayerOnALedge() {
        layer("Banks").setCell(2, 2, cliff(155));
        CollisionMap collisions = new CollisionMap(map, 192, 192);
        Rectangle across = new Rectangle(48, 72, 64, 10);
        collisions.addWall(across);
        assertFalse(collisions.jumpDown(lip, down));
        collisions.removeWall(across);
        collisions.addWall(new Rectangle(48, 0, 16, 64));
        collisions.addWall(new Rectangle(96, 0, 16, 64));
        assertFalse(collisions.jumpDown(lip, down));
        collisions.clearWalls();
        assertTrue(collisions.jumpDown(lip, down));
    }
}
