package se.pedramfk.games.wizark;

import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTile;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.maps.tiled.TiledMapTileSet;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import se.pedramfk.games.wizark.GroveArt.Icon;
import se.pedramfk.games.wizark.GroveSound.Cue;

import java.util.ArrayList;
import java.util.List;

/** Mutable props use the map's own tiles, including their collision shapes. */
final class GroveTreasure {
    static final class State {
        int wave;
        Vector2 key, chest;
        ArrayList<Vector2> barrels = new ArrayList<>();
        ArrayList<Vector2> collected = new ArrayList<>();
    }

    private final TiledMapTileLayer layer;
    private final List<Vector2> coins = new ArrayList<>(), originalBarrels = new ArrayList<>();
    private TiledMapTileLayer.Cell coinTile, keyTile, chestTile, barrelTile;
    private final Vector2 originalKey, originalChest;
    private boolean nearChest;
    State state = new State();

    GroveTreasure(TiledMap map) {
        layer = (TiledMapTileLayer) map.getLayers().get("Props");
        if (layer != null) {
            for (int y = 0; y < layer.getHeight(); y++) {
                for (int x = 0; x < layer.getWidth(); x++) {
                    TiledMapTileLayer.Cell cell = layer.getCell(x, y);
                    if (cell == null || cell.getTile() == null) continue;
                    String name = cell.getTile().getProperties().get("name", String.class);
                    Vector2 center = center(x, y);
                    if ("coin".equals(name)) {
                        coins.add(center);
                        coinTile = cell;
                    } else if ("key".equals(name)) {
                        state.key = center;
                        keyTile = cell;
                    } else if ("chest".equals(name)) {
                        state.chest = center;
                        chestTile = cell;
                    } else if ("barrel".equals(name)) {
                        originalBarrels.add(center);
                        barrelTile = cell;
                    }
                }
            }
            // Maps can supply the artwork without placing a starter key or chest.
            if (keyTile == null) keyTile = findTile(map, "key");
            if (chestTile == null) chestTile = findTile(map, "chest");
        }
        originalKey = state.key;
        originalChest = state.chest;
        state.barrels.addAll(originalBarrels);
    }

    private static TiledMapTileLayer.Cell findTile(TiledMap map, String name) {
        for (TiledMapTileSet tiles : map.getTileSets()) {
            for (TiledMapTile tile : tiles) {
                if (name.equals(tile.getProperties().get("name"))) return new TiledMapTileLayer.Cell().setTile(tile);
            }
        }
        return null;
    }

    private Vector2 center(int x, int y) {
        return new Vector2((x + 0.5f) * layer.getTileWidth(), (y + 0.5f) * layer.getTileHeight());
    }

    private void tile(Vector2 point, TiledMapTileLayer.Cell cell) {
        if (point != null) layer.setCell((int) point.x / layer.getTileWidth(), (int) point.y / layer.getTileHeight(), cell);
    }

    Vector2 keyPosition() { return state.key; }
    Vector2 chestPosition() { return state.chest; }

    void reset() {
        State fresh = new State();
        fresh.key = originalKey;
        fresh.chest = originalChest;
        fresh.barrels.addAll(originalBarrels);
        restore(fresh);
    }

    void restore(State saved) {
        tile(state.key, null);
        tile(state.chest, null);
        for (Vector2 point : state.barrels) tile(point, null);
        for (Vector2 point : coins) tile(point, coinTile);
        state = saved;
        for (Vector2 point : state.collected) tile(point, null);
        for (Vector2 point : state.barrels) tile(point, barrelTile);
        tile(state.key, keyTile);
        tile(state.chest, chestTile);
        nearChest = false;
    }

    void prepareDuel() {
        for (Vector2 coin : coins) tile(coin, null);
        tile(state.key, null);
        tile(state.chest, null);
        state.key = state.chest = null;
    }

    void stockWave(Battle battle) {
        // Loading a combat checkpoint starts the same wave with its saved props.
        if (state.wave == battle.run.wave) return;
        state.wave = battle.run.wave;
        stockBarrels(battle);
        if (keyTile == null || chestTile == null) return;
        tile(state.key, null);
        tile(state.chest, null);
        // Pick reachable spots after the party and the new barrels are in place.
        battle.collisions.refreshProps();
        battle.fighters[0].paths.target(battle.fighters[0].pos);
        state.chest = pickSpot(battle, 180, 1100, null);
        tile(state.chest, chestTile);
        battle.collisions.refreshProps();
        battle.fighters[0].paths.target(battle.fighters[0].pos);
        state.key = pickSpot(battle, 110, 800, state.chest);
        tile(state.key, keyTile);
        nearChest = false;
    }

    private void stockBarrels(Battle battle) {
        if (barrelTile == null) return;
        for (Vector2 point : state.barrels) tile(point, null);
        state.barrels.clear();
        for (Vector2 point : originalBarrels) {
            if (point.dst2(battle.closest(point).pos) < 48 * 48) continue;
            tile(point, barrelTile);
            state.barrels.add(point);
        }
        battle.collisions.refreshProps();
        battle.fighters[0].paths.target(battle.fighters[0].pos);
        for (int i = 0; i < 2; i++) {
            Vector2 point = pickSpot(battle, 105, 235, null);
            if (point == null) break;
            tile(point, barrelTile);
            state.barrels.add(point);
            battle.collisions.refreshProps();
            battle.fighters[0].paths.target(battle.fighters[0].pos);
        }
    }

    private Vector2 pickSpot(Battle battle, float min, float max, Vector2 other) {
        int count = layer.getWidth() * layer.getHeight();
        int start = MathUtils.random(count - 1);
        for (int i = 0; i < count; i++) {
            int index = i < 100 ? MathUtils.random(count - 1) : (start + i) % count;
            int x = index % layer.getWidth(), y = index / layer.getWidth();
            if (layer.getCell(x, y) != null) continue;
            Vector2 point = center(x, y);
            float distance = point.dst(battle.closest(point).pos);
            if (distance < min || distance > max || (other != null && point.dst2(other) < 180 * 180)) continue;
            if (battle.spawnPoints.stream().anyMatch(spawn -> spawn.dst2(point) < 64 * 64)) continue;
            if (originalBarrels.contains(point) || !battle.fighters[0].paths.reachable(point.x, point.y)) continue;
            if (openApproach(battle, point)) return point;
        }
        return null;
    }

    // Reserve room to walk all the way around a solid prop, including its front.
    private boolean openApproach(Battle battle, Vector2 center) {
        for (int x = -24; x <= 24; x += 8) {
            for (int y = -24; y <= 24; y += 8) {
                if (!battle.collisions.walkable(center.x + x, center.y + y)) return false;
            }
        }
        return true;
    }

    void removeBarrel(Vector2 point, Battle battle) {
        state.barrels.remove(point);
        tile(point, null);
        battle.collisions.refreshProps();
    }

    boolean update(Battle battle, GroveSound sound) {
        boolean collected = false;
        for (Vector2 coin : coins) {
            if (battle.closest(coin).pos.dst2(coin) >= 28 * 28 || state.collected.contains(coin)) continue;
            state.collected.add(coin);
            tile(coin, null);
            battle.awardGold(3);
            collected = true;
            battle.popups.add(new Battle.Popup(coin, "+3", Icon.COIN));
            sound.play(Cue.COIN);
        }
        if (state.key != null && battle.closest(state.key).pos.dst2(state.key) < 28 * 28) {
            tile(state.key, null);
            state.key = null;
            collected = true;
            battle.run.notice("Key found!  Seek the marked chest");
            sound.play(Cue.BUY);
        }
        Fighter opener = state.chest == null ? null : battle.closest(state.chest);
        boolean inReach = opener != null && opener.pos.dst2(state.chest) < 44 * 44;
        if (inReach && state.key == null) {
            tile(state.chest, null);
            state.chest = null;
            battle.collisions.refreshProps();
            reward(battle, opener.run);
            sound.play(Cue.BUY);
            collected = true;
        } else if (inReach && !nearChest) {
            opener.run.notice("Locked  /  Find the key on the map");
        }
        nearChest = inReach;
        return collected;
    }

    private void reward(Battle battle, RunState run) {
        int roll = MathUtils.random(2);
        int limit = run.potionLimit();
        if (roll == 0 && run.health < run.maxHealth) {
            int amount = Math.min(run.maxHealth - run.health, MathUtils.random(25, 65));
            run.health += amount;
            run.notice("Chest  /  +" + amount + " HP");
        } else if (roll == 1 && run.mana < run.maxMana) {
            int amount = Math.min(run.maxMana - (int) run.mana, MathUtils.random(45, 100));
            run.mana = Math.min(run.maxMana, run.mana + amount);
            run.notice("Chest  /  +" + amount + " MP");
        } else if (roll == 0 && run.healthPotions < limit) {
            int amount = Math.min(limit - run.healthPotions, MathUtils.random(1, 2));
            run.healthPotions += amount;
            run.notice("Chest  /  Health potions +" + amount);
        } else if (roll == 1 && run.manaPotions < limit) {
            int amount = Math.min(limit - run.manaPotions, MathUtils.random(1, 3));
            run.manaPotions += amount;
            run.notice("Chest  /  Mana potions +" + amount);
        } else {
            int amount = MathUtils.random(18, 48);
            battle.awardGold(amount);
            run.notice("Chest  /  +" + amount + " gold");
        }
    }
}
