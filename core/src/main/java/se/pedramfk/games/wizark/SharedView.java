package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;

/** Frame both wizards, including the space occupied by overhead tags and the HUD. */
final class SharedView {
    float x, y, zoom = 1;
    private static final float SIDE = 64, BELOW = 20, ABOVE = 86;

    void frame(Fighter[] fighters, float width, float height, float mapWidth, float mapHeight, float dt) {
        Vector2 a = fighters[0].pos, b = fighters[fighters.length - 1].pos;
        float left = Math.min(a.x, b.x) - SIDE, right = Math.max(a.x, b.x) + SIDE;
        float bottom = Math.min(a.y, b.y) - BELOW, top = Math.max(a.y, b.y) + ABOVE;
        for (Fighter fighter : fighters) {
            GroundAim spell = fighter.placement;
            if (spell == null || !spell.visible()) continue;
            float radius = spell.radius() + 6;
            left = Math.min(left, spell.center.x - radius);
            bottom = Math.min(bottom, spell.center.y - radius);
            right = Math.max(right, spell.center.x + radius);
            top = Math.max(top, spell.center.y + radius);
        }
        fit(left, right, bottom, top, width, height, mapWidth, mapHeight, dt);
    }

    void frame(Vector2 a, Vector2 b, float width, float height, float mapWidth, float mapHeight, float dt) {
        fit(Math.min(a.x, b.x) - SIDE, Math.max(a.x, b.x) + SIDE,
                Math.min(a.y, b.y) - BELOW, Math.max(a.y, b.y) + ABOVE, width, height, mapWidth, mapHeight, dt);
    }

    private void fit(float left, float right, float bottom, float top, float width, float height,
                     float mapWidth, float mapHeight, float dt) {
        // Keep 18% clear above and 20% below at every resolution, plus world-space sprite and shake margins.
        float fit = Math.max((right - left) / width, (top - bottom) / (height * 0.62f));
        float target = Math.max(1, fit);
        // A dash must never outrun the camera. Ease back in as the wizards regroup.
        zoom = Math.max(target, MathUtils.lerp(zoom, target, Math.min(1, 5 * dt)));
        float w = width * zoom, h = height * zoom;
        x = center(left, right, w, mapWidth);
        y = center(bottom - 0.20f * h, top + 0.18f * h, h, mapHeight);
    }

    private float center(float min, float max, float size, float mapSize) {
        float middle = (min + max) / 2, half = size / 2;
        float bounded = size >= mapSize ? mapSize / 2 : MathUtils.clamp(middle, half, mapSize - half);
        return MathUtils.clamp(bounded, max - half, min + half);
    }
}
