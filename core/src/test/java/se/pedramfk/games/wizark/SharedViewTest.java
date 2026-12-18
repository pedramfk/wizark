package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.Vector2;
import org.junit.Test;

import static org.junit.Assert.*;

public class SharedViewTest {
    @Test public void keepsBothWizardsBetweenHudPanelsAtEdgesAndDuringZoom() {
        SharedView view = new SharedView();
        Vector2[] points = {new Vector2(6, 4), new Vector2(1786, 1660), new Vector2(1786, 4),
                new Vector2(6, 1660), new Vector2(896, 832), new Vector2(706, 497)};
        for (float aspect : new float[]{0.75f, 4f / 3, 1.6f, 16f / 9, 2.4f}) {
            float width = Math.max(736, 520 * aspect), height = width / aspect;
            for (Vector2 a : points) {
                for (Vector2 b : points) {
                    view.frame(a, b, width, height, 1792, 1664, 0.05f);
                    float w = width * view.zoom, h = height * view.zoom;
                    for (Vector2 pos : new Vector2[]{a, b}) {
                        assertTrue(Math.abs(pos.x - view.x) + 63 <= w / 2);
                        assertTrue(pos.y - view.y + 85 <= h * 0.32f);
                        assertTrue(view.y - pos.y + 19 <= h * 0.30f);
                    }
                }
            }
        }
        view.frame(points[0], points[1], 736, 520, 1792, 1664, 0);
        assertTrue(view.zoom > 1);
        for (int i = 0; i < 80; i++) view.frame(points[0], points[0], 736, 520, 1792, 1664, 0.05f);
        assertEquals(1, view.zoom, 0.001f);
    }
}
