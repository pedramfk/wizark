package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import se.pedramfk.games.wizark.Battle.Foe;
import se.pedramfk.games.wizark.Battle.Popup;
import se.pedramfk.games.wizark.Battle.Shot;
import se.pedramfk.games.wizark.GroveSound.Cue;
import se.pedramfk.games.wizark.RunState.Ability;
import se.pedramfk.games.wizark.RunState.Upgrade;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import java.util.ArrayList;

import static se.pedramfk.games.wizark.Battle.BEAM_LENGTH;
import static se.pedramfk.games.wizark.Battle.SLAM_RADIUS;
import static se.pedramfk.games.wizark.GroveArt.Icon.*;

/** Per-wizard combat state, independent of the sprite and input device. */
final class Fighter {
    private static final float CHANNEL_TURN_SPEED = 115;
    private final Battle battle;
    final RunState run;
    final GrovePaths paths;
    final int index;
    final Vector2 pos = new Vector2();
    final Vector2 spellOrigin = new Vector2(), beamEnd = new Vector2(), slamOrigin = new Vector2();
    final Vector2 rayDirection = new Vector2();
    private final Vector2 aimTarget = new Vector2(), dashStart = new Vector2();
    private int volleys;
    private float spellDelay, echoDelay, rayTick;
    private Ability charging;
    private boolean dashing, beamHeld;
    boolean dodging;
    float beamTime, slamTime, rescue;

    Fighter(Battle battle, int index, RunState run, GrovePaths paths, float x, float y) {
        this.battle = battle;
        this.index = index;
        this.run = run;
        this.paths = paths;
        pos.set(x, y);
        paths.target(pos);
    }

    boolean alive() {
        return run.health > 0;
    }

    void moveHero(float x, float y, boolean dash, Vector2 aim, boolean holdBeam) {
        dashStart.set(pos);
        pos.set(x, y);
        dashing = dash;
        beamHeld = holdBeam;
        aimTarget.set(aim);
        if (run.tutorial && run.lesson == 0 && !dashStart.epsilonEquals(pos, 0.01f)) run.lesson++;
    }

    boolean cast(Ability spell, Vector2 aim) {
        if (!alive() || battle.countdown > 0 || charging != null || !run.cast(spell)) return false;
        if (run.tutorial && run.lesson == 1 + spell.ordinal()) run.lesson++;
        switch (spell) {
            case BOLT:
                volleys++;
                int damage = run.damage;
                if (volleys % 4 == 0) damage += Math.round(damage * run.effect(Upgrade.FOURTH) / 100f);
                fire(aim, 0, damage);
                if (run.frenzy > 0) {
                    fire(aim, -13, damage / 2);
                    fire(aim, 13, damage / 2);
                }
                if (run.has(Upgrade.FORK)) {
                    float spread = run.frenzy > 0 ? 24 : 10;
                    int sideDamage = Math.round(damage * run.effect(Upgrade.FORK) / 100f);
                    fire(aim, -spread, sideDamage);
                    fire(aim, spread, sideDamage);
                }
                battle.sound.play(Cue.BOLT);
                break;
            case DASH:
                battle.sound.play(Cue.DASH);
                break;
            case SLAM:
            case BEAM:
                charging = spell;
                spellOrigin.set(pos);
                rayDirection.set(aim);
                beamEnd.set(pos).mulAdd(aim, BEAM_LENGTH);
                // Match the slam impact and beam emission frames in the wizard strips.
                spellDelay = spell == Ability.SLAM ? 0.22f : 0.165f;
                break;
        }
        return true;
    }

    private void fire(Vector2 aim, float angle, int damage) {
        battle.shots.add(new Shot(pos, aim.cpy().rotateDeg(angle).scl(420), damage, this));
    }

    float beamRadius() {
        return 10 + run.level(Upgrade.PRISM) * (10f / 3);
    }

    float slamRadius() {
        return SLAM_RADIUS + 35 * run.level(Upgrade.QUAKE);
    }

    float strikeRadius() {
        return 6 * run.level(Upgrade.WIDE);
    }

    private void release() {
        boolean slam = charging == Ability.SLAM;
        charging = null;
        if (slam) {
            slamOrigin.set(spellOrigin);
            shockwave(1f);
            if (run.has(Upgrade.ECHO)) echoDelay = 0.6f;
            return;
        }
        if (run.has(Upgrade.CHANNEL) && beamHeld) {
            run.channelTime = RunState.CHANNEL_SECONDS;
            rayTick = 0.2f;
        } else {
            battle.sound.play(Cue.BEAM);
        }
        fireBeam(Math.round(run.damage * 4 * (1 + run.effect(Upgrade.PRISM) / 100f)));
    }

    private void channel(float dt) {
        run.channelTime = beamHeld ? Math.max(0, run.channelTime - dt) : 0;
        if (run.channelTime <= 0) return;
        float angle = MathUtils.atan2(rayDirection.crs(aimTarget), rayDirection.dot(aimTarget)) * MathUtils.radiansToDegrees;
        float limit = CHANNEL_TURN_SPEED * dt;
        rayDirection.rotateDeg(MathUtils.clamp(angle, -limit, limit));
        beamEnd.set(spellOrigin).mulAdd(rayDirection, BEAM_LENGTH);
        if ((rayTick -= dt) > 0) return;
        if (run.mana < RunState.CHANNEL_DRAIN) {
            run.channelTime = 0;
            run.notice("Beam depleted  /  Drink mana");
            return;
        }
        rayTick += 0.2f;
        run.mana -= RunState.CHANNEL_DRAIN;
        float multiplier = (1 + 0.25f * run.level(Upgrade.CHANNEL)) * (1 + run.effect(Upgrade.PRISM) / 100f);
        fireBeam(Math.round(run.damage * multiplier));
    }

    private void fireBeam(int damage) {
        beamTime = 0.28f;
        if (battle.versus) {
            Fighter rival = battle.other(this);
            if (Intersector.distanceSegmentPoint(spellOrigin, beamEnd, rival.pos) < 11 + beamRadius()) {
                // A duel beam hits for 2.5 strikes. The campaign beam hits for four.
                rival.hurt(Math.round(damage * 0.625f));
            }
        }
        for (Foe foe : battle.foes) {
            if (foe.summon <= 0 && foe.health > 0 &&
                    Intersector.distanceSegmentPoint(spellOrigin, beamEnd, foe.pos) < foe.radius() + beamRadius()) {
                battle.hit(this, foe, damage);
            }
        }
        if (battle.treasure != null) {
            for (Vector2 barrel : new ArrayList<>(battle.treasure.state.barrels)) {
                if (Intersector.distanceSegmentPoint(spellOrigin, beamEnd, barrel) < 14 + beamRadius()) battle.explode(this, barrel);
            }
        }
    }

    private void shockwave(float power) {
        slamTime = 0.34f;
        battle.sound.play(Cue.SLAM);
        float radius = slamRadius();
        int level = run.level(Upgrade.QUAKE);
        battle.shots.removeIf(shot -> (shot.hostile || (battle.versus && shot.owner != this))
                && shot.pos.dst(slamOrigin) < radius);
        if (battle.versus) {
            Fighter rival = battle.other(this);
            if (rival.pos.dst(slamOrigin) < radius + 11) rival.hurt(Math.round(run.damage * 2 * power));
        }
        for (Foe foe : battle.foes) {
            if (foe.summon > 0 || foe.health <= 0 || foe.pos.dst(slamOrigin) >= radius + foe.radius()) continue;
            foe.stun = (foe.boss ? 0.35f : 1.75f) + level * 0.24f;
            foe.charge = foe.windup = 0;
            battle.hit(this, foe, Math.round(run.damage * (2 + 2 * level) * power));
        }
        if (battle.treasure != null) {
            for (Vector2 barrel : new ArrayList<>(battle.treasure.state.barrels)) {
                if (barrel.dst(slamOrigin) <= radius + 14) battle.explode(this, barrel);
            }
        }
    }

    void advanceSpells(float dt) {
        beamTime = Math.max(0, beamTime - dt);
        slamTime = Math.max(0, slamTime - dt);
        if (dashing && run.has(Upgrade.RAMMING)) {
            for (Foe foe : battle.foes) {
                if (foe.summon > 0 || Intersector.distanceSegmentPoint(dashStart, pos, foe.pos) > foe.radius() + 11) continue;
                float duration = (foe.boss ? 0.4f : 1.2f) + 0.25f * run.level(Upgrade.RAMMING);
                foe.stun = Math.max(foe.stun, duration);
                foe.charge = foe.windup = 0;
            }
        }
        if (run.channelTime > 0) channel(dt);
        if (echoDelay > 0 && (echoDelay -= dt) <= 0) shockwave(run.effect(Upgrade.ECHO) / 100f);
        if (charging != null && (spellDelay -= dt) <= 0) release();
    }

    void resetSpells() {
        charging = null;
        dodging = dashing = beamHeld = false;
        echoDelay = beamTime = slamTime = run.channelTime = rescue = 0;
    }

    boolean hurt(int amount) {
        if (run.tutorial || run.health <= 0 || run.invulnerable > 0 || dodging) return false;
        if (run.has(Upgrade.AEGIS) && run.shieldCooldown <= 0) {
            run.shieldCooldown = run.effect(Upgrade.AEGIS);
            run.invulnerable = 0.6f;
            battle.popups.add(new Popup(pos, "BLOCK", MANA));
            battle.sound.play(Cue.SHIELD);
            return false;
        }
        amount = Math.round(amount * (1 + Math.max(0, battle.run.wave - 5) * 0.026f));
        amount = Math.max(1, amount - run.effect(Upgrade.ARMOR));
        run.health = Math.max(0, run.health - amount);
        run.invulnerable = battle.versus ? 0.30f : 0.82f;
        battle.shake = 3.2f;
        battle.popups.add(new Popup(pos, "-" + amount, EMBER));
        if (run.health == 0 && run.has(Upgrade.PHOENIX) && !run.revived) {
            run.revived = true;
            run.health = Math.round(run.maxHealth * run.effect(Upgrade.PHOENIX) / 100f);
            run.invulnerable = 2;
            run.notice("Phoenix revived you!");
            battle.sound.play(Cue.POTION);
        } else {
            if (!alive() && !battle.versus) resetSpells();
            battle.sound.play(Cue.HURT);
        }
        return true;
    }
}
