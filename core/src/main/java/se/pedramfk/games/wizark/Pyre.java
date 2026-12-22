package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import se.pedramfk.games.wizark.Battle.Foe;

import static se.pedramfk.games.wizark.Upgrade.*;

/** Spark hits and Stoke fill heat. Blaze snapshots it at release for both collision and drawing. */
final class Pyre {
    static final float BURN_INTERVAL = 0.55f;
    private final Battle battle;
    private final Fighter caster;
    private final RunState run;
    int heat, burns;
    float halfAngle, nextBurn;

    Pyre(Fighter caster, Battle battle) {
        this.caster = caster;
        this.battle = battle;
        run = caster.run;
    }

    int capacity() { return 3 + run.effect(FUEL); }
    float range() { return 300 + run.effect(WILDFIRE); }

    void stoke() {
        if (!run.intermission && caster.alive()) heat = Math.min(capacity(), heat + 1);
    }

    float ignite() {
        halfAngle = 16 + 4 * heat + 3 * run.level(PRISM);
        float power = battle.versus ? 2.25f + 0.45f * heat : 2.4f + 0.65f * heat;
        heat = 0;
        return power;
    }

    boolean inCone(Vector2 point, float radius) {
        float dx = point.x - caster.spellOrigin.x, dy = point.y - caster.spellOrigin.y;
        Vector2 direction = caster.rayDirection;
        float forward = direction.x * dx + direction.y * dy;
        float lateral = Math.abs(direction.x * dy - direction.y * dx);
        return forward >= -radius && Vector2.len2(dx, dy) <= (range() + radius) * (range() + radius)
                && lateral * MathUtils.cosDeg(halfAngle) <= forward * MathUtils.sinDeg(halfAngle) + radius;
    }

    void forge() {
        burns = run.has(COALS) ? run.effect(COALS) : 2;
        nextBurn = BURN_INTERVAL;
    }

    void advance(float dt) {
        if (burns == 0) return;
        nextBurn -= dt;
        while (burns > 0 && nextBurn <= 0) {
            burns--;
            nextBurn += BURN_INTERVAL;
            int damage = Math.round(run.damage * 0.55f);
            float radius = caster.slamRadius();
            if (battle.versus) {
                Fighter rival = battle.other(caster);
                battle.hitTowers(caster, caster.slamOrigin, radius, damage);
                if (rival.pos.dst(caster.slamOrigin) < radius + 11) rival.hurt(damage, caster);
            }
            for (Foe foe : battle.foes) {
                if (foe.summon <= 0 && foe.pos.dst(caster.slamOrigin) < radius + foe.radius()) {
                    battle.hit(caster, foe, damage);
                }
            }
        }
    }

    void reset() { heat = burns = 0; }
}
