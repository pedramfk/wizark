package se.pedramfk.games.wizark;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Json;

/**
 * Separate solo and co-op checkpoints. Combat resumes at wave start, breaks resume in place.
 */
final class GroveSave {

    private static final String KEY = "checkpoint-v1";
    private static final String COOP_KEY = "checkpoint-coop-v1";
    private static final String DIFFICULTY_KEY = "new-game-difficulty";
    private static final String SOLO_HERO_KEY = "new-solo-hero";

    static final class Checkpoint {

        RunState run, partner;
        GroveTreasure.State props, otherLevelProps;
        Vector2 position, partnerPosition;

        static Checkpoint capture(Battle battle) {

            Checkpoint saved = new Checkpoint();
            saved.run = battle.run;
            saved.position = battle.fighters[0].pos;
            if (battle.multiplayer()) {
                saved.partner = battle.fighters[1].run;
                saved.partnerPosition = battle.fighters[1].pos;
            }
            saved.props = battle.treasure.state;
            saved.otherLevelProps = battle.otherLevelProps;
            return saved;

        }

        /** The run travels with the party. Keys, looted coins and barrels stay in their own map. */
        static Checkpoint crossWaygate(Battle battle) {
            if (battle.versus || battle.run.tutorial || !battle.run.waygateOpen()
                    || battle.run.mode != RunState.Mode.REST) return null;
            Checkpoint arrival = capture(battle);
            for (Fighter fighter : battle.fighters) fighter.run.level = 3 - fighter.run.level;
            arrival.position = arrival.partnerPosition = null;
            arrival.props = battle.otherLevelProps;
            arrival.otherLevelProps = battle.treasure.state;
            return arrival;
        }
    }

    private final Preferences preferences;
    private final Json json = new Json();

    GroveSave(Preferences preferences) {
        this.preferences = preferences;
        json.setTypeName(null);
        json.setUsePrototypes(false);
    }

    Hero newSoloHero() {
        String saved = preferences.getString(SOLO_HERO_KEY, "");
        for (Hero hero : Hero.values()) {
            if (hero.name().equals(saved)) return hero;
        }
        return Hero.WIZARD;
    }

    void setNewSoloHero(Hero hero) {
        preferences.putString(SOLO_HERO_KEY, hero.name());
        preferences.flush();
    }

    Difficulty newGameDifficulty() {
        String saved = preferences.getString(DIFFICULTY_KEY, "");
        for (Difficulty difficulty : Difficulty.ALL) {
            if (difficulty.name().equals(saved)) return difficulty;
        }
        return Difficulty.NORMAL;
    }

    void setNewGameDifficulty(Difficulty difficulty) {
        preferences.putString(DIFFICULTY_KEY, difficulty.name());
        preferences.flush();
    }

    String summary(boolean coop) {
        return summary(read(coop));
    }

    static String summary(Checkpoint checkpoint) {
        if (checkpoint == null) return null;
        String progress = "Wave " + checkpoint.run.wave + "  /  " + checkpoint.run.difficulty.label;
        return checkpoint.partner != null ? progress : checkpoint.run.hero.label + "  /  " + progress;
    }

    Checkpoint read(boolean coop) {
        String data = preferences.getString(coop ? COOP_KEY : KEY, "");
        if (data.isEmpty()) return null;
        try {
            Checkpoint saved = json.fromJson(Checkpoint.class, data);
            if (saved.run == null || saved.props == null || saved.position == null
                    || saved.run.wave < 1 || saved.run.health <= 0) return null;
            if (coop && (saved.partner == null || saved.partnerPosition == null || saved.partner.health <= 0
                    || saved.partner.wave != saved.run.wave || saved.partner.intermission != saved.run.intermission)) return null;
            if (saved.run.level < 1 || saved.run.level > 2 || (coop && saved.partner.level != saved.run.level)) return null;
            saved.run.restoreProgress();
            if (coop) saved.partner.restoreProgress();
            return saved;
        } catch (RuntimeException error) {
            Gdx.app.error("Wizark", "Could not read the saved run", error);
            return null;
        }
    }

    void write(Battle battle) {
        if (battle.run.tutorial || battle.versus) return;
        Checkpoint saved = Checkpoint.capture(battle);
        try {
            preferences.putString(battle.multiplayer() ? COOP_KEY : KEY, json.toJson(saved));
            preferences.flush();
        } catch (RuntimeException error) {
            battle.run.notice("Could not save your checkpoint");
            Gdx.app.error("Wizark", "Could not save the run", error);
        }
    }

}
