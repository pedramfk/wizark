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

import java.util.IdentityHashMap;
import java.util.Map;

public final class CollisionMap {
    // The player's position is the center of a 12 x 8 foot box.
    private static final float HALF_WIDTH = 6f;
    private static final float HALF_HEIGHT = 4f;
    final Array<Rectangle> obstacles = new Array<>();
    private final IdentityHashMap<Rectangle, Integer> bankDrops = new IdentityHashMap<>();
    private final IdentityHashMap<Rectangle, Rectangle> walls = new IdentityHashMap<>();
    private final TiledMapTileLayer props;
    private final int permanentCount;
    private GrovePaths landingPaths;
    int revision;
    public final float width;
    public final float height;

    // The terrain tileset stores high-ground neighbors in clockwise order.
    private enum Direction {
        NORTH(0, 1), EAST(1, 0), SOUTH(0, -1), WEST(-1, 0);

        final int x, y;

        Direction(int x, int y) {
            this.x = x;
            this.y = y;
        }

        float project(float px, float py) {
            return x * px + y * py;
        }

        float entry(Rectangle bank) {
            return project(bank.x + (x < 0 ? bank.width : 0), bank.y + (y < 0 ? bank.height : 0));
        }

        float depth(Rectangle bank) {
            return x == 0 ? bank.height : bank.width;
        }
    }

    private static final Direction[] DIRECTIONS = Direction.values();

    public CollisionMap(TiledMap map, float width, float height) {
        this.width = width;
        this.height = height;
        MapLayer propLayer = map.getLayers().get("Props");
        props = propLayer instanceof TiledMapTileLayer ? (TiledMapTileLayer) propLayer : null;
        for (MapLayer layer : map.getLayers()) {
            if (layer == props) continue;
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
        permanentCount = obstacles.size;
        refreshProps();
    }

    /** Rebuild just the changeable part of the map after a barrel or chest moves or disappears. */
    public void refreshProps() {
        obstacles.truncate(permanentCount);
        if (props != null) addTerrain(props);
        for (Rectangle wall : walls.values()) obstacles.add(wall);
        revision++;
    }

    public void addWall(Rectangle bounds) {
        if (walls.containsKey(bounds)) return;
        Rectangle box = expanded(bounds.x, bounds.y, bounds.width, bounds.height);
        walls.put(bounds, box);
        obstacles.add(box);
        revision++;
    }

    public void removeWall(Rectangle bounds) {
        Rectangle box = walls.remove(bounds);
        if (box == null) return;
        obstacles.removeValue(box, true);
        revision++;
    }

    public void clearWalls() {
        if (walls.isEmpty()) return;
        for (Rectangle box : walls.values()) obstacles.removeValue(box, true);
        walls.clear();
        revision++;
    }

    private void addTerrain(TiledMapTileLayer layer) {
        float w = layer.getTileWidth();
        float h = layer.getTileHeight();
        boolean bank = "Banks".equals(layer.getName());
        boolean barrierLayer = "Walls".equals(layer.getName());
        boolean solid = bank || "Water".equals(layer.getName());
        for (int y = 0; y < layer.getHeight(); y++) {
            for (int x = 0; x < layer.getWidth(); x++) {
                TiledMapTileLayer.Cell cell = layer.getCell(x, y);
                if (cell == null || cell.getTile() == null) continue;
                if (barrierLayer && "barrier".equals(cell.getTile().getProperties().get("kind"))
                        && addBarrier(cell, x * w, y * h, w, h)) continue;
                int first = obstacles.size;
                if (solid && cell.getTile().getObjects().getCount() == 0
                        && !"walk".equals(cell.getTile().getProperties().get("mode"))) {
                    obstacles.add(expanded(x * w, y * h, w, h));
                } else {
                    float sx = cell.getFlipHorizontally() ? -1f : 1f;
                    float sy = cell.getFlipVertically() ? -1f : 1f;
                    addTile(cell.getTile(), (sx < 0 ? x + 1 : x) * w, (sy < 0 ? y + 1 : y) * h, sx, sy);
                }
                if (bank && first < obstacles.size) {
                    int drops = dropDirections(cell);
                    for (int i = first; drops != 0 && i < obstacles.size; i++) bankDrops.put(obstacles.get(i), drops);
                }
            }
        }
    }

    private boolean addBarrier(TiledMapTileLayer.Cell cell, float x, float y, float w, float h) {
        Rectangle post = null;
        for (MapObject object : cell.getTile().getObjects()) {
            if (!(object instanceof RectangleMapObject)) continue;
            Rectangle box = ((RectangleMapObject) object).getRectangle();
            if (box.contains(w / 2, h / 2)) {
                post = box;
                break;
            }
        }
        if (post == null) return false;

        // Bring each rail flush with its post. Merge along each axis separately to leave corners open.
        Rectangle horizontal = null, vertical = null;
        for (MapObject object : cell.getTile().getObjects()) {
            if (!(object instanceof RectangleMapObject)) continue;
            Rectangle box = ((RectangleMapObject) object).getRectangle();
            if (box == post) continue;
            if (box.x <= 0 || box.x + box.width >= w) {
                if (horizontal == null) horizontal = new Rectangle(post);
                horizontal.merge(box);
            } else if (box.y <= 0 || box.y + box.height >= h) {
                if (vertical == null) vertical = new Rectangle(post);
                vertical.merge(box);
            } else {
                addBarrierBox(cell, box, x, y, w, h);
            }
        }
        if (horizontal != null) addBarrierBox(cell, horizontal, x, y, w, h);
        if (vertical != null) addBarrierBox(cell, vertical, x, y, w, h);
        if (horizontal == null && vertical == null) addBarrierBox(cell, post, x, y, w, h);
        return true;
    }

    private void addBarrierBox(TiledMapTileLayer.Cell cell, Rectangle box, float x, float y, float w, float h) {
        // Transform the rectangle in tile coordinates just as the renderer transforms the art.
        float left = box.x / w, bottom = box.y / h, width = box.width / w, height = box.height / h;
        if (cell.getFlipHorizontally()) left = 1 - left - width;
        if (cell.getFlipVertically()) bottom = 1 - bottom - height;
        for (int turn = 0; turn < cell.getRotation(); turn++) {
            float previousLeft = left, previousWidth = width;
            left = 1 - bottom - height;
            bottom = previousLeft;
            width = height;
            height = previousWidth;
        }
        obstacles.add(expanded(x + left * w, y + bottom * h, width * w, height * h));
    }

    private static int dropDirections(TiledMapTileLayer.Cell cell) {
        TiledMapTile tile = cell.getTile();
        if (!"cliff".equals(tile.getProperties().get("mode"))) return 0;
        Integer mask = tile.getProperties().get("mask", Integer.class);
        if (mask == null) return 0;
        int drops = 0;
        for (int side = 0; side < DIRECTIONS.length; side++) {
            int opposite = (side + 2) % 4;
            if ((mask & (1 << side)) != 0 || (mask & (1 << opposite)) == 0) continue;
            int facing = side;
            if (cell.getFlipHorizontally()) facing = (4 - facing) % 4;
            if (cell.getFlipVertically()) facing = (6 - facing) % 4;
            // libGDX applies the tile flips first, followed by counterclockwise rotation.
            facing = (facing + 4 - cell.getRotation()) % 4;
            drops |= 1 << facing;
        }
        return drops;
    }

    private void addTile(TiledMapTile tile, float x, float y, float sx, float sy) {
        for (MapObject object : tile.getObjects()) {
            if (!(object instanceof RectangleMapObject)) continue;
            Rectangle box = ((RectangleMapObject) object).getRectangle();
            float left = x + box.x * sx + Math.min(0, box.width * sx);
            float bottom = y + box.y * sy + Math.min(0, box.height * sy);
            obstacles.add(expanded(left, bottom, Math.abs(box.width * sx), Math.abs(box.height * sy)));
        }
    }

    // Expand hitboxes once so movement only needs to test the foot center.
    private Rectangle expanded(float x, float y, float w, float h) {
        return new Rectangle(x - HALF_WIDTH, y - HALF_HEIGHT, w + 2 * HALF_WIDTH, h + 2 * HALF_HEIGHT);
    }

    /** Cross a ledge when the movement reaches its high side and the low side is clear. */
    public boolean jumpDown(Vector2 position, Vector2 delta) {
        float firstContact = Float.POSITIVE_INFINITY;
        float landingX = position.x, landingY = position.y;
        for (Direction direction : DIRECTIONS) {
            float travel = direction.project(delta.x, delta.y);
            if (travel <= 0) continue;
            float start = direction.project(position.x, position.y);
            int side = 1 << direction.ordinal();
            for (Map.Entry<Rectangle, Integer> ledge : bankDrops.entrySet()) {
                if ((ledge.getValue() & side) == 0) continue;
                Rectangle bank = ledge.getKey();
                float entry = direction.entry(bank);
                float contact = (entry - start) / travel;
                if (contact < 0 || contact > 1 || contact >= firstContact) continue;
                float lipX = direction.x == 0 ? position.x + delta.x * contact : direction.x * entry;
                float lipY = direction.y == 0 ? position.y + delta.y * contact : direction.y * entry;
                if (direction.x == 0 ? lipX <= bank.x || lipX >= bank.x + bank.width
                        : lipY <= bank.y || lipY >= bank.y + bank.height) continue;
                float crossing = direction.depth(bank) + 1;
                float x = lipX + direction.x * crossing, y = lipY + direction.y * crossing;
                if (!walkable(x, y) || !canCross(position, lipX, lipY, x, y, direction, bank)) continue;
                // Prevent a descent into a pocket with no walking route back to the grove.
                if (landingPaths == null) landingPaths = new GrovePaths(this);
                landingPaths.target(position);
                if (!landingPaths.reachable(x, y)) continue;
                firstContact = contact;
                landingX = x;
                landingY = y;
            }
        }
        if (firstContact == Float.POSITIVE_INFINITY) return false;
        position.set(landingX, landingY);
        return true;
    }

    private boolean canCross(Vector2 start, float lipX, float lipY, float x, float y, Direction direction, Rectangle bank) {
        int side = 1 << direction.ordinal();
        for (Rectangle box : obstacles) {
            if (crosses(start.x, start.y, lipX, lipY, box)) return false;
            if (!crosses(lipX, lipY, x, y, box)) continue;
            // Adjacent tiles share the same ledge. Other banks, walls and props still block the sweep.
            if (direction.entry(box) != direction.entry(bank) || direction.depth(box) != direction.depth(bank)
                    || (bankDrops.getOrDefault(box, 0) & side) == 0) return false;
        }
        return true;
    }

    static boolean crosses(float ax, float ay, float bx, float by, Rectangle box) {
        if (Math.max(ax, bx) <= box.x || Math.min(ax, bx) >= box.x + box.width
                || Math.max(ay, by) <= box.y || Math.min(ay, by) >= box.y + box.height) return false;
        // Project the box onto the segment normal. Movement along an edge is passable.
        float dx = bx - ax, dy = by - ay;
        float cross = (box.x + box.width / 2 - ax) * dy - (box.y + box.height / 2 - ay) * dx;
        return Math.abs(cross) * 2 <= Math.abs(dx) * box.height + Math.abs(dy) * box.width;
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
