package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.Vector2;
import se.pedramfk.games.wizark.Battle.Foe;

import java.util.ArrayList;
import java.util.List;

import static se.pedramfk.games.wizark.Upgrade.*;

/** Each Druid owns a small garden. Bloom hits each target once across overlapping seed circles. */
final class Druid {
    static final float BURST_TIME = 0.42f;
    static final class Seed {
        final Vector2 pos;
        float life = 7;

        Seed(Vector2 point) { pos = point.cpy(); }
    }

    final List<Seed> seeds = new ArrayList<>(3), bursts = new ArrayList<>(3);
    private final Battle battle;
    private final Fighter caster;
    private final RunState run;
    float burstTime;

    Druid(Fighter caster, Battle battle) {
        this.caster = caster;
        this.battle = battle;
        run = caster.run;
    }

    float radius() { return 68 + run.effect(POLLEN); }
    float root(boolean resistant) {
        return (1.2f + run.effect(TANGLE) / 1000f) * (resistant ? 0.5f : 1);
    }

    void plant(Vector2 point) {
        if (run.intermission || !caster.alive()) return;
        seeds.removeIf(seed -> seed.pos.dst2(point) < 36 * 36);
        if (seeds.size() == 3) seeds.remove(0);
        seeds.add(new Seed(point));
    }

    boolean covers(Vector2 point, float targetRadius) {
        for (Seed seed : seeds) if (seed.pos.dst(point) < radius() + targetRadius) return true;
        return false;
    }

    void bloom(boolean hitRival) {
        if (seeds.isEmpty()) return;
        boolean hit = false;
        int damage = Math.round(run.damage * 1.4f);
        if (battle.versus) {
            Fighter rival = battle.other(caster);
            for (Tower tower : battle.towers) {
                if (tower.owner != caster && covers(tower.pos, Tower.RADIUS)) tower.hit(damage);
            }
            if (covers(rival.pos, 11)) hit = hitRival || rival.hurt(damage, caster);
        }
        for (Foe foe : battle.foes) {
            if (foe.summon > 0 || foe.health <= 0 || !covers(foe.pos, foe.radius())) continue;
            battle.hit(caster, foe, damage);
            hit = true;
        }
        if (hit && caster.alive()) {
            int heal = Math.min(run.maxHealth - run.health, 4 + run.effect(HARVEST));
            run.health += heal;
            if (heal > 0) battle.popups.add(new Battle.Popup(caster.pos, "+" + heal, GroveArt.Icon.HEALTH));
        }
        bursts.clear();
        bursts.addAll(seeds);
        seeds.clear();
        burstTime = BURST_TIME;
    }

    void advance(float dt) {
        seeds.removeIf(seed -> (seed.life -= dt) <= 0);
        if (burstTime > 0 && (burstTime -= dt) <= 0) bursts.clear();
    }

    void reset() {
        seeds.clear();
        bursts.clear();
        burstTime = 0;
    }
}
