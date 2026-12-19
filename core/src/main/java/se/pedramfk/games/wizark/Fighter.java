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
import java.util.List;

import static se.pedramfk.games.wizark.Battle.BEAM_LENGTH;
import static se.pedramfk.games.wizark.Battle.SLAM_RADIUS;
import static se.pedramfk.games.wizark.GroveArt.Icon.*;

/** Per-wizard combat state, independent of the sprite and input device. */
final class Fighter {
    private static final float CHANNEL_TURN_SPEED = 42; // Degrees per second.
    private static final float BEAM_WINDUP = 0.165f;
    static final float BEAM_FADE = 0.28f;

    static final class SunrayImpact {
        static final float DURATION = 0.28f;
        final Vector2 pos;
        final float angle;
        float life = DURATION;

        SunrayImpact(Vector2 pos, float angle) {
            this.pos = pos.cpy();
            this.angle = angle;
        }
    }

    private final Battle battle;
    final RunState run;
    final GrovePaths paths;
    final int index;
    final ControllerRumble rumble = new ControllerRumble();
    final Vector2 pos = new Vector2();
    final Vector2 spellOrigin = new Vector2(), beamEnd = new Vector2(), slamOrigin = new Vector2();
    final Vector2 rayDirection = new Vector2();
    final List<SunrayImpact> sunrayImpacts = new ArrayList<>();
    private final Vector2 slamCastOrigin = new Vector2();
    private final Vector2 aimTarget = new Vector2(), dashStart = new Vector2();
    private final Vector2 strikeDirection = new Vector2();
    private int volleys;
    private float spellDelay, echoDelay, rayTick;
    private Ability charging;
    private boolean dashing, beamHeld;
    boolean dodging, sunrayBeam;
    float beamTime, slamTime, rescue;
    private boolean dashRewarded;
    private Ability bufferedSpell;
    private float bufferTime;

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
        return cast(spell, aim, false);
    }

    // Let a tap in the final frames of a jump, cast or cooldown carry into the next action.
    // Held Strike is continuous and must never displace a deliberate tap.
    Ability nextSpell(Ability input, boolean locked, float dt) {
        if ((bufferTime -= dt) <= 0) bufferedSpell = null;
        if (input != null && input != Ability.BOLT) {
            bufferedSpell = input;
            bufferTime = 0.13f;
        }
        if (locked) return null;
        if (bufferedSpell == null) return input;
        float remaining = run.cooldown(bufferedSpell);
        if (remaining > 0 && remaining <= bufferTime) return null;
        Ability next = bufferedSpell;
        bufferedSpell = null;
        return next;
    }

    void evadeProjectile() {
        if (!dashing || dashRewarded || !alive()) return;
        dashRewarded = true;
        run.mana = Math.min(run.maxMana, run.mana + 6);
        battle.popups.add(new Popup(pos, "EVADE +6 MP", MANA));
        battle.sound.play(Cue.SHIELD);
        rumble.pulse(0.27f, 0.1f);
    }

    boolean cast(Ability spell, Vector2 aim, boolean continuingStrike) {
        if (!alive() || battle.countdown > 0 || charging != null || !run.cast(spell)) return false;
        if (run.tutorial && run.lesson == 1 + spell.ordinal()) run.lesson++;
        switch (spell) {
            case BOLT:
                strikeDirection.set(aim);
                volleys++;
                int damage = run.damage;
                if (volleys % 4 == 0) damage += Math.round(damage * run.effect(Upgrade.FOURTH) / 100f);
                fire(aim, 0, damage);
                if (run.frenzy > 0) {
                    fire(aim, -13, damage / 2);
                    fire(aim, 13, damage / 2);
                }
                else if (run.has(Upgrade.FORK)) {
                    int sideDamage = Math.round(damage * run.effect(Upgrade.FORK) / 100f);
                    fire(aim, -10, sideDamage);
                    fire(aim, 10, sideDamage);
                }
                battle.sound.play(Cue.BOLT);
                break;
            case DASH:
                dashRewarded = false;
                rumble.pulse(0.15f, 0.07f);
                battle.sound.play(Cue.DASH);
                break;
            case SLAM:
                // Match the impact frame in the slam animation.
                charging = spell;
                slamCastOrigin.set(pos);
                spellDelay = 0.22f;
                break;
            case BEAM:
                charging = spell;
                spellOrigin.set(pos);
                boolean followStrike = continuingStrike && !strikeDirection.isZero();
                rayDirection.set(followStrike ? strikeDirection : aim);
                beamEnd.set(pos).mulAdd(rayDirection, BEAM_LENGTH);
                beamTime = 0;
                spellDelay = BEAM_WINDUP;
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
        return SLAM_RADIUS + 22 * run.level(Upgrade.QUAKE);
    }

    float strikeRadius() {
        return 6 * run.level(Upgrade.WIDE);
    }

    float sunrayCharge() {
        if (charging != Ability.BEAM || !run.has(Upgrade.CHANNEL) || !beamHeld) return 0;
        return 1 - spellDelay / BEAM_WINDUP;
    }

    private void release() {
        boolean slam = charging == Ability.SLAM;
        charging = null;
        if (slam) {
            slamOrigin.set(slamCastOrigin);
            shockwave(1f);
            if (run.has(Upgrade.ECHO)) echoDelay = 0.6f;
            return;
        }
        sunrayBeam = run.has(Upgrade.CHANNEL) && beamHeld;
        if (sunrayBeam) {
            run.channelTime = RunState.CHANNEL_SECONDS;
            rayTick = 0.2f;
            battle.shake = Math.max(battle.shake, 4.2f);
            rumble.pulse(0.36f, 0.15f);
        } else {
            battle.sound.play(Cue.BEAM);
        }
        fireBeam(Math.round(run.damage * 4 * (1 + run.effect(Upgrade.PRISM) / 100f)));
    }

    private void channel(float dt) {
        run.channelTime = beamHeld ? Math.max(0, run.channelTime - dt) : 0;
        if (run.channelTime <= 0) {
            beamTime = BEAM_FADE;
            return;
        }
        // A low sustained vibration and a stronger beat on each damage tick, even on a miss.
        battle.shake = Math.max(battle.shake, 1.15f + 0.15f * run.level(Upgrade.CHANNEL));
        if (!aimTarget.isZero()) {
            float angle = MathUtils.atan2(rayDirection.crs(aimTarget), rayDirection.dot(aimTarget)) * MathUtils.radiansToDegrees;
            float limit = CHANNEL_TURN_SPEED * dt;
            rayDirection.rotateDeg(MathUtils.clamp(angle, -limit, limit));
            beamEnd.set(spellOrigin).mulAdd(rayDirection, BEAM_LENGTH);
        }
        if ((rayTick -= dt) > 0) return;
        if (run.mana < RunState.CHANNEL_DRAIN) {
            run.channelTime = 0;
            beamTime = BEAM_FADE;
            run.notice("Beam depleted  /  Drink mana");
            return;
        }
        rayTick += 0.2f;
        battle.shake = Math.max(battle.shake, 2.15f);
        run.mana -= RunState.CHANNEL_DRAIN;
        float multiplier = (1 + 0.25f * run.level(Upgrade.CHANNEL)) * (1 + run.effect(Upgrade.PRISM) / 100f);
        fireBeam(Math.round(run.damage * multiplier));
    }

    private void fireBeam(int damage) {
        beamTime = BEAM_FADE;
        if (battle.versus) {
            Fighter rival = battle.other(this);
            if (Intersector.distanceSegmentPoint(spellOrigin, beamEnd, rival.pos) < 11 + beamRadius()) {
                // A duel beam hits for 2.5 strikes. The campaign beam hits for four.
                if (rival.hurt(Math.round(damage * 0.625f), this) && sunrayBeam) markSunrayImpact(rival.pos);
            }
        }
        for (Foe foe : battle.foes) {
            if (foe.summon <= 0 && foe.health > 0 &&
                    Intersector.distanceSegmentPoint(spellOrigin, beamEnd, foe.pos) < foe.radius() + beamRadius()) {
                if (sunrayBeam) markSunrayImpact(foe.pos);
                battle.hit(this, foe, damage);
            }
        }
        if (battle.treasure != null) {
            for (Vector2 barrel : new ArrayList<>(battle.treasure.state.barrels)) {
                if (Intersector.distanceSegmentPoint(spellOrigin, beamEnd, barrel) < 14 + beamRadius()) battle.explode(this, barrel);
            }
        }
    }

    private void markSunrayImpact(Vector2 position) {
        sunrayImpacts.add(new SunrayImpact(position, rayDirection.angleDeg()));
    }

    private void shockwave(float power) {
        slamTime = 0.34f;
        battle.shake = Math.max(battle.shake, power * 3);
        rumble.pulse(0.26f + 0.24f * power, 0.21f);
        battle.sound.play(Cue.SLAM);
        float radius = slamRadius();
        int level = run.level(Upgrade.QUAKE);
        battle.shots.removeIf(shot -> (shot.hostile || (battle.versus && shot.owner != this))
                && shot.pos.dst(slamOrigin) < radius);
        if (battle.versus) {
            Fighter rival = battle.other(this);
            if (rival.pos.dst(slamOrigin) < radius + 11) rival.hurt(Math.round(run.damage * 2 * power), this);
        }
        for (Foe foe : battle.foes) {
            if (foe.summon > 0 || foe.health <= 0 || foe.pos.dst(slamOrigin) >= radius + foe.radius()) continue;
            stun(foe, (foe.boss ? 0.3f + level * 0.08f : 1.5f + level * 0.2f) * power);
            battle.hit(this, foe, Math.round(run.damage * (2 + 1.2f * level) * power));
        }
        if (battle.treasure != null) {
            for (Vector2 barrel : new ArrayList<>(battle.treasure.state.barrels)) {
                if (barrel.dst(slamOrigin) <= radius + 14) battle.explode(this, barrel);
            }
        }
    }

    private void stun(Foe foe, float duration) {
        if (foe.stunRecovery > 0) return;
        if (foe.boss) foe.stunRecovery = 2.5f;
        foe.stun = Math.max(foe.stun, duration);
        foe.charge = foe.windup = 0;
    }

    void advanceSpells(float dt) {
        beamTime = Math.max(0, beamTime - dt);
        slamTime = Math.max(0, slamTime - dt);
        if (dashing && run.has(Upgrade.RAMMING)) {
            for (Foe foe : battle.foes) {
                if (foe.summon > 0 || Intersector.distanceSegmentPoint(dashStart, pos, foe.pos) > foe.radius() + 11) continue;
                int rank = run.level(Upgrade.RAMMING);
                stun(foe, foe.boss ? 0.2f + 0.1f * rank : 1.2f + 0.25f * rank);
            }
        }
        if (run.channelTime > 0) channel(dt);
        if (echoDelay > 0 && (echoDelay -= dt) <= 0) shockwave(run.effect(Upgrade.ECHO) / 100f);
        if (charging != null && (spellDelay -= dt) <= 0) release();
    }

    void resetSpells() {
        bufferedSpell = null;
        charging = null;
        sunrayBeam = false;
        strikeDirection.setZero();
        dodging = dashing = beamHeld = false;
        echoDelay = beamTime = slamTime = run.channelTime = rescue = 0;
    }

    boolean hurt(int amount) {
        return hurt(amount, null);
    }

    boolean hurt(int amount, Fighter attacker) {
        if (run.tutorial || run.health <= 0 || run.invulnerable > 0 || dodging) return false;

        if (run.has(Upgrade.AEGIS) && run.shieldCooldown <= 0) {
            run.shieldCooldown = run.effect(Upgrade.AEGIS);
            run.invulnerable = 0.6f;
            battle.popups.add(new Popup(pos, "BLOCK", MANA));
            battle.sound.play(Cue.SHIELD);
            return false;
        }

        amount = Math.round(amount * (1 + Math.min(1.8f, Math.max(0, battle.run.wave - 5) * 0.03f)));
        amount = Math.max(1, amount - run.effect(Upgrade.ARMOR));
        int damage = Math.min(run.health, amount);
        run.health -= damage;
        rumble.hitTaken(damage, run.maxHealth);
        if (attacker != null && attacker != this) attacker.rumble.hitDealt(damage);
        run.invulnerable = battle.versus ? 0.30f : 0.82f;
        battle.shake = Math.max(battle.shake, Math.min(4.5f, 2.3f + damage * 0.065f));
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
