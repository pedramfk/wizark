package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.Vector2;

import static se.pedramfk.games.wizark.Ability.*;

/** Virtual controls for the second fighter. The ordinary player code executes every action. */
final class MirrorOpponent {
    final Vector2 move = new Vector2(), aim = new Vector2();
    Ability spell;
    boolean heal, restore, jump, holdBeam;
    private float nextDecision, nextAttack = 1.1f, nextEvade, holdUntil, turnAt = 1.7f;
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
        if (battle.countdown > 0 || !self.alive() || !rival.alive() || now < nextDecision) return;

        // Give the player time to change direction between the copy's aim updates.
        boolean easy = run.difficulty == Difficulty.EASY, hard = run.difficulty == Difficulty.HARD;
        float reaction = easy ? 0.48f : hard ? 0.22f : 0.34f;
        nextDecision = now + reaction;
        float distance = self.pos.dst(rival.pos);
        aim.set(rival.pos).sub(self.pos).nor();
        if (aim.isZero()) aim.set(-1, 0);
        if (distance > 0 && lastSample > 0 && !easy) {
            // Lead moving targets a little, using only positions seen on previous decisions.
            float lead = Math.min(0.18f, distance / 500f) * (hard ? 1 : 0.5f);
            velocity.set(rival.pos).sub(lastTarget).scl(1 / (now - lastSample)).limit(150);
            aim.scl(distance).mulAdd(velocity, lead).nor();
        }
        lastTarget.set(rival.pos);
        lastSample = now;
        heal = run.healthPotions > 0 && run.healDelay == 0 && run.health <= run.maxHealth * 0.55f;
        restore = !heal && run.manaPotions > 0 && run.manaDelay == 0 && run.mana < 24;
        if (locked) return;

        boolean danger = now >= nextEvade && threatened(battle, self, rival);
        if (distance > 285 && !danger) {
            self.paths.target(rival.pos);
            self.paths.steer(self.pos, move);
        } else {
            // Circle at casting distance, reversing at walls and periodically changing direction.
            if (now >= turnAt || !battle.collisions.walkable(self.pos.x - side * aim.y * 45, self.pos.y + side * aim.x * 45)) {
                side = -side;
                turnAt = now + 1.7f;
            }
            move.set(-aim.y * side, aim.x * side).mulAdd(aim, distance < 145 ? -1 : 0.25f).nor();
            if (!danger) move.scl(easy ? 0.5f : hard ? 0.8f : 0.65f);
        }
        if (danger) {
            if (ready(run, DASH)) spell = DASH;
            else jump = true;
            // Leave an opening after a dodge instead of immediately chaining dash and jump.
            nextEvade = now + 1.35f;
            nextAttack = Math.max(nextAttack, now + 0.7f);
            return;
        }
        if (now < nextAttack || rival.dodging || rival.run.invulnerable > 0.25f) return;
        float slamRange = self.slamRadius() + (self.tempest == null ? 0 : 76);
        if (distance < slamRange - 10 && ready(run, SLAM)) {
            spell = SLAM;
        } else if (now >= 3.2f && ready(run, BEAM)
                && distance < (self.tempest == null ? Battle.BEAM_LENGTH + run.effect(Upgrade.REACH) : Tempest.REACH)) {
            spell = BEAM;
            if (self.tempest == null && run.has(Upgrade.CHANNEL) && distance < Battle.BEAM_LENGTH
                    && run.mana >= run.cost(BEAM) + Ability.CHANNEL_RATE) {
                holdBeam = true;
                holdUntil = now + 1.15f;
            }
        } else if (distance < 590 && ready(run, BOLT)) {
            spell = BOLT;
        }
        if (spell != null) nextAttack = now + (easy ? 1.7f : hard ? 0.82f : 1.26f);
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
