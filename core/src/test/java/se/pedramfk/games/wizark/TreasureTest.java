package se.pedramfk.games.wizark;

import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.maps.tiled.tiles.StaticTiledMapTile;
import com.badlogic.gdx.math.Vector2;
import org.junit.Test;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import static org.junit.Assert.*;

public class TreasureTest {
    @Test public void barrelExplosionHurtsNearbyActorsAndVanishesOnce() {
        TiledMap map = new TiledMap();
        TiledMapTileLayer props = new TiledMapTileLayer(20, 20, 32, 32);
        props.setName("Props");
        props.setCell(5, 5, prop("barrel"));
        map.getLayers().add(props);
        CollisionMap walls = new CollisionMap(map, 640, 640);
        Battle battle = new Battle(walls, new GrovePaths(walls), new GroveSound(), 120, 176);
        battle.treasure = new GroveTreasure(map);
        Battle.Foe close = new Battle.Foe(GroveArt.Icon.BRIAR, new Vector2(176, 214), 150);
        Battle.Foe far = new Battle.Foe(GroveArt.Icon.BRIAR, new Vector2(176, 330), 150);
        close.summon = far.summon = 0;
        battle.foes.add(close);
        battle.foes.add(far);
        battle.cast(RunState.Ability.BOLT, Vector2.X);
        for (int i = 0; i < 4; i++) battle.update(0.05f, false);
        assertNull(props.getCell(5, 5));
        assertEquals(1, battle.blasts.size());
        assertTrue(battle.run.health < battle.run.maxHealth);
        assertTrue(close.health < 150);
        assertEquals(150, far.health);
    }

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
        int rewarded = battle.run.coins;
        assertTrue((rewarded >= 21 && rewarded <= 51) || battle.run.healthPotions > 1 || battle.run.manaPotions > 1);
        assertNull(treasure.chestPosition());
        treasure.reset();
        assertNotNull(props.getCell(2, 1));
        assertNotNull(props.getCell(5, 1));
        treasure.update(battle, sound);
        assertEquals(rewarded, battle.run.coins);
    }

    private TiledMapTileLayer.Cell prop(String name) {
        StaticTiledMapTile tile = new StaticTiledMapTile((TextureRegion) null);
        tile.getProperties().put("name", name);
        return new TiledMapTileLayer.Cell().setTile(tile);
    }
}
