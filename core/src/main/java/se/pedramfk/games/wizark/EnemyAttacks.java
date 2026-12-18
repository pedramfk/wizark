package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import se.pedramfk.games.wizark.Battle.Foe;
import se.pedramfk.games.wizark.Battle.Shot;
import se.pedramfk.games.wizark.GroveArt.Icon;

import java.util.ArrayList;
import java.util.List;

import static se.pedramfk.games.wizark.GroveArt.Icon.*;

/** Timed attacks share the same positions and radii as their warning graphics. */
final class EnemyAttacks {
    private static final float CHARGE_TIME = 0.46f;

    private static float chargeSpeed(Foe foe) {
        return foe.boss ? 480 : 390;
    }

    static float chargeLength(Foe foe) {
        return CHARGE_TIME * chargeSpeed(foe);
    }

    enum Element {
        THORNS(52, 0.95f, 0.25f, 15),
        VENOM(39, 0.85f, 2.4f, 9),
        ICE(35, 1.1f, 0.45f, 13),
        FIRE(73, 1f, 0.3f, 24);

        final int radius, damage;
        final float warning, duration;

        Element(int radius, float warning, float duration, int damage) {
            this.radius = radius;
            this.warning = warning;
            this.duration = duration;
            this.damage = damage;
        }
    }

    static final class Zone {
        final Vector2 center;
        final Element element;
        float countdown;

        Zone(Vector2 center, Element element) {
            this.center = center;
            this.element = element;
            countdown = element.warning;
        }
    }

    final List<Zone> zones = new ArrayList<>();
    private final Battle battle;

    EnemyAttacks(Battle battle) {
        this.battle = battle;
    }

    void update(float dt) {
        for (int i = zones.size() - 1; i >= 0; i--) {
            Zone zone = zones.get(i);
            zone.countdown -= dt;
            if (zone.countdown > 0) continue;
            if (zone.countdown <= -zone.element.duration) {
                zones.remove(i);
            } else if (zone.center.dst(battle.hero) <= zone.element.radius && battle.hurt(zone.element.damage)
                    && zone.element == Element.ICE) {
                battle.run.chilled = 1.65f;
                battle.run.notice("Chilled!  Dash to escape");
            }
        }
    }

    // True while the enemy is committed to a telegraphed attack.
    boolean act(Foe foe, float dt, float distance) {
        if (foe.kind == BRIAR) return false;
        if (foe.windup > 0) {
            foe.windup -= dt;
            if (foe.windup <= 0) foe.charge = CHARGE_TIME;
            return true;
        }
        if (foe.charge > 0) {
            float travel = Math.min(foe.charge, dt);
            foe.charge -= dt;
            battle.moveFoe(foe, foe.heading, travel * chargeSpeed(foe));
            return true;
        }
        foe.attack -= dt;
        if (distance > 320) return false;
        if (foe.attack > 0) return foe.attack < 0.48f && foe.kind != RAM;
        Vector2 direction = battle.hero.cpy().sub(foe.pos).nor();
        if (direction.isZero()) direction.set(1, 0);
        boolean rage = foe.enraged();
        switch (foe.kind) {
            case RAM:
            case SUN_SCORPION:
                if (distance > 216) return false;
                foe.heading.set(direction);
                foe.windup = rage ? 0.48f : 0.73f;
                if (foe.boss) {
                    zone(foe.pos, Element.VENOM);
                    zone(battle.hero, Element.VENOM);
                }
                foe.attack = rage ? 1.9f : 2.7f;
                break;
            case WISP:
                volley(foe, direction, 1, 0, 148, 12);
                foe.attack = MathUtils.random(1.9f, 2.5f);
                break;
            case MOTH:
                volley(foe, direction, 3, 21, 134, 10);
                foe.attack = 2.6f;
                break;
            case BLOOM:
                zone(battle.hero, Element.VENOM);
                foe.attack = 3.1f;
                break;
            case BRIAR_KING:
                zone(battle.hero, Element.THORNS);
                if (rage) {
                    Vector2 side = direction.rotate90(1).scl(85);
                    zone(battle.hero.cpy().add(side), Element.THORNS);
                    zone(battle.hero.cpy().sub(side), Element.THORNS);
                }
                foe.attack = rage ? 1.65f : 2.1f;
                break;
            case STORM_OWL:
                volley(foe, direction, rage ? 7 : 5, 15, 161, 13);
                volley(foe, direction, rage ? 6 : 4, 15, 101, 10);
                foe.attack = rage ? 1.6f : 2.2f;
                break;
            case FROST_QUEEN:
                zone(battle.hero, Element.ICE);
                Vector2 spoke = new Vector2(62, 0).rotateDeg(foe.pattern++ % 2 == 0 ? 0 : 45);
                for (int i = 0; i < 4; i++) {
                    zone(battle.hero.cpy().add(spoke), Element.ICE);
                    spoke.rotate90(1);
                }
                if (rage) volley(foe, direction, 3, 28, 140, 10);
                foe.attack = rage ? 1.85f : 2.45f;
                break;
            case WARDEN:
                int count = rage ? 14 : 9;
                volley(foe, direction, count, 360f / count, rage ? 146 : 116, 14);
                zone(battle.hero, Element.FIRE);
                if (rage) zone(foe.pos, Element.FIRE);
                foe.attack = rage ? 1.72f : 2.45f;
                break;
            default: break;
        }
        return true;
    }

    private void zone(Vector2 point, Element element) {
        zones.add(new Zone(point.cpy(), element));
    }

    private void volley(Foe foe, Vector2 target, int count, float angle, float speed, int damage) {
        Icon projectile = foe.kind == STORM_OWL ? FEATHER : foe.kind == FROST_QUEEN ? SHARD : EMBER;
        for (int i = 0; i < count; i++) {
            Vector2 velocity = target.cpy().rotateDeg((i - (count - 1) * 0.5f) * angle).scl(speed);
            battle.shots.add(new Shot(foe.pos, velocity, damage, projectile));
        }
    }
}
