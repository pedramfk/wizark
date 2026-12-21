package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.Vector2;
import se.pedramfk.games.wizark.Battle.Foe;
import se.pedramfk.games.wizark.GroveSound.Cue;

import java.util.ArrayList;

/** Per-caster lightning effects. All hit positions use ground coordinates. */
final class Tempest {
    static final float WARNING = 0.32f, INTERVAL = 0.36f, FLASH = 0.18f;
    static final float SURGE_WIDTH = 11;
    static final float REACH = 315;
    private static final float CHAIN_RANGE = 105;
    private final Fighter caster;
    private final Battle battle;
    private final RunState run;
    final Vector2 chainStart = new Vector2(), chainEnd = new Vector2();
    final Vector2 surgeStart = new Vector2(), surgeEnd = new Vector2();
    final Vector2 center = new Vector2();
    float chainFlash, surgeFlash, stormFlash, warning;
    private float surgeDelay, nextPulse;
    private int pulses;

    Tempest(Fighter caster, Battle battle) {
        this.caster = caster;
        this.battle = battle;
        run = caster.run;
    }

    // Only bolt impacts call this, so the secondary hit cannot bounce back.
    void chain(Foe first, int damage) {
        Foe nearest = null;
        float distance = CHAIN_RANGE * CHAIN_RANGE;
        for (Foe foe : battle.foes) {
            if (foe == first || foe.health <= 0 || foe.summon > 0) continue;
            float gap = first.pos.dst2(foe.pos);
            if (gap < distance) {
                nearest = foe;
                distance = gap;
            }
        }
        if (nearest == null) return;
        chainStart.set(first.pos);
        chainEnd.set(nearest.pos);
        chainFlash = FLASH;
        battle.hit(caster, nearest, Math.max(1, Math.round(damage * 0.35f)));
    }

    void startSurge() {
        if (run.intermission) return;
        surgeStart.set(caster.pos);
        surgeEnd.set(caster.pos);
        surgeDelay = 0.27f;
    }

    // Use the actual path after map collision. One discharge per dash, even when stationary.
    private void discharge() {
        surgeFlash = FLASH;
        int damage = Math.round(run.damage * 0.6f);
        if (battle.versus) {
            Fighter rival = battle.other(caster);
            if (Intersector.distanceSegmentPoint(surgeStart, surgeEnd, rival.pos) < SURGE_WIDTH + 11) {
                rival.hurt(damage, caster);
            }
        }
        for (Foe foe : battle.foes) {
            if (foe.summon <= 0 && foe.health > 0
                    && Intersector.distanceSegmentPoint(surgeStart, surgeEnd, foe.pos) < SURGE_WIDTH + foe.radius()) {
                battle.hit(caster, foe, damage);
            }
        }
    }

    // Lock the ground under the first enemy in the aim lane. Moving away evades later pulses.
    void aimStorm(Vector2 direction) {
        center.set(caster.pos).mulAdd(direction, REACH);
        float nearest = REACH;
        if (battle.versus) {
            Vector2 rival = battle.other(caster).pos;
            if (inLane(rival, direction, 24, nearest)) center.set(rival);
        }
        for (Foe foe : battle.foes) {
            if (foe.health <= 0 || foe.summon > 0 || !inLane(foe.pos, direction, foe.radius() + 16, nearest)) continue;
            center.set(foe.pos);
            nearest = caster.pos.dst(center);
        }
        warning = WARNING;
    }

    private boolean inLane(Vector2 point, Vector2 direction, float width, float range) {
        float dx = point.x - caster.pos.x, dy = point.y - caster.pos.y;
        return dx * dx + dy * dy <= range * range && dx * direction.x + dy * direction.y >= 0
                && Math.abs(dx * direction.y - dy * direction.x) <= width;
    }

    float radius() { return 85 + 6 * run.level(Upgrade.PRISM); }
    boolean active() { return warning > 0 || pulses > 0 || stormFlash > 0; }

    void strikeStorm() {
        warning = 0;
        pulses = 2;
        nextPulse = INTERVAL;
        battle.sound.play(Cue.BEAM);
        pulse();
    }

    private void pulse() {
        stormFlash = FLASH;
        float radius = radius();
        battle.shake = Math.max(battle.shake, 2.2f);
        caster.rumble.pulse(0.3f, 0.10f);
        if (battle.versus) {
            Fighter rival = battle.other(caster);
            if (rival.pos.dst(center) < radius + 11) {
                rival.hurt(Math.round(run.damage * (pulses == 2 ? 1.67f : 0.8f)), caster);
            }
        }
        float power = (1 + run.effect(Upgrade.PRISM) / 100f) * (1 + run.effect(Upgrade.CHANNEL) / 100f);
        int damage = Math.round(run.damage * (4f / 3) * power);
        for (Foe foe : battle.foes) {
            if (foe.health > 0 && foe.summon <= 0 && foe.pos.dst(center) < radius + foe.radius()) {
                caster.magicHit(foe, damage);
            }
        }
        if (battle.treasure != null) {
            for (Vector2 barrel : new ArrayList<>(battle.treasure.state.barrels)) {
                if (center.dst(barrel) < radius + 14) battle.explode(caster, barrel);
            }
        }
    }

    void advance(float dt) {
        chainFlash = Math.max(0, chainFlash - dt);
        surgeFlash = Math.max(0, surgeFlash - dt);
        stormFlash = Math.max(0, stormFlash - dt);
        warning = Math.max(0, warning - dt);
        if (surgeDelay > 0) {
            surgeEnd.set(caster.pos);
            if ((surgeDelay -= dt) <= 0) discharge();
        }
        if (pulses > 0 && (nextPulse -= dt) <= 0) {
            pulses--;
            nextPulse += INTERVAL;
            pulse();
        }
    }

    void reset() {
        chainFlash = surgeDelay = surgeFlash = warning = stormFlash = 0;
        pulses = 0;
    }
}
