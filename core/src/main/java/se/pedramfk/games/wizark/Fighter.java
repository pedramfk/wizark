package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import se.pedramfk.games.wizark.Battle.Foe;
import se.pedramfk.games.wizark.Battle.Popup;
import se.pedramfk.games.wizark.Battle.Shot;
import se.pedramfk.games.wizark.GroveSound.Cue;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import java.util.ArrayList;
import java.util.List;

import static se.pedramfk.games.wizark.Battle.BEAM_LENGTH;
import static se.pedramfk.games.wizark.Battle.SLAM_RADIUS;
import static se.pedramfk.games.wizark.GroveArt.Icon.*;

/** Per-wizard combat state, independent of the sprite and input device. */
final class Fighter {

    private static final float CHANNEL_TURN_SPEED = 42; // Degrees per second.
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
    final Tempest tempest;
    final Pyre pyre;
    final Druid druid;
    final Bastion bastion;
    final GroundAim placement;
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
    private boolean dashRewarded, impactSpent;
    private Ability bufferedSpell;
    private float bufferTime;

    Fighter(Battle battle, int index, RunState run, GrovePaths paths, float x, float y) {
        this.battle = battle;
        this.index = index;
        this.run = run;
        tempest = run.hero == Hero.TEMPEST ? new Tempest(this, battle) : null;
        pyre = run.hero == Hero.PYRE ? new Pyre(this, battle) : null;
        druid = run.hero == Hero.DRUID ? new Druid(this, battle) : null;
        bastion = run.hero == Hero.BASTION ? new Bastion(this, battle) : null;
        placement = tempest != null ? tempest : bastion;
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
        // Start protection when the dash animation releases the player. Jump evasion is separate.
        if (dashing && !dash && run.has(Upgrade.AFTERGLOW)) {
            run.afterglow = run.effect(Upgrade.AFTERGLOW) / 1000f;
        }
        dashing = dash;
        beamHeld = holdBeam;
        if (charging == Ability.BEAM && run.has(Upgrade.QUICK_BEAM)) spellOrigin.set(pos);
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
        if (input != null && !input.repeats(run.hero)) {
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
        if (!alive() || battle.countdown > 0 || charging != null || ramming()) return false;
        if (bastion != null && spell == Ability.BEAM && !bastion.prepareTower(aim)) return false;
        if (!run.cast(spell)) return false;
        if (run.tutorial && run.lesson == spell.lesson) run.lesson++;
        if (spell.windup(run) > 0) {
            charging = spell;
            spellDelay = spell.windup(run);
        }
        spell.start(this, aim, continuingStrike);
        return true;
    }

    void strike(Vector2 aim) {
        strikeDirection.set(aim);
        volleys++;
        int damage = tempest == null ? run.damage : Math.round(run.damage * 0.95f);
        if (pyre != null) damage += run.effect(Upgrade.KINDLE);
        if (druid != null) damage += run.effect(Upgrade.BARBS);
        if (volleys % 4 == 0) damage += Math.round(damage * run.effect(Upgrade.FOURTH) / 100f);
        if (bastion != null) {
            bastion.startRam(aim, damage);
            return;
        }
        // Shots resolve newest first. In duels the center hit should get priority over
        // a weaker side bolt on the same frame, before hit immunity starts.
        if (!battle.versus) fire(aim, 0, damage);
        if (run.frenzy > 0) {
            fire(aim, -13, damage / 2);
            fire(aim, 13, damage / 2);
        } else if (run.has(Upgrade.FORK)) {
            int sideDamage = Math.round(damage * run.effect(Upgrade.FORK) / 100f);
            fire(aim, -10, sideDamage);
            fire(aim, 10, sideDamage);
        }
        if (battle.versus) fire(aim, 0, damage);
        battle.sound.play(Cue.BOLT);
    }

    void strikeHit(Vector2 point) {
        if (pyre != null) pyre.stoke();
        if (druid != null) druid.plant(point);
    }

    void dash() {
        if (tempest != null) tempest.startSurge();
        if (pyre != null) pyre.stoke();
        if (druid != null) druid.plant(pos);
        dashRewarded = false;
        impactSpent = false;
        rumble.pulse(0.15f, 0.07f);
        battle.sound.play(Cue.DASH);
    }

    void beginSlam(Vector2 aim) {
        slamCastOrigin.set(pos);
        if (tempest != null) slamCastOrigin.mulAdd(aim, 76);
    }

    void beginBeam(Vector2 aim, boolean continuingStrike) {
        spellOrigin.set(pos);
        if (bastion != null) {
            rayDirection.set(aim);
            bastion.build();
            return;
        }
        boolean followStrike = continuingStrike && !strikeDirection.isZero();
        rayDirection.set(followStrike ? strikeDirection : aim);
        if (tempest != null) {
            tempest.aimStorm(rayDirection);
            return;
        }
        beamTime = 0;
    }

    private void updateBeamEnd() {
        float length = BEAM_LENGTH + (sunrayBeam ? 0 : run.effect(Upgrade.REACH));
        beamEnd.set(spellOrigin).mulAdd(rayDirection, length);
    }

    private void fire(Vector2 aim, float angle, int damage) {
        battle.shots.add(new Shot(pos, aim.cpy().rotateDeg(angle).scl(tempest == null ? 420 : 460), damage, this));
    }

    float beamRadius() {
        float base = !battle.versus ? 10 : druid != null ? 16 : 20;
        return base + run.level(Upgrade.PRISM) * (10f / 3);
    }

    float slamRadius() {
        //return (tempest == null ? SLAM_RADIUS : 82) + run.effect(Upgrade.QUAKE) + run.effect(Upgrade.SHOCKWAVE);
        return (tempest == null ? SLAM_RADIUS : 82) + run.effect(Upgrade.QUAKE);
    }

    float strikeRadius() {
        return run.effect(Upgrade.WIDE);
    }

    float sunrayCharge() {
        if (run.hero != Hero.WIZARD || charging != Ability.BEAM || !run.has(Upgrade.CHANNEL) || !beamHeld) return 0;
        return 1 - spellDelay / charging.windup(run);
    }

    void releaseSlam() {
        slamOrigin.set(slamCastOrigin);
        boolean hitRival = shockwave(1f);
        if (pyre != null) pyre.forge();
        if (druid != null) druid.bloom(hitRival);
        if (run.has(Upgrade.ECHO)) echoDelay = 0.6f;
    }

    void releaseBeam() {
        if (tempest != null) {
            tempest.strikeStorm();
            return;
        }
        sunrayBeam = run.hero == Hero.WIZARD && run.has(Upgrade.CHANNEL) && beamHeld;
        updateBeamEnd();
        float power = pyre != null ? pyre.ignite() : druid != null ? (battle.versus ? 3.25f : 3f) : 4f;
        int mastery = pyre != null || druid != null ? run.effect(Upgrade.CHANNEL) : 0;
        int flare = sunrayBeam ? 0 : run.effect(Upgrade.FLARE);
        float damage = run.damage * power * spellMultiplier(mastery, flare);
        if (sunrayBeam) {
            run.channelTime = run.channelDuration();
            rayTick = Ability.CHANNEL_INTERVAL;
            battle.shake = Math.max(battle.shake, 4.2f);
            rumble.pulse(0.36f, 0.15f);
        } else {
            run.refundBeamCooldown();
            battle.sound.play(Cue.BEAM);
        }
        fireBeam(Math.round(damage));
    }

    // Add duel bonuses so a fully upgraded spell cannot multiply multiple damage boosts.
    float spellMultiplier(int mastery, int bonus) {
        int prism = run.effect(Upgrade.PRISM);
        if (battle.versus) return 1 + (prism + mastery + bonus) / 100f;
        return (1 + prism / 100f) * (1 + mastery / 100f) * (1 + bonus / 100f);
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
            updateBeamEnd();
        }
        if ((rayTick -= dt) > 0) return;
        if (run.mana < Ability.CHANNEL_DRAIN) {
            run.channelTime = 0;
            beamTime = BEAM_FADE;
            run.notice("Beam depleted  /  Drink mana");
            return;
        }
        rayTick += Ability.CHANNEL_INTERVAL;
        battle.shake = Math.max(battle.shake, 2.15f);
        run.mana -= Ability.CHANNEL_DRAIN;
        float multiplier = spellMultiplier(run.effect(Upgrade.CHANNEL), 0);
        // Duel hit immunity filters out every other Sunray tick.
        fireBeam(Math.round(run.damage * multiplier * (battle.versus ? 1.15f : 1)));
    }

    private boolean inBeam(Vector2 point, float radius) {
        if (pyre != null) return pyre.inCone(point, radius);
        return Intersector.distanceSegmentPoint(spellOrigin, beamEnd, point) < radius + beamRadius();
    }

    private void fireBeam(int damage) {

        beamTime = BEAM_FADE;

        if (battle.versus) {
            Fighter rival = battle.other(this);
            for (Tower tower : battle.towers) {
                if (tower.owner != this && inBeam(tower.pos, Tower.RADIUS)) tower.hit(Math.round(damage * 0.625f));
            }
            if (inBeam(rival.pos, 11) && magicHit(rival, Math.round(damage * 0.625f))) {
                if (sunrayBeam) markSunrayImpact(rival.pos);
                if (druid != null) {
                    rival.run.rootTime = Math.max(rival.run.rootTime, druid.root(true));
                    druid.plant(rival.pos);
                }
            }
        }

        for (Foe foe : battle.foes) {

            if (foe.summon <= 0 && foe.health > 0 && inBeam(foe.pos, foe.radius())) {

                if (sunrayBeam) markSunrayImpact(foe.pos);
                if (druid != null) {
                    foe.rootTime = Math.max(foe.rootTime, druid.root(foe.boss));
                    druid.plant(foe.pos);
                }

                magicHit(foe, damage);

            }

        }

        if (battle.treasure != null) {
            for (Vector2 barrel : new ArrayList<>(battle.treasure.state.barrels)) {
                if (inBeam(barrel, 14)) battle.explode(this, barrel);
            }
        }

    }

    boolean magicHit(Fighter rival, int damage) {
        // Keep stacking useful without letting a fully charged Blaze or quick beam
        // erase a full 120 HP bar when the rival hasn't drafted Heart.
        int threshold = rival.run.maxHealth * 3 / 4;
        if (damage > threshold) damage = threshold + Math.round((damage - threshold) / 3f);
        if (!rival.hurt(damage, this)) return false;
        if (run.has(Upgrade.FROST_BEAM)) {
            rival.slow(run.effect(Upgrade.FROST_BEAM) / 100f, 2);
        }
        return true;
    }

    void magicHit(Foe foe, int damage) {
        battle.hit(this, foe, damage);
        if (run.has(Upgrade.FROST_BEAM)) {
            float slow = run.effect(Upgrade.FROST_BEAM) / 100f;
            foe.applySlow(foe.boss ? slow * 0.5f : slow, 2f);
        }
    }

    private void markSunrayImpact(Vector2 position) {
        sunrayImpacts.add(new SunrayImpact(position, rayDirection.angleDeg()));
    }

    private boolean shockwave(float power) {
        slamTime = 0.34f;
        battle.shake = Math.max(battle.shake, power * 3);
        rumble.pulse(0.26f + 0.24f * power, 0.21f);
        battle.sound.play(Cue.SLAM);
        float radius = slamRadius();
        int level = run.level(Upgrade.QUAKE);
        if (bastion != null) power *= 0.65f;

        battle.shots.removeIf(shot -> (shot.hostile || (battle.versus && shot.owner != this))
                && shot.pos.dst(slamOrigin) < radius);

        boolean hitRival = false;
        if (battle.versus) {
            Fighter rival = battle.other(this);
            int damage = Math.round(run.damage * (2 + 0.3f * level) * power);
            battle.hitTowers(this, slamOrigin, radius, damage);
            if (rival.pos.dst(slamOrigin) < radius + 11) {
                hitRival = rival.hurt(damage, this);
                if (hitRival && bastion != null) rival.slow(0.45f, 2);
                if (hitRival && level > 0) rival.stun((0.3f + level * 0.08f) * power);
            }
        }

        // For each enemy
        for (Foe foe : battle.foes) {

            if (foe.summon > 0 || foe.health <= 0 || foe.pos.dst(slamOrigin) >= radius + foe.radius()) {
                continue;
            }

            if (bastion != null) foe.applySlow(foe.boss ? 0.225f : 0.45f, 2);
            if (bastion == null || level > 0)
                stun(foe, (foe.boss ? 0.3f + level * 0.08f : 1.5f + level * 0.2f) * power);

            battle.hit(this, foe, Math.round(run.damage * (2 + 1.2f * level) * power));

        }

        if (battle.treasure != null) {
            for (Vector2 barrel : new ArrayList<>(battle.treasure.state.barrels)) {
                if (barrel.dst(slamOrigin) <= radius + 14) battle.explode(this, barrel);
            }
        }
        return hitRival;
    }

    boolean ramming() { return bastion != null && bastion.ramming(); }

    void slow(float amount, float seconds) {
        run.frostSlow = Math.max(run.frostSlow, amount);
        run.chilled = Math.max(run.chilled, seconds);
    }

    void stun(float duration) {
        if (!alive()) return;
        run.stunTime = Math.max(run.stunTime, duration);
        charging = bufferedSpell = null;
        run.channelTime = 0;
        if (placement != null) placement.cancel();
        if (bastion != null) bastion.finishRam();
        if (tempest != null) {
            tempest.warning = 0;
        }
    }

    void stun(Foe foe, float duration) {
        if (foe.stunRecovery > 0) return;
        if (foe.boss) foe.stunRecovery = 2.5f;
        foe.stun = Math.max(foe.stun, duration);
        foe.charge = foe.windup = 0;
    }

    void advanceSpells(float dt) {
        if (bastion != null) bastion.advance(dt);
        if (tempest != null) tempest.advance(dt);
        if (pyre != null) pyre.advance(dt);
        if (druid != null) druid.advance(dt);
        beamTime = Math.max(0, beamTime - dt);
        slamTime = Math.max(0, slamTime - dt);
        if (dashing && run.has(Upgrade.RAMMING)) {
            if (battle.versus && !impactSpent) {
                Fighter rival = battle.other(this);
                if (Intersector.distanceSegmentPoint(dashStart, pos, rival.pos) <= 22) {
                    impactSpent = true;
                    if (!rival.blocksHit()) rival.stun(0.2f + 0.1f * run.effect(Upgrade.RAMMING));
                }
            }
            for (Foe foe : battle.foes) {
                if (foe.summon > 0 || Intersector.distanceSegmentPoint(dashStart, pos, foe.pos) > foe.radius() + 11) continue;
                int rank = run.effect(Upgrade.RAMMING);
                stun(foe, foe.boss ? 0.2f + 0.1f * rank : 1.2f + 0.25f * rank);
            }
        }
        if (run.channelTime > 0) channel(dt);
        if (echoDelay > 0 && (echoDelay -= dt) <= 0) shockwave(run.effect(Upgrade.ECHO) / 100f);
        if (charging != null && (spellDelay -= dt) <= 0) {
            Ability ready = charging;
            charging = null;
            ready.release(this);
        }
    }

    void resetSpells() {
        if (bastion != null) bastion.reset();
        if (tempest != null) tempest.reset();
        if (pyre != null) pyre.reset();
        if (druid != null) druid.reset();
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

    boolean blocksHit() {
        if (run.tutorial || run.health <= 0 || run.invulnerable > 0 || run.afterglow > 0 || dodging) return true;

        if (run.has(Upgrade.AEGIS) && run.shieldCooldown <= 0) {
            run.shieldCooldown = run.effect(Upgrade.AEGIS);
            run.invulnerable = battle.versus ? 0.30f : 0.6f;
            battle.popups.add(new Popup(pos, "BLOCK", MANA));
            battle.sound.play(Cue.SHIELD);
            return true;
        }
        return false;
    }

    boolean hurt(int amount, Fighter attacker) {
        return hurt(amount, attacker, false);
    }

    boolean hurt(int amount, Fighter attacker, boolean continuous) {
        if (blocksHit()) return false;

        if (battle.versus && attacker != null && attacker != this) {
            if (run.lowHealth()) amount += Math.round(amount * attacker.run.effect(Upgrade.EXECUTE) / 100f);
            attacker.run.triggerCombatBonuses();
        }

        // Hostile hits and zones have no wizard owner. Barrels and duel spells do.
        float base = attacker == null && !battle.versus ? battle.run.difficulty.damage(amount) : amount;
        amount = Math.round(base * (1 + Math.min(1.8f, Math.max(0, battle.run.wave - 5) * 0.03f)));
        if (bastion != null) amount = Math.round(amount * 0.8f);
        amount = Math.max(1, amount - run.effect(Upgrade.ARMOR));
        int damage = Math.min(run.health, amount);
        run.health -= damage;
        rumble.hitTaken(damage, run.maxHealth);
        if (attacker != null && attacker != this) attacker.rumble.hitDealt(damage);
        // Burn ticks and Ram contact must not shield the rival from the next direct attack.
        if (!continuous) run.invulnerable = battle.versus ? 0.30f : 0.82f;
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
