package se.pedramfk.games.wizark.sprites;

import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;

import java.util.Arrays;

/** One reverse breadth-first search shared by every enemy pursuing the wizard. */
public final class GrovePaths {
    // At most the thickness of the smallest expanded obstacle, so adjacent open
    // points can always be joined horizontally or vertically.
    private static final int STEP = 8;
    private final CollisionMap map;
    private final int columns, rows;
    private final boolean[] blocked;
    private final int[] next, queue, offsets;
    private final Vector2 goal = new Vector2();
    private int root = -1;
    private int revision = -1;

    public GrovePaths(CollisionMap collisions) {
        map = collisions;
        columns = (int) Math.ceil(map.width / STEP) + 1;
        rows = (int) Math.ceil(map.height / STEP) + 1;
        blocked = new boolean[columns * rows];
        next = new int[blocked.length];
        queue = new int[blocked.length];
        offsets = new int[]{-1, 1, -columns, columns};
    }

    private void rebuild() {
        revision = map.revision;
        root = -1;
        // The blocked perimeter also bounds the flood fill.
        for (int y = 0; y < rows; y++) {
            for (int x = 0; x < columns; x++) {
                blocked[y * columns + x] = !map.inBounds(x * STEP, y * STEP);
            }
        }
        for (Rectangle box : map.obstacles) {
            int left = Math.max(0, (int) Math.floor(box.x / STEP) + 1);
            int bottom = Math.max(0, (int) Math.floor(box.y / STEP) + 1);
            for (int y = bottom; y < rows && y * STEP < box.y + box.height; y++) {
                for (int x = left; x < columns && x * STEP < box.x + box.width; x++) {
                    blocked[y * columns + x] = true;
                }
            }
        }
    }

    public void target(Vector2 hero) {
        goal.set(hero);
        if (revision != map.revision) rebuild();
        int cell = nearest(hero.x, hero.y);
        if (cell == root || cell < 0) return;
        root = cell;
        Arrays.fill(next, -1);
        next[root] = root;
        queue[0] = root;
        int count = 1;
        for (int i = 0; i < count; i++) {
            int current = queue[i];
            for (int offset : offsets) {
                int neighbor = current + offset;
                if (!blocked[neighbor] && next[neighbor] == -1) {
                    next[neighbor] = current;
                    queue[count++] = neighbor;
                }
            }
        }
    }

    public boolean reachable(float x, float y) {
        if (revision >= 0 && revision != map.revision) target(goal);
        if (root == -1 || !map.inBounds(x, y)) return false;
        int cell = nearest(x, y);
        return cell >= 0 && next[cell] != -1;
    }

    public void steer(Vector2 from, Vector2 out) {
        if (revision >= 0 && revision != map.revision) target(goal);
        if (clear(from.x, from.y, goal.x, goal.y)) {
            out.set(goal).sub(from).nor();
            return;
        }
        int cell = nearest(from.x, from.y);
        if (cell < 0 || root == -1 || next[cell] < 0) {
            out.setZero();
            return;
        }
        // Skip visible waypoints to round corners without cutting through walls.
        for (int i = 0; i < 6 && cell != root; i++) {
            int step = next[cell];
            if (!clear(from.x, from.y, x(step), y(step))) {
                if (i > 0) break;
                // Slide into tight turns. A small lateral bias keeps us from
                // approaching an obstacle's edge asymptotically.
                out.set(x(step) - from.x, y(step) - from.y);
                if (x(step) == x(cell)) out.x += Math.signum(out.x);
                else out.y += Math.signum(out.y);
                out.nor();
                return;
            }
            cell = step;
        }
        out.set(x(cell) - from.x, y(cell) - from.y).nor();
    }

    private int x(int cell) { return cell % columns * STEP; }
    private int y(int cell) { return cell / columns * STEP; }

    private int nearest(float px, float py) {
        int col = Math.round(px / STEP);
        int row = Math.round(py / STEP);
        int best = -1;
        float distance = Float.MAX_VALUE;
        for (int y = Math.max(1, row - 1); y <= Math.min(row + 1, rows - 2); y++) {
            for (int x = Math.max(1, col - 1); x <= Math.min(col + 1, columns - 2); x++) {
                int cell = y * columns + x;
                if (blocked[cell]) continue;
                float d = Vector2.dst2(px, py, x * STEP, y * STEP);
                if (d < distance && clear(px, py, x * STEP, y * STEP)) {
                    best = cell;
                    distance = d;
                }
            }
        }
        return best;
    }

    private boolean clear(float ax, float ay, float bx, float by) {
        float dx = bx - ax, dy = by - ay;
        for (Rectangle box : map.obstacles) {
            if (Math.max(ax, bx) <= box.x || Math.min(ax, bx) >= box.x + box.width
                    || Math.max(ay, by) <= box.y || Math.min(ay, by) >= box.y + box.height) continue;
            // Project the box onto the segment normal. Contacts along an edge are passable.
            float cross = (box.x + box.width / 2 - ax) * dy - (box.y + box.height / 2 - ay) * dx;
            if (Math.abs(cross) * 2 <= Math.abs(dx) * box.height + Math.abs(dy) * box.width) return false;
        }
        return true;
    }
}
