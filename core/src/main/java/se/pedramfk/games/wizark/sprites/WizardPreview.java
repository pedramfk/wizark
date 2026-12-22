package se.pedramfk.games.wizark.sprites;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.Disposable;
import se.pedramfk.games.wizark.Hero;
import se.pedramfk.games.wizark.Upgrade;

import static se.pedramfk.games.wizark.sprites.Player.FRAME_SIZE;

/** A single idle strip for hero selection and the Camp fitting room. Never touches the player's equipment. */
public final class WizardPreview implements Disposable {
    private final float[] durations = WizardPalette.durations("idle");
    private Texture idle;
    private Upgrade robe, staff;
    private Hero hero;
    private float time;

    public void draw(SpriteBatch batch, Hero hero, Upgrade robe, Upgrade staff, float centerX, float centerY) {
        draw(batch, hero, robe, staff, centerX, centerY, 2);
    }

    public void draw(SpriteBatch batch, Hero hero, Upgrade robe, Upgrade staff, float centerX, float centerY, float scale) {
        if (idle == null || this.hero != hero || this.robe != robe || this.staff != staff) {
            dispose();
            idle = new WizardPalette(robe, staff, hero).load("idle", "S");
            this.hero = hero;
            this.robe = robe;
            this.staff = staff;
        }
        time += Gdx.graphics.getDeltaTime();
        int frame = Player.getFrameAtTime(time, durations);
        // The idle sprite's visible center is 57 px above the bottom of its 96 px cell.
        batch.setColor(Color.WHITE);
        float size = FRAME_SIZE * scale;
        batch.draw(idle, centerX - size / 2, centerY - 57 * scale, size, size,
                frame * FRAME_SIZE, 0, FRAME_SIZE, FRAME_SIZE, false, false);
    }

    @Override public void dispose() {
        if (idle != null) idle.dispose();
        idle = null;
    }
}
