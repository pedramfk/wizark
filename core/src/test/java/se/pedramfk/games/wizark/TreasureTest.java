package se.pedramfk.games.wizark;

import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.maps.tiled.tiles.StaticTiledMapTile;
import org.junit.Test;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import static org.junit.Assert.*;

public class TreasureTest {
    @Test public void pickupsAndLockedChestCanOnlyBeClaimedOncePerRun() {
        TiledMap map = new TiledMap();
        TiledMapTileLayer props = new TiledMapTileLayer(32, 32, 32, 32);
        props.setName("Props");
        map.getLayers().add(props);
        props.setCell(2, 1, prop("coin"));
        props.setCell(5, 1, prop("key"));
        props.setCell(8, 1, prop("chest"));
        GroveTreasure treasure = new GroveTreasure(map);
        GroveSound sound = new GroveSound();
        CollisionMap collisions = new CollisionMap(map, 1024, 1024);
        Battle battle = new Battle(collisions, new GrovePaths(collisions), sound, 272, 48);
        treasure.update(battle, sound);
        assertEquals(0, battle.run.coins);
        battle.hero.set(80, 48);
        treasure.update(battle, sound);
        treasure.update(battle, sound);
        assertEquals(3, battle.run.coins);
        assertNull(props.getCell(2, 1));
        battle.hero.set(176, 48);
        treasure.update(battle, sound);
        assertNull(props.getCell(5, 1));
        battle.hero.set(272, 48);
        treasure.update(battle, sound);
        treasure.update(battle, sound);
        assertEquals(27, battle.run.coins);
        assertEquals(2, battle.run.healthPotions);
        assertEquals(2, battle.run.manaPotions);
        treasure.reset();
        assertNotNull(props.getCell(2, 1));
        assertNotNull(props.getCell(5, 1));
        treasure.update(battle, sound);
        assertEquals(27, battle.run.coins);
    }

    private TiledMapTileLayer.Cell prop(String name) {
        StaticTiledMapTile tile = new StaticTiledMapTile((TextureRegion) null);
        tile.getProperties().put("name", name);
        return new TiledMapTileLayer.Cell().setTile(tile);
    }
}
