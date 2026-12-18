package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;

/** Frame both wizards, including the space occupied by overhead tags and the HUD. */
final class SharedView {
    float x, y, zoom = 1;

    void frame(Vector2 a, Vector2 b, float width, float height, float mapWidth, float mapHeight, float dt) {
        float left = Math.min(a.x, b.x), right = Math.max(a.x, b.x);
        float bottom = Math.min(a.y, b.y), top = Math.max(a.y, b.y);
        // Keep 18% clear above and 20% below at every resolution, plus world-space sprite and shake margins.
        float fit = Math.max((right - left + 128) / width, (top - bottom + 106) / (height * 0.62f));
        float target = Math.max(1, fit);
        // A dash must never outrun the camera. Ease back in as the wizards regroup.
        zoom = Math.max(target, MathUtils.lerp(zoom, target, Math.min(1, 5 * dt)));
        float w = width * zoom, h = height * zoom;
        x = center(left - 64, right + 64, w, mapWidth);
        y = center(bottom - 20 - 0.20f * h, top + 86 + 0.18f * h, h, mapHeight);
    }

    private float center(float min, float max, float size, float mapSize) {
        float middle = (min + max) / 2, half = size / 2;
        float bounded = size >= mapSize ? mapSize / 2 : MathUtils.clamp(middle, half, mapSize - half);
        return MathUtils.clamp(bounded, max - half, min + half);
    }
}
