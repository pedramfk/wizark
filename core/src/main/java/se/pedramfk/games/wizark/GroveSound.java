package se.pedramfk.games.wizark;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.TimeUtils;

import java.util.EnumMap;
import java.util.Locale;

final class GroveSound implements Disposable {
    enum Cue { BOLT, DASH, SLAM, BEAM, JUMP, HIT, HURT, COIN, POTION, BUY, WAVE, WIN, LOSE, BOSS, CLEAR, SHIELD }

    private final EnumMap<Cue, Sound> sounds = new EnumMap<>(Cue.class);
    private final long[] lastPlayed = new long[Cue.values().length];
    boolean muted;

    GroveSound() {
        if (Gdx.audio == null || Gdx.files == null) return;
        for (Cue cue : Cue.values()) {
            String path = "audio/" + cue.name().toLowerCase(Locale.ROOT) + ".wav";
            try {
                sounds.put(cue, Gdx.audio.newSound(Gdx.files.internal(path)));
            } catch (GdxRuntimeException e) {
                if (Gdx.app != null) Gdx.app.error("GroveSound", "Could not load " + path, e);
            }
        }
    }

    void play(Cue cue) {
        Sound sound = sounds.get(cue);
        if (muted || sound == null) return;

        // A single slam or cluster of coins can trigger many identical sounds at once.
        long now = TimeUtils.millis();
        if (now - lastPlayed[cue.ordinal()] < 55L) return;
        lastPlayed[cue.ordinal()] = now;
        sound.play(0.7f);
    }

    @Override
    public void dispose() {
        for (Sound sound : sounds.values()) sound.dispose();
        sounds.clear();
    }
}
