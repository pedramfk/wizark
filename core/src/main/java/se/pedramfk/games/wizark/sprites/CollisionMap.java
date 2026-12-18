package se.pedramfk.games.wizark.sprites;

import com.badlogic.gdx.maps.MapLayer;
import com.badlogic.gdx.maps.MapObject;
import com.badlogic.gdx.maps.objects.RectangleMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTile;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.maps.tiled.objects.TiledMapTileMapObject;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;

public final class CollisionMap {
    // The player's position is the center of a 12 x 8 foot box.
    private static final float HALF_WIDTH = 6f;
    private static final float HALF_HEIGHT = 4f;
    final Array<Rectangle> obstacles = new Array<>();
    public final float width;
    public final float height;

    public CollisionMap(TiledMap map, float width, float height) {
        this.width = width;
        this.height = height;
        for (MapLayer layer : map.getLayers()) {
            if (layer instanceof TiledMapTileLayer) {
                addTerrain((TiledMapTileLayer) layer);
            } else if ("Landmarks".equals(layer.getName())) {
                for (MapObject object : layer.getObjects()) {
                    if (object instanceof TiledMapTileMapObject) {
                        TiledMapTileMapObject landmark = (TiledMapTileMapObject) object;
                        addTile(landmark.getTile(), landmark.getX(), landmark.getY(),
                                landmark.getScaleX(), landmark.getScaleY());
                    }
                }
            }
        }
    }

    private void addTerrain(TiledMapTileLayer layer) {
        float w = layer.getTileWidth();
        float h = layer.getTileHeight();
        for (int y = 0; y < layer.getHeight(); y++) {
            for (int x = 0; x < layer.getWidth(); x++) {
                TiledMapTileLayer.Cell cell = layer.getCell(x, y);
                if (cell == null || cell.getTile() == null) continue;
                float sx = cell.getFlipHorizontally() ? -1f : 1f;
                float sy = cell.getFlipVertically() ? -1f : 1f;
                addTile(cell.getTile(), (sx < 0 ? x + 1 : x) * w, (sy < 0 ? y + 1 : y) * h, sx, sy);
            }
        }
    }

    private void addTile(TiledMapTile tile, float x, float y, float sx, float sy) {
        for (MapObject object : tile.getObjects()) {
            if (!(object instanceof RectangleMapObject)) continue;
            Rectangle box = ((RectangleMapObject) object).getRectangle();
            float left = x + box.x * sx + Math.min(0, box.width * sx);
            float bottom = y + box.y * sy + Math.min(0, box.height * sy);
            // Expand static boxes once so movement only needs to test the foot center.
            obstacles.add(new Rectangle(left - HALF_WIDTH, bottom - HALF_HEIGHT,
                    Math.abs(box.width * sx) + 2 * HALF_WIDTH, Math.abs(box.height * sy) + 2 * HALF_HEIGHT));
        }
    }

    boolean inBounds(float x, float y) {
        return x >= HALF_WIDTH && x <= width - HALF_WIDTH && y >= HALF_HEIGHT && y <= height - HALF_HEIGHT;
    }

    public boolean walkable(float x, float y) {
        if (!inBounds(x, y)) return false;
        for (Rectangle box : obstacles) {
            if (x > box.x && x < box.x + box.width && y > box.y && y < box.y + box.height) return false;
        }
        return true;
    }

    public void clamp(Vector2 point) {
        point.x = MathUtils.clamp(point.x, HALF_WIDTH, width - HALF_WIDTH);
        point.y = MathUtils.clamp(point.y, HALF_HEIGHT, height - HALF_HEIGHT);
    }

    public boolean move(Vector2 position, Vector2 delta) {
        float startX = position.x;
        float startY = position.y;
        // Short steps follow diagonal dashes closely. Resolve axes separately to slide along walls.
        int steps = Math.max(1, MathUtils.ceil(Math.max(Math.abs(delta.x), Math.abs(delta.y)) / HALF_HEIGHT));
        for (int i = 0; i < steps; i++) {
            float x = position.x + delta.x / steps;
            float y = position.y + delta.y / steps;
            for (Rectangle box : obstacles) {
                if (position.y <= box.y || position.y >= box.y + box.height) continue;
                if (position.x <= box.x) x = Math.min(x, box.x);
                if (position.x >= box.x + box.width) x = Math.max(x, box.x + box.width);
            }
            for (Rectangle box : obstacles) {
                if (x <= box.x || x >= box.x + box.width) continue;
                if (position.y <= box.y) y = Math.min(y, box.y);
                if (position.y >= box.y + box.height) y = Math.max(y, box.y + box.height);
            }
            position.set(x, y);
            clamp(position);
        }
        return position.x != startX || position.y != startY;
    }
}
