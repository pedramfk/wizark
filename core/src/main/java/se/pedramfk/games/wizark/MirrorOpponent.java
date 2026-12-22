package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.Vector2;

import static se.pedramfk.games.wizark.Ability.*;

/** Virtual controls for the second fighter. The ordinary player code executes every action. */
final class MirrorOpponent {
    final Vector2 move = new Vector2(), aim = new Vector2();
    Ability spell;
    boolean heal, restore, jump, holdBeam;
    private float nextDecision, nextAttack = 1.65f, nextEvade, holdUntil, turnAt = 1.7f;
    private int side = 1;
    private final Vector2 lastTarget = new Vector2(), velocity = new Vector2();
    private float lastSample;

    void update(Battle battle, boolean locked) {
        Fighter self = battle.fighters[1], rival = battle.fighters[0];
        RunState run = self.run;
        float now = run.time;
        spell = null;
        heal = restore = jump = false;
        holdBeam = now < holdUntil;
        if (battle.countdown > 0 || !self.alive() || !rival.alive() || self.ramming() || run.stunTime > 0 || now < nextDecision) return;

        // Give the player time to change direction between the copy's aim updates.
        boolean easy = run.difficulty == Difficulty.EASY, hard = run.difficulty == Difficulty.HARD;
        float reaction = easy ? 0.60f : hard ? 0.30f : 0.45f;
        nextDecision = now + reaction;
        float distance = self.pos.dst(rival.pos);
        aim.set(rival.pos).sub(self.pos).nor();
        if (aim.isZero()) aim.set(-1, 0);
        if (distance > 0 && lastSample > 0) {
            // Easy and Normal trail a moving target. Only Hard anticipates a sidestep.
            float lead = easy ? -0.16f : hard ? Math.min(0.06f, distance / 500f) : -0.08f;
            velocity.set(rival.pos).sub(lastTarget).scl(1 / (now - lastSample)).limit(150);
            aim.scl(distance).mulAdd(velocity, lead).nor();
        }
        lastTarget.set(rival.pos);
        lastSample = now;
        heal = run.healthPotions > 0 && run.healDelay == 0 && run.health <= run.maxHealth * 0.4f;
        restore = !heal && run.manaPotions > 0 && run.manaDelay == 0 && run.mana < 24;
        if (locked) return;

        boolean danger = now >= nextEvade && threatened(battle, self, rival);
        Battle.Drop pickup = usefulDrop(battle, self);
        if (!danger && (pickup != null || distance > (self.bastion == null ? 285 : self.bastion.distance()))) {
            self.paths.target(pickup != null ? pickup.pos : rival.pos);
            self.paths.steer(self.pos, move);
            move.scl(easy ? 0.65f : hard ? 0.95f : 0.8f);
        } else {
            // Circle at casting distance, reversing at walls and periodically changing direction.
            if (now >= turnAt || !battle.collisions.walkable(self.pos.x - side * aim.y * 45, self.pos.y + side * aim.x * 45)) {
                side = -side;
                turnAt = now + 1.7f;
            }
            move.set(-aim.y * side, aim.x * side).mulAdd(aim, distance < 145 ? -1 : 0.25f).nor();
            if (!danger) move.scl(easy ? 0.38f : hard ? 0.67f : 0.5f);
        }
        if (danger) {
            if (run.rootTime <= 0 && ready(run, DASH)) spell = DASH;
            else jump = true;
            // Leave an opening after a dodge instead of immediately chaining dash and jump.
            nextEvade = now + (easy ? 2.8f : hard ? 1.8f : 2.2f);
            nextAttack = Math.max(nextAttack, now + 1.05f);
            return;
        }
        if (now < nextAttack || rival.dodging || rival.run.invulnerable > 0.25f) return;
        boolean useSpecial = now >= (easy ? 6.6f : hard ? 4.2f : 5.2f);
        float slamRange = self.slamRadius() + (self.tempest == null ? 0 : 76);
        boolean seedHit = self.druid != null && self.druid.covers(rival.pos, 11);
        float reach = self.tempest != null ? self.tempest.reach() : self.pyre != null ? self.pyre.range()
                : Battle.BEAM_LENGTH + run.effect(Upgrade.REACH);
        if (useSpecial && distance < 115 && (run.has(Upgrade.RAMMING) || run.has(Upgrade.BURN)) && run.rootTime <= 0
                && ready(run, DASH) && !ready(run, SLAM)) {
            move.set(aim);
            spell = DASH;
        } else if (useSpecial && (distance < slamRange - 10 || seedHit) && ready(run, SLAM)
                && !(seedHit && ready(run, BEAM) && distance < reach)) {
            spell = SLAM;
        } else if (useSpecial && ready(run, BEAM) && distance < reach) {
            spell = BEAM;
            if (run.hero == Hero.WIZARD && run.has(Upgrade.CHANNEL) && distance < Battle.BEAM_LENGTH
                    && run.mana >= run.cost(BEAM) + Ability.CHANNEL_RATE) {
                holdBeam = true;
                holdUntil = now + (run.has(Upgrade.SUSTAIN) ? BEAM.windup(run) + run.channelDuration() : 0.85f);
            }
        } else if (distance < 590 && ready(run, BOLT) && (self.bastion == null || run.rootTime <= 0)) {
            spell = BOLT;
            // Slow down for one decision after firing so the player can return fire.
            move.scl(0.25f);
        }
        if (spell != null) nextAttack = now + (easy ? 2.25f : hard ? 1.13f : 1.76f);
    }

    private Battle.Drop usefulDrop(Battle battle, Fighter self) {
        Battle.Drop nearest = null;
        float distance = 260 * 260;
        for (Battle.Drop drop : battle.drops) {
            if (drop.kind == GroveArt.Icon.HEALTH && self.run.health > self.run.maxHealth * 0.65f) continue;
            if (drop.kind == GroveArt.Icon.MANA && self.run.mana > self.run.maxMana * 0.4f) continue;
            float gap = self.pos.dst2(drop.pos);
            if (gap < distance) {
                nearest = drop;
                distance = gap;
            }
        }
        return nearest;
    }

    private boolean ready(RunState run, Ability ability) {
        return run.cooldown(ability) <= 0 && run.mana >= run.cost(ability);
    }

    private boolean threatened(Battle battle, Fighter self, Fighter rival) {
        if (rival.tempest != null && rival.tempest.active()
                && self.pos.dst(rival.tempest.center) < rival.tempest.radius() + 10) return true;
        for (Battle.Shot shot : battle.shots) {
            if (shot.owner != rival) continue;
            float dx = self.pos.x - shot.pos.x, dy = self.pos.y - shot.pos.y;
            float time = (dx * shot.velocity.x + dy * shot.velocity.y) / shot.velocity.len2();
            if (time > 0 && time < 0.24f && Vector2.len(dx - time * shot.velocity.x, dy - time * shot.velocity.y)
                    < 21 + rival.strikeRadius()) return true;
        }
        return false;
    }
}
