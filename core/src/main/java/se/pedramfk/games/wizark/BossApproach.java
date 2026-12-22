package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import se.pedramfk.games.wizark.Battle.Foe;
import se.pedramfk.games.wizark.GroveArt.Icon;
import se.pedramfk.games.wizark.sprites.GrovePaths;

/** A boss commits to the same ground path the player sees during the windup. */
final class BossApproach {
    static final int STEPS = 48;
    private static final float MAX_RANGE = 480;
    private final Icon kind;
    final Vector2[] path = new Vector2[STEPS + 1];
    private final Vector2 direction = new Vector2(), next = new Vector2();
    private final float[] strides = new float[STEPS + 1];
    private float cooldown, duration, warning;
    private int side = 1;
    float windup, progress;
    boolean active;

    BossApproach(Icon kind) {
        this.kind = kind;
        for (int i = 0; i <= STEPS; i++) path[i] = new Vector2();
    }

    void updateCooldown(Foe foe, float dt) {
        cooldown = Math.max(0, cooldown - dt);
        if (active && (foe.stun > 0 || foe.rootTime > 0)) finish(foe);
    }

    boolean advance(Battle battle, Foe foe, Fighter target, float distance, float dt) {
        if (!active) {
            if (distance <= 216 || cooldown > 0 || foe.rootTime > 0) return false;
            if (!plan(battle, foe, target, distance)) {
                cooldown = 0.5f;
                return false;
            }
            active = true;
            progress = 0;
            warning = foe.enraged() ? 0.52f : 0.72f;
            windup = warning;
            return true;
        }

        if (windup > 0) {
            windup -= dt;
            if (windup > 0) return true;
            dt = -windup;
            windup = 0;
        }
        // Visit every bend even on a long frame. A newly placed wall can cut a move short.
        float end = Math.min(1, progress + dt * (1 - foe.slowAmount) / duration);
        for (int i = (int) (progress * STEPS); progress < end && i < STEPS; i++) {
            float t = Math.min(end, (i + 1f) / STEPS);
            next.set(path[i]).lerp(path[i + 1], t * STEPS - i);
            if (!target.paths.clear(foe.pos, next)) {
                finish(foe);
                return true;
            }
            foe.pos.set(next);
            progress = t;
        }
        if (progress >= 1) finish(foe);
        return true;
    }

    private void finish(Foe foe) {
        active = false;
        cooldown = foe.enraged() ? 2.4f : 3.2f;
        foe.attack = Math.max(foe.attack, 0.35f);
    }

    float warningFraction() { return windup / warning; }

    float height() {
        if (!active || windup > 0) return 0;
        switch (kind) {
            case STORM_OWL: return 34 * MathUtils.sin(progress * MathUtils.PI);
            case WARDEN: return 4 * 72 * progress * (1 - progress);
            case SWAMPY: return 26 * Math.abs(MathUtils.sin(progress * MathUtils.PI * 3));
            default: return 0;
        }
    }

    private boolean plan(Battle battle, Foe foe, Fighter target, float distance) {
        path[0].set(foe.pos);
        direction.set(target.pos).sub(foe.pos).nor();
        float length = Math.min(MAX_RANGE, distance);
        side = -side;
        // Try the opposite flank, then a tighter turn, before routing around scenery.
        if (!trace(target.paths, length, side) && !trace(target.paths, length, -side)
                && !trace(target.paths, length, side * 0.45f) && !trace(target.paths, length, -side * 0.45f)
                && !detour(battle, target, length)) return false;
        float speed = kind == Icon.SUN_SCORPION ? 575 : kind == Icon.BELLMAW ? 255 : 355;
        duration = Math.max(0.7f, length / battle.run.difficulty.speed(speed));
        return true;
    }

    private boolean trace(GrovePaths paths, float length, float flank) {
        for (int i = 1; i <= STEPS; i++) {
            sample(length, (float) i / STEPS, next);
            float lateral = next.y * flank;
            path[i].set(path[0]).mulAdd(direction, next.x).add(-direction.y * lateral, direction.x * lateral);
            if (!paths.clear(path[i - 1], path[i])) return false;
        }
        return true;
    }

    // Follow the navigation field with the same bursts, hops and pauses as the open route.
    // Freeze the entire detour before the warning so moving away can still evade it.
    private boolean detour(Battle battle, Fighter target, float length) {
        float total = 0;
        direction.setZero();
        for (int i = 1; i <= STEPS; i++) {
            sample(length, (float) i / STEPS, next);
            strides[i] = next.dst(direction);
            total += strides[i];
            direction.set(next);
        }
        float pace = Math.min(1, MAX_RANGE / total);
        for (int i = 1; i <= STEPS; i++) {
            Vector2 from = path[i - 1];
            Vector2 point = path[i].set(from);
            for (float left = strides[i] * pace; left > 0; left -= 6) {
                target.paths.steer(point, direction);
                float step = Math.min(Math.min(6, left), point.dst(target.pos));
                next.set(point);
                battle.collisions.move(next, direction.scl(step));
                if (!target.paths.clear(from, next)) break;
                point.set(next);
            }
        }
        return path[0].dst2(path[STEPS]) >= 32 * 32;
    }

    // Local x follows the locked bearing. Local y crosses it.
    private void sample(float length, float t, Vector2 out) {
        float forward = length * t, lateral = 0;
        switch (kind) {
            case BRIAR_KING:
                // Pull against two roots, with a pause to dodge the second tug.
                forward = (length - 35) * (t < 0.5f ? Math.min(t * 1.5f, 0.5f)
                        : 0.5f + 0.5f * (1 - 4 * (1 - t) * (1 - t)));
                break;
            case STORM_OWL:
                lateral = 98 * MathUtils.sin(MathUtils.PI * t);
                forward += 38 * t;
                break;
            case SUN_SCORPION:
                forward += 60 * t;
                break;
            case FROST_QUEEN:
                // Skate over the center line and finish at casting distance.
                lateral = 58 * MathUtils.sin(MathUtils.PI2 * t);
                forward -= 78 * t;
                break;
            case WARDEN:
                // One high leap, with a slower takeoff and landing.
                forward *= t * (3 - 2 * t);
                break;
            case WALLCHY:
                // Two perpendicular legs with a stop at the corner.
                float leg = t < 0.5f ? Math.min(0.5f, t * 1.25f) : t;
                forward = (length - 55) * leg;
                lateral = (length - 55) * Math.min(leg, 1 - leg);
                break;
            case SWAMPY:
                // Three hops that alternate sides of the trail.
                lateral = 40 * MathUtils.sin(3 * MathUtils.PI * t);
                break;
            case MORLO:
                forward = (length - 70) * t * t;
                break;
            case TORRO:
                // Ricochet between opposite flanks before braking to fire.
                lateral = 72 * (t < 0.25f ? 4 * t : t < 0.75f ? 2 - 4 * t : 4 * t - 4);
                forward -= 95 * t;
                break;
            case BELLMAW:
                // Advance in three sharp beats, stopping between them.
                float beat = t * 3;
                forward = (length - 48) * (MathUtils.floor(beat) + Math.min(1, (beat % 1) * 1.65f)) / 3;
                break;
            case ASTRALIS:
                float angle = t * MathUtils.PI * 0.8f;
                float radius = length * (1 - t) + 52 * t;
                forward = length - radius * MathUtils.cos(angle);
                lateral = radius * MathUtils.sin(angle);
                break;
            case ECLIPSE:
                // Draw back, then cross the target and hook back from the far side.
                if (t < 0.2f) forward = -135 * t;
                else if (t < 0.8f) forward = -27 + (length + 85) * (t - 0.2f) / 0.6f;
                else {
                    float turn = (t - 0.8f) * MathUtils.PI * 2.5f;
                    forward = length + 58 * MathUtils.cos(turn);
                    lateral = 58 * MathUtils.sin(turn);
                }
                break;
            default: throw new IllegalStateException("No approach for " + kind);
        }
        out.set(forward, lateral);
    }
}
