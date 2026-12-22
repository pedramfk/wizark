package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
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
    static final float ARROW_LOCK = 0.78f, ARROW_RANGE = 384;
    static final float MEND_TIME = 0.9f, BRACE_TIME = 1.05f;
    private static final float MEND_RANGE = 176;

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

    static final class Pulse {
        static final float SPEED = 176;
        static final float HALF_WIDTH = 9;
        final Vector2 center;
        final float range;
        float radius;

        Pulse(Vector2 center, float delay) {
            this(center, delay, 370);
        }

        Pulse(Vector2 center, float delay, float range) {
            this.center = center.cpy();
            radius = -delay * SPEED;
            this.range = range;
        }
    }

    static final class Turret {
        static final float LOCK_TIME = 0.42f;
        static final float LIFETIME = 5.1f;
        final Vector2 position, aim = new Vector2();
        float life = LIFETIME, cooldown = 1;

        Turret(Vector2 position) {
            this.position = position;
        }
    }

    static final float DRAIN_TIME = 0.74f;
    Foe draining;
    float drainTime, drainRadius;
    final List<Turret> turrets = new ArrayList<>();
    final List<Pulse> pulses = new ArrayList<>();
    private final List<Zone> falling = new ArrayList<>();
    final List<Zone> zones = new ArrayList<>();
    private final Battle battle;

    EnemyAttacks(Battle battle) {
        this.battle = battle;
    }

    void clear() {
        zones.clear();
        falling.clear();
        turrets.clear();
        pulses.clear();
        draining = null;
    }

    void update(float dt) {
        if (draining != null) drain(dt);
        updateTurrets(dt);
        for (int i = pulses.size() - 1; i >= 0; i--) {
            Pulse pulse = pulses.get(i);
            pulse.radius += Pulse.SPEED * dt;
            if (pulse.radius > pulse.range) {
                pulses.remove(i);
            } else if (pulse.radius > 0) {
                for (Tower tower : battle.towers) {
                    if (Math.abs(pulse.center.dst(tower.pos) - pulse.radius) <= Pulse.HALF_WIDTH) tower.contact(17);
                }
                for (Fighter fighter : battle.fighters) {
                    if (Math.abs(pulse.center.dst(fighter.pos) - pulse.radius) <= Pulse.HALF_WIDTH) fighter.hurt(17);
                }
            }
        }
        for (int i = falling.size() - 1; i >= 0; i--) {
            Zone meteor = falling.get(i);
            meteor.countdown -= dt;
            if (meteor.countdown <= meteor.element.warning) zones.add(falling.remove(i));
        }
        for (int i = zones.size() - 1; i >= 0; i--) {
            Zone zone = zones.get(i);
            zone.countdown -= dt;
            if (zone.countdown > 0) continue;
            if (zone.countdown <= -zone.element.duration) {
                zones.remove(i);
                continue;
            }
            for (Tower tower : battle.towers) {
                if (zone.center.dst(tower.pos) <= zone.element.radius) tower.contact(zone.element.damage);
            }
            for (Fighter fighter : battle.fighters) {
                if (zone.center.dst(fighter.pos) > zone.element.radius || !fighter.hurt(zone.element.damage)) continue;
                if (zone.element == Element.ICE) {
                    fighter.run.chilled = 1.65f;
                    fighter.run.notice("Chilled!  Dash to escape");
                }
            }
        }
    }

    private void updateTurrets(float dt) {
        for (int i = turrets.size() - 1; i >= 0; i--) {
            Turret turret = turrets.get(i);
            if ((turret.life -= dt) <= 0) {
                turrets.remove(i);
                continue;
            }
            // Freeze the aim before firing so a player can read the trail and sidestep it.
            if (turret.cooldown > Turret.LOCK_TIME) {
                turret.aim.set(battle.closest(turret.position).pos).sub(turret.position).nor();
                if (turret.aim.isZero()) turret.aim.set(1, 0);
            }
            if ((turret.cooldown -= dt) <= 0) {
                battle.shots.add(new Shot(turret.position, turret.aim.cpy().scl(245), 13, ARROW));
                turret.cooldown = 1.4f;
            }
        }
    }

    private void drain(float dt) {
        if (draining.health <= 0 || draining.stun > 0) {
            draining = null;
            return;
        }
        if ((drainTime -= dt) > 0) return;
        for (Fighter fighter : battle.fighters) {
            int before = fighter.run.health;
            if (draining.pos.dst(fighter.pos) <= drainRadius && fighter.hurt(18) && before > fighter.run.health) {
                battle.healBoss(draining, before - fighter.run.health);
                fighter.run.chilled = 1.65f;
                fighter.run.notice("Life drained!  Dash out of range");
            }
        }
        draining = null;
    }

    // True while the enemy is committed to a telegraphed attack.
    boolean act(Foe foe, float dt, float distance, Fighter target) {
        if (foe.kind == BRIAR || foe.kind == CINDERBUG) return false;
        if (foe == draining) return true;
        if (foe.castTime > 0) {
            advanceCast(foe, dt);
            return true;
        }
        if (foe.windup > 0) {
            foe.windup -= dt;
            if (foe.windup <= 0) foe.charge = CHARGE_TIME;
            return true;
        }
        if (foe.charge > 0) {
            float travel = Math.min(foe.charge, dt);
            foe.charge -= dt;
            if (foe.rootTime <= 0) battle.moveFoe(foe, foe.heading, travel * chargeSpeed(foe));
            return true;
        }
        foe.attack -= dt;
        if (foe.approach != null && foe.approach.advance(battle, foe, target, distance, dt)) return true;
        if (distance > 320) return false;
        if (foe.kind == RIMEHORN && distance > 145) return false;
        int wave = battle.run.wave;
        if (foe.kind == MORLO && distance > (wave >= 28 ? 145 : 116)) return false;
        if (foe.attack > 0) return foe.attack < 0.48f && foe.kind != RAM;
        Vector2 direction = target.pos.cpy().sub(foe.pos).nor();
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
                    zone(target.pos, Element.VENOM);
                    if (wave >= 15) zone(foe.pos.cpy().mulAdd(direction, 110), Element.FIRE);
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
                zone(target.pos, Element.VENOM);
                foe.attack = 3.1f;
                break;
            case HAWKEYE:
                foe.heading.set(direction);
                foe.castTime = ARROW_LOCK;
                foe.attack = 2.45f;
                break;
            case MENDER:
                foe.patient = woundedAlly(foe);
                if (foe.patient == null) {
                    volley(foe, direction, 1, 0, 137, 9);
                    foe.attack = 1.7f;
                } else {
                    foe.castTime = MEND_TIME;
                    foe.attack = 2.8f;
                }
                break;
            case RIMEHORN:
                foe.castTime = BRACE_TIME;
                foe.attack = 3.5f;
                break;
            case BRIAR_KING:
                zone(target.pos, Element.THORNS);
                if (wave >= 13) volley(foe, direction, 5, 23, 147, 11);
                if (wave >= 24) pulses.add(new Pulse(foe.pos, 0.35f));
                if (rage) {
                    Vector2 side = direction.rotate90(1).scl(85);
                    zone(target.pos.cpy().add(side), Element.THORNS);
                    zone(target.pos.cpy().sub(side), Element.THORNS);
                }
                foe.attack = rage ? 1.65f : 2.1f;
                break;
            case STORM_OWL:
                if (wave >= 14) zone(target.pos, Element.ICE);
                volley(foe, direction, rage ? 7 : 5, 15, 161, 13);
                volley(foe, direction, rage ? 6 : 4, 15, 101, 10);
                foe.attack = rage ? 1.6f : 2.2f;
                break;
            case FROST_QUEEN:
                if (wave >= 16) pulses.add(new Pulse(foe.pos, 0.5f));
                zone(target.pos, Element.ICE);
                Vector2 spoke = new Vector2(62, 0).rotateDeg(foe.pattern++ % 2 == 0 ? 0 : 45);
                for (int i = 0; i < 4; i++) {
                    zone(target.pos.cpy().add(spoke), Element.ICE);
                    spoke.rotate90(1);
                }
                if (rage) volley(foe, direction, 3, 28, 140, 10);
                foe.attack = rage ? 1.85f : 2.45f;
                break;
            case WARDEN:
                if (wave >= 25) pulses.add(new Pulse(foe.pos, 0.72f));
                int count = rage ? 14 : 9;
                volley(foe, direction, count, 360f / count, rage ? 146 : 116, 14);
                zone(target.pos, Element.FIRE);
                if (rage) zone(foe.pos, Element.FIRE);
                foe.attack = rage ? 1.72f : 2.45f;
                break;
            case WALLCHY:
                if (wave >= 26) placeTurret(target, direction, 90);
                encloseHero(target);
                volley(foe, direction, rage ? 5 : 3, 21, 129, 14);
                if (wave >= 17) zone(target.pos, Element.THORNS);
                foe.attack = rage ? 3.9f : 4.6f;
                break;
            case SWAMPY:
                battle.summonMinion(target, wave >= 18 ? RAM : BRIAR);
                battle.summonMinion(target, WISP);
                if (rage) battle.summonMinion(target, BRIAR);
                if (wave >= 27) pulses.add(new Pulse(foe.pos, 0.5f));
                zone(target.pos, Element.VENOM);
                foe.attack = rage ? 3.3f : 4.2f;
                break;
            case MORLO:
                draining = foe;
                drainTime = DRAIN_TIME;
                drainRadius = wave >= 28 ? 175 : 138;
                // Leave the center open so an ember cannot cancel the drain with hit immunity.
                if (rage || wave >= 19) volley(foe, direction, 4, 36, 113, 12);
                foe.attack = rage ? 1.4f : 2f;
                break;
            case TORRO:
                placeTurret(target, direction, foe.pattern++ % 2 == 0 ? 90 : -90);
                if (wave >= 20) placeTurret(target, direction, 18);
                if (wave >= 29) starTrail(target, direction, false);
                volley(foe, direction, 3, 25, 158, 12);
                foe.attack = rage ? 2.5f : 3.2f;
                break;
            case BELLMAW:
                pulses.add(new Pulse(foe.pos, 0.4f));
                if (rage) pulses.add(new Pulse(foe.pos, 1.32f));
                if (wave >= 21) volley(foe, direction, 5, 20, 120, 12);
                foe.attack = 2.85f;
                break;
            case HEXFOX:
                Vector2 portal = spotAroundHero(target, direction, foe.pattern++ % 2 == 0 ? 38 : -38);
                if (wave >= 22) zone(foe.pos, Element.FIRE);
                if (portal != null && foe.rootTime <= 0) foe.pos.set(portal);
                direction.set(target.pos).sub(foe.pos).nor();
                volley(foe, direction, rage ? 7 : 5, 19, 129, 13);
                zone(target.pos, Element.FIRE);
                foe.attack = rage ? 1.9f : 2.65f;
                break;
            case ASTRALIS:
                starTrail(target, direction, wave >= 23);
                if (rage) volley(foe, direction, 10, 36, 140, 14);
                foe.attack = rage ? 1.95f : 2.55f;
                break;
            case ECLIPSE:
                // Alternating solar eruptions and lunar volleys converge at half health.
                if (foe.pattern++ % 2 == 0) {
                    pulses.add(new Pulse(foe.pos, 0.35f));
                    starTrail(target, direction, rage);
                } else {
                    zone(target.pos, Element.ICE);
                    volley(foe, direction, 12, 30, 165, 15);
                    volley(foe, direction.rotateDeg(15), 12, 30, 101, 12);
                    if (rage) pulses.add(new Pulse(foe.pos, 0.68f));
                }
                foe.attack = rage ? 1.95f : 2.55f;
                break;
            default: break;
        }
        return true;
    }

    private Foe woundedAlly(Foe caster) {
        Foe patient = null;
        int mostMissing = 0;
        for (Foe ally : battle.foes) {
            if (ally.kind == MENDER || ally.boss || ally.summon > 0 || ally.health <= 0) continue;
            int missing = ally.maxHealth - ally.health;
            if (missing > mostMissing && caster.pos.dst2(ally.pos) <= MEND_RANGE * MEND_RANGE) {
                patient = ally;
                mostMissing = missing;
            }
        }
        return patient;
    }

    private void advanceCast(Foe foe, float dt) {
        Foe ally = foe.patient;
        if (ally != null && (ally.health <= 0 || ally.pos.dst2(foe.pos) > MEND_RANGE * MEND_RANGE)) {
            foe.castTime = 0;
            foe.patient = null;
            return;
        }
        if ((foe.castTime -= dt) > 0) return;
        switch (foe.kind) {
            case HAWKEYE:
                Shot arrow = new Shot(foe.pos, foe.heading.cpy().scl(380), 18, ARROW);
                arrow.life = ARROW_RANGE / arrow.velocity.len();
                battle.shots.add(arrow);
                break;
            case MENDER:
                int amount = Math.min(ally.maxHealth - ally.health, Math.round(ally.maxHealth * 0.3f));
                ally.health += amount;
                if (amount > 0) battle.popups.add(new Battle.Popup(ally.pos, "+" + amount, HEALTH));
                foe.patient = null;
                break;
            case RIMEHORN:
                pulses.add(new Pulse(foe.pos, 0, 208));
                break;
            default: break;
        }
    }

    private void encloseHero(Fighter target) {
        float x = target.pos.x - 100, y = target.pos.y - 100;
        battle.placeWall(new Rectangle(x, y, 200, 12), 2.6f);
        battle.placeWall(new Rectangle(x, y + 188, 200, 12), 2.6f);
        battle.placeWall(new Rectangle(x, y + 12, 12, 176), 2.6f);
        battle.placeWall(new Rectangle(x + 188, y + 12, 12, 176), 2.6f);
    }

    private void placeTurret(Fighter target, Vector2 direction, float angle) {
        if (turrets.size() >= 3) return;
        Vector2 spot = spotAroundHero(target, direction, angle);
        if (spot != null) turrets.add(new Turret(spot));
    }

    private Vector2 spotAroundHero(Fighter target, Vector2 direction, float angle) {
        Vector2 offset = direction.cpy().rotateDeg(angle).scl(155);
        Vector2 spot = new Vector2();
        for (int i = 0; i < 12; i++) {
            spot.set(target.pos).add(offset);
            if (target.paths.reachable(spot.x, spot.y) && clearOfTurrets(spot)) return spot;
            offset.rotateDeg(30);
        }
        return null;
    }

    private boolean clearOfTurrets(Vector2 spot) {
        for (Turret turret : turrets) {
            if (turret.position.dst2(spot) < 70 * 70) return false;
        }
        return true;
    }

    private void starTrail(Fighter target, Vector2 direction, boolean cross) {
        Vector2 side = direction.cpy().rotate90(1);
        for (int i = -2; i <= 2; i++) {
            meteor(target, direction, i);
            if (cross && i != 0) meteor(target, side, i);
        }
    }

    private void meteor(Fighter target, Vector2 direction, int index) {
        Zone meteor = new Zone(target.pos.cpy().mulAdd(direction, index * 86), Element.FIRE);
        meteor.countdown += (index + 2) * 0.16f;
        falling.add(meteor);
    }

    void zone(Vector2 point, Element element) {
        zones.add(new Zone(point.cpy(), element));
    }

    private void volley(Foe foe, Vector2 target, int count, float angle, float speed, int damage) {
        Icon projectile = EMBER;
        if (foe.kind == STORM_OWL) projectile = FEATHER;
        if (foe.kind == FROST_QUEEN || foe.kind == ECLIPSE) projectile = SHARD;
        if (foe.kind == TORRO) projectile = ARROW;
        for (int i = 0; i < count; i++) {
            Vector2 velocity = target.cpy().rotateDeg((i - (count - 1) * 0.5f) * angle).scl(speed);
            battle.shots.add(new Shot(foe.pos, velocity, damage, projectile));
        }
    }
}
