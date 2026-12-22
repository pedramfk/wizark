package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import se.pedramfk.games.wizark.Battle.Foe;
import se.pedramfk.games.wizark.GroveSound.Cue;

import java.util.ArrayList;

/** Per-caster lightning effects. All hit positions use ground coordinates. */
final class Tempest extends GroundAim {
    static final float WARNING = 0.32f, INTERVAL = 0.36f, FLASH = 0.18f;
    static final int SURGE_WIDTH = 11;
    static final float REACH = 315;
    private static final float BURN_INTERVAL = 0.5f;
    private static final float CHAIN_RANGE = 105;
    private static final float REPULSE_DISTANCE = 12;
    private final Vector2 push = new Vector2();
    final Vector2 chainStart = new Vector2(), chainEnd = new Vector2();
    final Vector2 surgeStart = new Vector2(), surgeEnd = new Vector2();
    float chainFlash, surgeFlash, stormFlash, warning;
    int burnRadius;
    final ArrayList<Burn> burns = new ArrayList<>();
    private float surgeDelay, nextPulse;
    private int pulses;

    Tempest(Fighter caster, Battle battle) {
        super(caster, battle);
    }

    // Choose the chain target before Repulse can move either enemy out of range.
    void arcHit(Foe first, int damage) {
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
        if (nearest != null) {
            chainStart.set(first.pos);
            chainEnd.set(nearest.pos);
            chainFlash = FLASH;
            battle.hit(caster, nearest, Math.max(1, Math.round(damage * 0.35f)));
        }
        repel(first);
        if (nearest != null) repel(nearest);
    }

    private void repel(Foe foe) {
        // Keep committed attack paths and their warnings aligned.
        if (foe.health <= 0 || foe.rootTime > 0 || foe.castTime > 0 || foe.windup > 0 || foe.charge > 0
                || foe == battle.attacks.draining || (foe.approach != null && foe.approach.active)) return;
        repel(foe.pos, foe.boss);
    }

    void repel(Fighter rival) {
        if (rival.alive() && rival.run.rootTime <= 0) repel(rival.pos, true);
    }

    private void repel(Vector2 target, boolean resistant) {
        int chance = run.effect(Upgrade.REPULSE);
        if (chance == 0 || MathUtils.random(99) >= chance) return;
        push.set(target).sub(caster.pos).setLength(resistant ? REPULSE_DISTANCE / 2 : REPULSE_DISTANCE);
        battle.collisions.move(target, push);
    }

    void startSurge() {
        if (run.intermission) return;
        surgeStart.set(caster.pos);
        surgeEnd.set(caster.pos);
        surgeDelay = 0.27f;
    }

    static int burnRadiusForRank(int rank) {
        return rank == 0 ? 0 : SURGE_WIDTH + 10 * (rank - 1);
    }

    static final class Burn {
        final Vector2 pos;
        final Foe foe; // A duel always has a single rival instead of a foe.
        int ticks;
        float next = BURN_INTERVAL;

        Burn(Vector2 pos, Foe foe, int ticks) {
            this.pos = pos;
            this.foe = foe;
            this.ticks = ticks;
        }

        float fade() {
            return Math.min(1, (ticks - 1) * BURN_INTERVAL + next);
        }
    }

    private void ignite(Vector2 pos, Foe foe) {
        int ticks = run.effect(Upgrade.BURN);
        for (Burn burn : burns) {
            // Refresh this caster's burn without postponing the next tick.
            if (burn.foe == foe) {
                burn.ticks = ticks;
                return;
            }
        }
        burns.add(new Burn(pos, foe, ticks));
    }

    private void advanceBurns(float dt) {
        for (int i = burns.size() - 1; i >= 0; i--) {
            Burn burn = burns.get(i);
            Fighter rival = burn.foe == null ? battle.other(caster) : null;
            burn.next -= dt;
            while (burn.ticks > 0 && burn.next <= 0) {
                // Lose one point of damage per tick until the fire goes out.
                if (rival != null) rival.hurt(burn.ticks, caster, true);
                else battle.hit(caster, burn.foe, burn.ticks, true);
                burn.ticks--;
                burn.next += BURN_INTERVAL;
            }
            if (burn.ticks == 0 || (rival != null ? !rival.alive() : burn.foe.health <= 0)) burns.remove(i);
        }
    }

    // Both effects use the actual path after map collision. Only the burn widens.
    private void discharge() {
        surgeFlash = FLASH;
        int damage = Math.round(run.damage * 0.6f);
        burnRadius = burnRadiusForRank(run.level(Upgrade.BURN));
        if (battle.versus) {
            Fighter rival = battle.other(caster);
            for (Tower tower : battle.towers) {
                if (tower.owner != caster && Intersector.distanceSegmentPoint(surgeStart, surgeEnd, tower.pos)
                        < SURGE_WIDTH + Tower.RADIUS) tower.hit(damage);
            }
            float gap = Intersector.distanceSegmentPoint(surgeStart, surgeEnd, rival.pos) - 11;
            boolean hit = gap < SURGE_WIDTH ? rival.hurt(damage, caster)
                    : gap < burnRadius && !rival.blocksHit();
            if (hit && burnRadius > 0 && rival.alive()) ignite(rival.pos, null);
        }
        for (Foe foe : battle.foes) {
            if (foe.summon > 0 || foe.health <= 0) continue;
            float gap = Intersector.distanceSegmentPoint(surgeStart, surgeEnd, foe.pos) - foe.radius();
            if (gap < SURGE_WIDTH) battle.hit(caster, foe, damage);
            if (burnRadius > 0 && gap < burnRadius && foe.health > 0) ignite(foe.pos, foe);
        }
    }

    @Override void initialTarget(Vector2 direction) {
        super.initialTarget(direction);
        if (input.isZero()) targetInLane(direction);
    }

    void aimStorm(Vector2 direction) {
        // Direct casts (including the mirror) still pick a target in the aim lane.
        if (!aiming) {
            center.set(caster.pos).mulAdd(direction, reach());
            targetInLane(direction);
        }
        aiming = false;
        warning = WARNING;
    }

    private void targetInLane(Vector2 direction) {
        float nearest = reach();
        if (battle.versus) {
            Vector2 rival = battle.other(caster).pos;
            if (inLane(rival, direction, 24, nearest)) center.set(rival);
        }
        for (Foe foe : battle.foes) {
            if (foe.health <= 0 || foe.summon > 0 || !inLane(foe.pos, direction, foe.radius() + 16, nearest)) continue;
            center.set(foe.pos);
            nearest = caster.pos.dst(center);
        }
    }

    private boolean inLane(Vector2 point, Vector2 direction, float width, float range) {
        float dx = point.x - caster.pos.x, dy = point.y - caster.pos.y;
        return dx * dx + dy * dy <= range * range && dx * direction.x + dy * direction.y >= 0
                && Math.abs(dx * direction.y - dy * direction.x) <= width;
    }

    float reach() { return REACH + run.effect(Upgrade.HORIZON); }
    float radius() { return 85 + 6 * run.level(Upgrade.PRISM); }
    boolean active() { return warning > 0 || pulses > 0 || stormFlash > 0; }
    @Override boolean visible() { return aiming || active(); }

    void strikeStorm() {
        warning = 0;
        pulses = run.has(Upgrade.DOWNPOUR) ? run.effect(Upgrade.DOWNPOUR) - 1 : 2;
        nextPulse = INTERVAL;
        battle.sound.play(Cue.BEAM);
        pulse(true);
    }

    private void pulse(boolean first) {
        stormFlash = FLASH;
        float radius = radius();
        battle.shake = Math.max(battle.shake, 2.2f);
        caster.rumble.pulse(0.3f, 0.10f);
        float power = caster.spellMultiplier(run.effect(Upgrade.CHANNEL), run.effect(Upgrade.THUNDER));
        if (battle.versus) {
            Fighter rival = battle.other(caster);
            int damage = Math.round(run.damage * (first ? 1.4f : 0.63f) * power);
            battle.hitTowers(caster, center, radius, damage);
            if (rival.pos.dst(center) < radius + 11) {
                caster.magicHit(rival, damage);
            }
        }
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
        advanceBurns(dt);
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
            pulse(false);
        }
    }

    void reset() {
        burns.clear();
        burnRadius = 0;
        cancel();
        chainFlash = surgeDelay = surgeFlash = warning = stormFlash = 0;
        pulses = 0;
    }
}
