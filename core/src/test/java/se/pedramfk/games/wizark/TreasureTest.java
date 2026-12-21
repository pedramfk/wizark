package se.pedramfk.games.wizark;

import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.maps.tiled.TiledMapTileSet;
import com.badlogic.gdx.maps.tiled.tiles.StaticTiledMapTile;
import com.badlogic.gdx.math.Vector2;
import org.junit.Test;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import static org.junit.Assert.*;

public class TreasureTest {
    @Test public void treasureAppearsAtWaveStartEvenWithoutPreplacedPropsAndStaysCollectedDuringRest() {
        TiledMap map = new TiledMap();
        TiledMapTileLayer props = new TiledMapTileLayer(32, 32, 32, 32);
        props.setName("Props");
        map.getLayers().add(props);
        TiledMapTileSet tiles = new TiledMapTileSet();
        tiles.putTile(1, prop("key").getTile());
        tiles.putTile(2, prop("chest").getTile());
        map.getTileSets().addTileSet(tiles);
        CollisionMap walls = new CollisionMap(map, 1024, 1024);
        GroveSound sound = new GroveSound();
        Battle battle = new Battle(walls, new GrovePaths(walls), sound, 512, 512);
        GroveTreasure treasure = battle.treasure = new GroveTreasure(map);
        battle.startWave();
        Vector2 key = treasure.keyPosition(), chest = treasure.chestPosition();
        assertNotNull(key);
        assertNotNull(chest);
        assertSame(tiles.getTile(1), props.getCell((int) key.x / 32, (int) key.y / 32).getTile());
        assertSame(tiles.getTile(2), props.getCell((int) chest.x / 32, (int) chest.y / 32).getTile());
        battle.fighters[0].pos.set(key);
        assertTrue(treasure.update(battle, sound));
        // Restarting the same wave from saved props must preserve a held key.
        treasure.stockWave(battle);
        assertNull(treasure.keyPosition());
        assertEquals(chest, treasure.chestPosition());
        battle.fighters[0].pos.set(chest);
        assertTrue(treasure.update(battle, sound));

        battle.run.remaining = 0;
        battle.update(0.01f);
        assertTrue(battle.run.intermission);
        assertNull(treasure.keyPosition());
        assertNull(treasure.chestPosition());
        battle.startWave();
        assertEquals(2, battle.run.wave);
        assertNotNull(treasure.keyPosition());
        assertNotNull(treasure.chestPosition());
    }

    @Test public void teammatesCanShareAKeyAndBothTakeBarrelDamage() {
        TiledMap map = new TiledMap();
        TiledMapTileLayer props = new TiledMapTileLayer(20, 20, 32, 32);
        props.setName("Props");
        props.setCell(2, 1, prop("key"));
        props.setCell(8, 1, prop("chest"));
        props.setCell(5, 5, prop("barrel"));
        map.getLayers().add(props);
        CollisionMap walls = new CollisionMap(map, 640, 640);
        GroveSound sound = new GroveSound();
        Battle battle = new Battle(walls, new GrovePaths(walls), sound, 272, 48, new RunState(), RunState.partner(), false);
        battle.treasure = new GroveTreasure(map);
        Fighter one = battle.fighters[0], two = battle.fighters[1];
        two.pos.set(80, 48);
        assertTrue(battle.treasure.update(battle, sound));
        assertNull(battle.treasure.keyPosition());
        assertNull(battle.treasure.chestPosition());
        assertFalse(battle.treasure.update(battle, sound));
        one.pos.set(220, 176);
        two.pos.set(120, 176);
        assertTrue(two.cast(Ability.BOLT, Vector2.X));
        for (int i = 0; i < 4; i++) battle.update(0.05f);
        assertEquals(84, one.run.health);
        assertEquals(84, two.run.health);
        assertNull(props.getCell(5, 5));
    }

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
        battle.fighters[0].cast(Ability.BOLT, Vector2.X);
        for (int i = 0; i < 4; i++) battle.update(0.05f);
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
        battle.fighters[0].pos.set(80, 48);
        treasure.update(battle, sound);
        treasure.update(battle, sound);
        assertEquals(3, battle.run.coins);
        assertNull(props.getCell(2, 1));
        battle.fighters[0].pos.set(176, 48);
        treasure.update(battle, sound);
        assertNull(props.getCell(5, 1));
        battle.fighters[0].pos.set(272, 48);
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
