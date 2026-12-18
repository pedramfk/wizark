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

    @Test public void onlyDownwardJumpsCrossTheBank() {
        layer("Banks").setCell(2, 2, solid());
        CollisionMap collisions = new CollisionMap(map, 192, 192);
        assertFalse(collisions.move(lip, down));
        assertFalse(collisions.jumpDown(lip, Vector2.Y));
        assertTrue(collisions.jumpDown(lip, down));
        assertTrue(lip.y < 60 && collisions.walkable(lip.x, lip.y));
        assertFalse(collisions.jumpDown(lip, Vector2.Y));
    }

    @Test public void jumpChecksWaterWallsAndTheWholeCrossing() {
        layer("Banks").setCell(2, 2, solid());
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

    @Test public void temporaryWallsCannotBeJumpedOrTrapThePlayerOnALedge() {
        layer("Banks").setCell(2, 2, solid());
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
