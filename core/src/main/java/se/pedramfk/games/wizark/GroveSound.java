package se.pedramfk.games.wizark;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.TimeUtils;

import java.util.EnumMap;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

final class GroveSound implements Disposable {
    enum Cue {
        BOLT(true), DASH(true), SLAM(true), BEAM(true), HIT(true), HURT(true), SHIELD(true),
        JUMP, COIN, POTION, BUY, WAVE, WIN, LOSE, BOSS, CLEAR, CHANNEL;

        final boolean varyPitch;

        Cue() {
            this(false);
        }

        Cue(boolean varyPitch) {
            this.varyPitch = varyPitch;
        }
    }

    private final EnumMap<Cue, Sound> sounds = new EnumMap<>(Cue.class);
    private final long[] lastPlayed = new long[Cue.values().length];
    boolean muted;
    private long channelId = -1;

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

    void channel(boolean active) {
        Sound beam = sounds.get(Cue.CHANNEL);
        if (beam == null) return;
        if (active && !muted) {
            if (channelId == -1) {
                float pitch = (float) ThreadLocalRandom.current().nextDouble(0.96, 1.04);
                channelId = beam.loop(0.60f, pitch, 0f);
            }
        } else if (channelId != -1) {
            beam.stop(channelId);
            channelId = -1;
        }
    }

    void play(Cue cue) {
        Sound sound = sounds.get(cue);
        if (muted || sound == null) return;

        // A single slam or cluster of coins can trigger many identical sounds at once.
        long now = TimeUtils.millis();
        if (now - lastPlayed[cue.ordinal()] < 55L) return;
        lastPlayed[cue.ordinal()] = now;
        float pitch = cue.varyPitch ? (float) ThreadLocalRandom.current().nextDouble(0.88, 1.12) : 1f;
        sound.play(0.7f, pitch, 0f);
    }

    @Override
    public void dispose() {
        channel(false);
        for (Sound sound : sounds.values()) sound.dispose();
        sounds.clear();
    }
}
