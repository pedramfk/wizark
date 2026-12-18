package se.pedramfk.games.wizark;

import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.math.Vector2;
import se.pedramfk.games.wizark.GroveArt.Icon;
import se.pedramfk.games.wizark.GroveSound.Cue;

import java.util.ArrayList;
import java.util.List;

/** Pickups authored in the level stay in place across waves, unlike combat drops. */
final class GroveTreasure {
    private static final class Prop {
        final String name;
        final int x, y;
        final Vector2 center;
        final TiledMapTileLayer.Cell cell;

        Prop(String name, TiledMapTileLayer layer, int x, int y) {
            this.name = name;
            this.x = x;
            this.y = y;
            cell = layer.getCell(x, y);
            center = new Vector2((x + 0.5f) * layer.getTileWidth(), (y + 0.5f) * layer.getTileHeight());
        }
    }

    private final TiledMapTileLayer layer;
    private final List<Prop> props = new ArrayList<>();
    private boolean hasKey, opened, nearChest;

    GroveTreasure(TiledMap map) {
        layer = (TiledMapTileLayer) map.getLayers().get("Props");
        if (layer == null) return;
        for (int y = 0; y < layer.getHeight(); y++) {
            for (int x = 0; x < layer.getWidth(); x++) {
                TiledMapTileLayer.Cell cell = layer.getCell(x, y);
                if (cell == null || cell.getTile() == null) continue;
                String name = cell.getTile().getProperties().get("name", String.class);
                if ("coin".equals(name) || "key".equals(name) || "chest".equals(name)) {
                    props.add(new Prop(name, layer, x, y));
                }
            }
        }
    }

    void reset() {
        for (Prop prop : props) layer.setCell(prop.x, prop.y, prop.cell);
        hasKey = opened = nearChest = false;
    }

    void update(Battle battle, GroveSound sound) {
        RunState run = battle.run;
        for (Prop prop : props) {
            if (layer.getCell(prop.x, prop.y) == null) continue;
            float distance = battle.hero.dst(prop.center);
            if ("chest".equals(prop.name)) {
                if (!opened && distance < 44) {
                    if (hasKey) {
                        run.coins += 24;
                        run.healthPotions++;
                        run.manaPotions++;
                        run.notice("Treasure!  24 gold and two potions");
                        sound.play(Cue.BUY);
                        opened = true;
                    } else if (!nearChest) {
                        run.notice("Locked  /  Look northwest for the key");
                    }
                }
                nearChest = distance < 44;
            } else if (distance < 28) {
                layer.setCell(prop.x, prop.y, null);
                if ("key".equals(prop.name)) {
                    hasKey = true;
                    run.notice("Key found!  Chest to the southeast");
                    sound.play(Cue.BUY);
                } else {
                    run.coins += 3;
                    battle.popups.add(new Battle.Popup(prop.center, "+3", Icon.COIN));
                    sound.play(Cue.COIN);
                }
            }
        }
    }
}
