package se.pedramfk.games.wizark;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Json;
import se.pedramfk.games.wizark.RunState.Mode;

/** A single local checkpoint. Combat resumes at wave start, breaks resume in place. */
final class GroveSave {
    private static final String KEY = "checkpoint-v1";

    static final class Checkpoint {
        RunState run;
        GroveTreasure.State props;
        Vector2 position;
    }

    private final Preferences preferences;
    private final Json json = new Json();

    GroveSave(Preferences preferences) {
        this.preferences = preferences;
        json.setTypeName(null);
        json.setUsePrototypes(false);
    }

    Checkpoint read() {
        String data = preferences.getString(KEY, "");
        if (data.isEmpty()) return null;
        try {
            Checkpoint saved = json.fromJson(Checkpoint.class, data);
            if (saved.run == null || saved.props == null || saved.position == null
                    || saved.run.wave < 1 || saved.run.health <= 0) return null;
            if (saved.run.intermission && saved.run.mode != Mode.WON) saved.run.mode = Mode.REST;
            return saved;
        } catch (RuntimeException error) {
            Gdx.app.error("Wizark", "Could not read the saved run", error);
            return null;
        }
    }

    void write(Battle battle) {
        if (battle.run.tutorial) return;
        Checkpoint saved = new Checkpoint();
        saved.run = battle.run;
        saved.position = battle.hero;
        saved.props = battle.treasure.state;
        try {
            preferences.putString(KEY, json.toJson(saved));
            preferences.flush();
        } catch (RuntimeException error) {
            battle.run.notice("Could not save your checkpoint");
            Gdx.app.error("Wizark", "Could not save the run", error);
        }
    }
}
