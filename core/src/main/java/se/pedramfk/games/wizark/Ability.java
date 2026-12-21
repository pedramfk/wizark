package se.pedramfk.games.wizark;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.math.Vector2;
import se.pedramfk.games.wizark.Gamepad.Action;

/** Spell definitions in hotbar order. Casting, input and both HUDs share these rules. */
public enum Ability {

    BOLT(7, 0.32f, Action.STRIKE, Action.STRIKE_ALT, Keys.Q, Keys.J, Upgrade.WIDE, Animation.STRIKE, 1) {
        @Override String title(Hero hero) { return hero == Hero.TEMPEST ? "Arc" : label; }
        @Override boolean repeats() { return true; }
        @Override int cost(RunState run) { return mana + run.level(mastery); }
        @Override void start(Fighter caster, Vector2 aim, boolean followStrike) { caster.strike(aim); }
    },

    DASH(15, 1.8f, Action.DASH, Action.DASH_ALT, Keys.SHIFT_LEFT, Keys.K, Upgrade.RAMMING, Animation.DASH, 2) {
        @Override int cost(RunState run) { return run.has(Upgrade.WIND) ? run.effect(Upgrade.WIND) : mana; }
        @Override String title(Hero hero) { return hero == Hero.TEMPEST ? "Surge" : label; }
        @Override float duration(RunState run) {
            return super.duration(run) * (run.hero == Hero.TEMPEST ? 4f / 3 : 1) * (1 - 0.08f * run.level(Upgrade.WIND));
        }
        @Override void start(Fighter caster, Vector2 aim, boolean followStrike) { caster.dash(); }
    },

    SLAM(30, 4f, Action.SLAM, null, Keys.E, Keys.U, Upgrade.QUAKE, Animation.SLAM, 3) {
        @Override String title(Hero hero) { return hero == Hero.TEMPEST ? "Nova" : label; }
        @Override float windup(RunState run) { return 0.22f; }
        @Override void start(Fighter caster, Vector2 aim, boolean followStrike) { caster.beginSlam(aim); }
        @Override void release(Fighter caster) { caster.releaseSlam(); }
    },

    BEAM(42, 5.5f, Action.BEAM, null, Keys.R, Keys.I, Upgrade.CHANNEL, Animation.BEAM, 4) {
        @Override int cost(RunState run) { return run.has(Upgrade.CONDUIT) ? run.effect(Upgrade.CONDUIT) : mana; }
        @Override float windup(RunState run) { return run.hero == Hero.TEMPEST ? Tempest.WARNING : 0.165f; }
        @Override String title(Hero hero) { return hero == Hero.TEMPEST ? "Storm" : label; }
        @Override String title(RunState run) {
            return run.hero == Hero.WIZARD && run.has(mastery) ? mastery.label : title(run.hero);
        }
        @Override void start(Fighter caster, Vector2 aim, boolean followStrike) { caster.beginBeam(aim, followStrike); }
        @Override void release(Fighter caster) { caster.releaseBeam(); }
    };

    public enum Animation { STRIKE, DASH, SLAM, BEAM }

    // Sunray spends mana at the same cadence as its damage ticks.
    static final float CHANNEL_SECONDS = 2.4f;
    static final int CHANNEL_DRAIN = 7, TICKS_PER_SECOND = 5;
    static final float CHANNEL_INTERVAL = 1f / TICKS_PER_SECOND;
    static final int CHANNEL_RATE = CHANNEL_DRAIN * TICKS_PER_SECOND;

    static final Ability[] ALL = values();
    final String label;
    final int mana, primaryKey, partnerKey, lesson;
    final float seconds;
    final Action action, alternate;
    final Upgrade mastery;
    public final Animation animation;

    Ability(int mana, float seconds, Action action, Action alternate, int primaryKey,
            int partnerKey, Upgrade mastery, Animation animation, int lesson) {
        this.label = action.label;
        this.mana = mana;
        this.seconds = seconds;
        this.action = action;
        this.alternate = alternate;
        this.primaryKey = primaryKey;
        this.partnerKey = partnerKey;
        this.mastery = mastery;
        this.animation = animation;
        this.lesson = lesson;
    }

    boolean repeats() { return false; }
    String key() { return primaryKey == Keys.SHIFT_LEFT ? "Shift" : Keys.toString(primaryKey); }
    String title(Hero hero) { return label; }
    String title(RunState run) { return title(run.hero); }

    static String mappingLabel(Action action) {
        for (Ability spell : ALL) {
            if (action != spell.action && action != spell.alternate) continue;
            String name = spell.label;
            String variant = spell.title(Hero.TEMPEST);
            if (!name.equals(variant)) name += " / " + variant;
            return action == spell.alternate ? name + " (alt)" : name;
        }
        return action.label;
    }

    int cost(RunState run) { return mana; }
    float duration(RunState run) { return seconds * (1 - run.effect(Upgrade.HASTE) / 100f); }

    /** Positive windup schedules release on the impact frame after start. */
    float windup(RunState run) { return 0; }
    abstract void start(Fighter caster, Vector2 aim, boolean followStrike);
    void release(Fighter caster) { }

}
