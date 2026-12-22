package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.Vector2;
import se.pedramfk.games.wizark.Battle.Foe;
import se.pedramfk.games.wizark.GroveSound.Cue;

import java.util.HashSet;
import java.util.Set;

import static se.pedramfk.games.wizark.Upgrade.*;

/** Bastion's charge follows the traversed ground, independently of the dash animation. */
final class Bastion extends GroundAim {
    static final float IMPACT_TIME = 0.32f;
    private static final float RAM_SPEED = 365;
    private static final int TOWER_LIMIT = 2;
    final Vector2 direction = new Vector2(), start = new Vector2(), impact = new Vector2();
    private final Vector2 previous = new Vector2(), delta = new Vector2();
    private final Set<Foe> struck = new HashSet<>();
    private final Set<Tower> struckTowers = new HashSet<>();
    private boolean struckRival;
    private int damage;
    float remaining, flash;

    Bastion(Fighter caster, Battle battle) {
        super(caster, battle);
    }

    float distance() { return 170 + run.effect(MOMENTUM); }
    float width() { return 15 + run.effect(WIDE); }
    float impactRadius() { return 54 + run.effect(AFTERSHOCK); }
    boolean ramming() { return remaining > 0; }

    void startRam(Vector2 aim, int power) {
        start.set(caster.pos);
        direction.set(aim).nor();
        if (direction.isZero()) direction.set(1, 0);
        remaining = distance();
        damage = Math.round(power * 0.8f * (run.frenzy > 0 ? 1.5f : 1f));
        struck.clear();
        struckTowers.clear();
        struckRival = false;
        battle.sound.play(Cue.DASH);
    }

    void advance(float dt) {
        flash = Math.max(0, flash - dt);
        if (!ramming()) return;
        if (run.rootTime > 0) {
            finishRam();
            return;
        }
        // Short segments avoid hitting through corners, including on long frames.
        float travel = Math.min(remaining, RAM_SPEED * dt);
        while (travel > 0) {
            float step = Math.min(8, travel);
            previous.set(caster.pos);
            battle.collisions.move(caster.pos, delta.set(direction).scl(step));
            sweep();
            if (previous.dst(caster.pos) < step - 0.01f || step >= remaining) {
                finishRam();
                return;
            }
            travel -= step;
            remaining -= step;
        }
    }

    private boolean crosses(Vector2 pos, float radius) {
        return Intersector.distanceSegmentPoint(previous, caster.pos, pos) <= width() + radius;
    }

    private void shove(Vector2 pos, boolean heavy) {
        float side = direction.x * (pos.y - previous.y) - direction.y * (pos.x - previous.x);
        delta.set(-direction.y, direction.x).scl((side < 0 ? -1 : 1) * (heavy ? 14 : 32));
        battle.collisions.move(pos, delta);
    }

    private void sweep() {
        for (Foe foe : battle.foes) {
            if (foe.summon > 0 || foe.health <= 0 || !crosses(foe.pos, foe.radius()) || !struck.add(foe)) continue;
            battle.hit(caster, foe, damage);
            shove(foe.pos, foe.boss);
            foe.applySlow(foe.boss ? 0.2f : 0.4f, 1.4f);
        }
        if (!battle.versus) return;
        Fighter rival = battle.other(caster);
        if (!struckRival && crosses(rival.pos, 11)) {
            struckRival = true;
            // Keep the finishing shockwave eligible to hit the same rival.
            if (rival.hurt(damage, caster, true)) {
                shove(rival.pos, false);
                rival.slow(0.4f, 1.4f);
            }
        }
        for (Tower tower : battle.towers) {
            if (tower.owner != caster && crosses(tower.pos, Tower.RADIUS) && struckTowers.add(tower)) tower.hit(damage);
        }
    }

    private int impactDamage(float gap) {
        if (gap <= impactRadius()) return battle.versus ? damage : Math.round(damage * 1.3f);
        if (gap <= impactRadius() + 32) return Math.round(damage * run.effect(FORK) / 100f);
        return 0;
    }

    void finishRam() {
        if (!ramming()) return;
        remaining = 0;
        impact.set(caster.pos);
        flash = IMPACT_TIME;
        battle.shake = Math.max(battle.shake, 3);
        battle.sound.play(Cue.SLAM);
        caster.rumble.pulse(0.48f, 0.16f);
        for (Foe foe : battle.foes) {
            if (foe.summon > 0 || foe.health <= 0) continue;
            float gap = impact.dst(foe.pos) - foe.radius();
            int amount = impactDamage(gap);
            if (amount <= 0) continue;
            if (gap <= impactRadius()) caster.stun(foe, foe.boss ? 0.3f : 0.85f);
            battle.hit(caster, foe, amount);
        }
        if (battle.versus) {
            Fighter rival = battle.other(caster);
            float gap = impact.dst(rival.pos) - 11;
            int amount = impactDamage(gap);
            if (amount > 0 && rival.hurt(amount, caster) && gap <= impactRadius()) rival.stun(0.4f);
            for (Tower tower : battle.towers) {
                if (tower.owner != caster) tower.hit(impactDamage(impact.dst(tower.pos) - Tower.RADIUS));
            }
        }
    }

    @Override float reach() { return 280; }
    @Override float radius() { return Tower.RADIUS; }

    boolean buildable() {
        if (!battle.collisions.walkable(center.x, center.y)) return false;
        for (Tower tower : battle.towers) {
            if (tower.health > 0 && tower.pos.dst(center) < 2 * Tower.RADIUS) return false;
        }
        return true;
    }

    boolean prepareTower(Vector2 aim) {
        if (!aiming) {
            // Direct casts (CPU and simulation) prefer a spot in front of the caster.
            center.set(caster.pos).mulAdd(aim, 96);
            if (!buildable()) center.set(caster.pos);
        }
        if (buildable()) return true;
        run.notice("Choose clear ground for the tower");
        cancel();
        return false;
    }

    void build() {
        cancel();
        Tower oldest = null;
        int count = 0;
        for (Tower tower : battle.towers) {
            if (tower.owner != caster || tower.health <= 0) continue;
            if (oldest == null) oldest = tower;
            count++;
        }
        if (count >= TOWER_LIMIT) battle.towers.remove(oldest);
        Tower tower = new Tower(caster, center, battle);
        battle.towers.add(tower);
        battle.sound.play(Cue.SHIELD);
        tower.advance(0);
    }

    void reset() {
        cancel();
        remaining = 0;
        struck.clear();
        struckTowers.clear();
        flash = 0;
        battle.towers.removeIf(t -> t.owner == caster);
    }
}
