package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import se.pedramfk.games.wizark.GroveArt.Icon;
import se.pedramfk.games.wizark.GroveSound.Cue;
import se.pedramfk.games.wizark.RunState.Ability;
import se.pedramfk.games.wizark.RunState.Mode;
import se.pedramfk.games.wizark.RunState.Upgrade;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import java.util.ArrayList;
import java.util.List;

import static se.pedramfk.games.wizark.GroveArt.Icon.*;

/** One run. Positions are ground coordinates, including the paths of flying spells. */
final class Battle {
    static final float SLAM_RADIUS = 109, BEAM_LENGTH = 530;

    static final class Foe {
        final Icon kind;
        final Vector2 pos;
        final int maxHealth;
        final boolean boss;
        final Vector2 heading = new Vector2();
        float windup, charge;
        int pattern;
        int health;
        float attack, stun, flash, summon = 0.75f;

        Foe(Icon kind, Vector2 pos, int hp) {
            this(kind, pos, hp, false);
        }

        Foe(Icon kind, Vector2 pos, int hp, boolean boss) {
            this.boss = boss;
            this.kind = kind;
            this.pos = pos;
            health = maxHealth = hp;
            attack = MathUtils.random(0.9f, 1.6f);
        }

        float radius() {
            return boss ? kind.width / 2f + 2 : 16;
        }

        boolean enraged() {
            return boss && health <= maxHealth / 2;
        }
    }

    static final class Shot {
        final Vector2 pos, velocity;
        final Icon icon;
        final int damage;
        final boolean hostile;
        float life = 2.4f;

        Shot(Vector2 pos, Vector2 velocity, int damage, Icon icon) {
            this.pos = pos.cpy();
            this.velocity = velocity;
            this.damage = damage;
            this.icon = icon;
            hostile = icon != BOLT;
        }
    }

    static final class Drop {
        final Icon kind;
        final Vector2 pos;

        Drop(Icon kind, Vector2 pos) {
            this.kind = kind;
            this.pos = pos.cpy();
        }
    }

    static final class Popup {
        final Vector2 pos;
        final String text;
        final Icon kind;
        float life = 0.65f;

        Popup(Vector2 pos, String text, Icon kind) {
            this.pos = pos.cpy();
            this.text = text;
            this.kind = kind;
        }
    }

    final RunState run = new RunState();
    final List<Foe> foes = new ArrayList<>();
    final List<Shot> shots = new ArrayList<>();
    final List<Drop> drops = new ArrayList<>();
    final List<Popup> popups = new ArrayList<>();
    final Vector2 hero = new Vector2();
    final Vector2 spellOrigin = new Vector2(), beamEnd = new Vector2(), slamOrigin = new Vector2();
    final EnemyAttacks attacks = new EnemyAttacks(this);
    float beamTime, slamTime, shake, celebration;
    private final Vector2 step = new Vector2(), force = new Vector2();
    private final GrovePaths paths;
    private final CollisionMap collisions;
    private final GroveSound sound;
    private int pending, volleys;
    private float spawnTime, spellDelay, echoDelay;
    private Ability charging;
    private boolean dodging;

    Battle(CollisionMap collisions, GrovePaths paths, GroveSound sound, float x, float y) {
        this.paths = paths;
        this.collisions = collisions;
        this.sound = sound;
        hero.set(x, y);
        paths.target(hero);
        run.remaining = run.stage().pack.length + 1;
        for (int i = 0; i < 6; i++) {
            drops.add(new Drop(i == 0 ? HEALTH : i == 1 ? MANA : COIN, findSpot(90, 185)));
        }
    }

    void startWave() {
        if (run.intermission) run.wave++;
        run.intermission = false;
        run.chain = 0;
        run.chainTime = run.frenzy = run.bloodRush = run.chilled = 0;
        run.bossHealth = run.bossMax = 0;
        run.revived = false;
        run.mode = Mode.PLAYING;
        pending = run.stage().pack.length;
        run.remaining = pending + 1;
        spawnTime = 1.65f;
        celebration = 0;
        paths.target(hero);
        run.notice("Wave " + run.wave + "  /  " + run.stage().title);
        sound.play(Cue.WAVE);
        int pack = Math.min(2 + run.wave, 5);
        for (int i = 0; i < pack; i++) spawn();
    }

    private Vector2 findSpot(float min, float max) {
        Vector2 spot = new Vector2();
        for (int i = 0; i < 80; i++) {
            float angle = MathUtils.random(MathUtils.PI2);
            float distance = MathUtils.random(min, max);
            spot.set(MathUtils.cos(angle), MathUtils.sin(angle)).scl(distance).add(hero);
            if (!paths.reachable(spot.x, spot.y)) continue;
            boolean crowded = false;
            for (Foe foe : foes) {
                if (foe.pos.dst2(spot) < 52 * 52) crowded = true;
            }
            if (!crowded || i >= 45) return spot;
        }
        // A very small enclosed area can have no reachable points at that distance.
        return spot.set(hero);
    }

    private void spawn() {
        Stage stage = run.stage();
        Icon kind = stage.pack[stage.pack.length - pending--];
        int hp = (kind == RAM ? 38 : kind == BRIAR ? 23 : 18) + (kind == WISP ? 7 : 10) * run.wave;
        foes.add(new Foe(kind, findSpot(170, 246), hp));
    }

    private void summonBoss() {
        Stage stage = run.stage();
        run.bossMax = run.bossHealth = stage.bossHP;
        Foe boss = new Foe(stage.boss, findSpot(172, 212), stage.bossHP, true);
        boss.summon = 1.05f;
        foes.add(boss);
        run.notice(stage.hint);
        run.noticeTime = 3;
        sound.play(Cue.BOSS);
    }

    boolean cast(Ability spell, Vector2 aim) {
        if (charging != null || !run.cast(spell)) return false;
        switch (spell) {
            case BOLT:
                volleys++;
                int damage = run.damage;
                if (run.has(Upgrade.FOURTH) && volleys % 4 == 0) damage *= 2;
                fire(aim, 0, damage);
                if (run.frenzy > 0) {
                    fire(aim, -13, damage / 2);
                    fire(aim, 13, damage / 2);
                }
                if (run.has(Upgrade.FORK)) {
                    float spread = run.frenzy > 0 ? 24 : 10;
                    fire(aim, -spread, Math.round(damage * 0.4f));
                    fire(aim, spread, Math.round(damage * 0.4f));
                }
                sound.play(Cue.BOLT);
                break;
            case DASH:
                sound.play(Cue.DASH);
                break;
            case SLAM:
            case BEAM:
                charging = spell;
                spellOrigin.set(hero);
                beamEnd.set(hero).mulAdd(aim, BEAM_LENGTH);
                // Match the slam impact and beam emission frames in the wizard strips.
                spellDelay = spell == Ability.SLAM ? 0.22f : 0.165f;
                break;
        }
        return true;
    }

    private void fire(Vector2 aim, float angle, int damage) {
        shots.add(new Shot(hero, aim.cpy().rotateDeg(angle).scl(420), damage, BOLT));
    }

    float beamRadius() {
        return run.has(Upgrade.PRISM) ? 20 : 10;
    }

    private void release() {
        boolean slam = charging == Ability.SLAM;
        charging = null;
        if (slam) {
            slamOrigin.set(spellOrigin);
            shockwave();
            if (run.has(Upgrade.ECHO)) echoDelay = 0.6f;
            return;
        }
        beamTime = 0.28f;
        sound.play(Cue.BEAM);
        for (Foe foe : foes) {
            if (foe.summon <= 0 && foe.health > 0 &&
                    Intersector.distanceSegmentPoint(spellOrigin, beamEnd, foe.pos) < foe.radius() + beamRadius()) {
                hit(foe, run.damage * (run.has(Upgrade.PRISM) ? 7 : 4));
            }
        }
    }

    private void shockwave() {
        slamTime = 0.34f;
        sound.play(Cue.SLAM);
        shots.removeIf(shot -> shot.hostile && shot.pos.dst(slamOrigin) < SLAM_RADIUS);
        for (Foe foe : foes) {
            if (foe.summon > 0 || foe.health <= 0 || foe.pos.dst(slamOrigin) >= SLAM_RADIUS + foe.radius()) continue;
            foe.stun = foe.boss ? 0.35f : 1.75f;
            foe.charge = foe.windup = 0;
            hit(foe, run.damage * 2);
        }
    }

    void rest(float dt) {
        run.advance(dt);
        celebration = Math.max(0, celebration - dt);
        agePopups(dt);
    }

    private void agePopups(float dt) {
        for (int i = popups.size() - 1; i >= 0; i--) {
            if ((popups.get(i).life -= dt) <= 0) popups.remove(i);
        }
    }

    void update(float dt, boolean evading) {
        dodging = evading;
        run.advance(dt);
        paths.target(hero);
        shake = Math.max(0, shake - dt * 23);
        beamTime = Math.max(0, beamTime - dt);
        slamTime = Math.max(0, slamTime - dt);
        agePopups(dt);
        if (echoDelay > 0 && (echoDelay -= dt) <= 0) shockwave();
        if (pending > 0 && (spawnTime -= dt) <= 0) {
            spawn();
            spawnTime = 1.8f - run.wave * 0.14f;
        }
        if (charging != null && (spellDelay -= dt) <= 0) release();
        moveShots(dt);
        for (int i = foes.size() - 1; i >= 0; i--) {
            Foe foe = foes.get(i);
            if (foe.health <= 0) {
                foes.remove(i);
            } else {
                updateFoe(foe, dt);
            }
        }
        if (run.remaining > 0) attacks.update(dt);
        if (run.health <= 0) {
            run.mode = Mode.LOST;
            sound.play(Cue.LOSE);
            return;
        }
        collect(dt);
        if (run.remaining == 0) finishWave();
        else if (pending == 0 && foes.isEmpty() && run.bossMax == 0) summonBoss();
    }

    private void moveShots(float dt) {
        for (int i = shots.size() - 1; i >= 0; i--) {
            Shot shot = shots.get(i);
            step.set(shot.pos).mulAdd(shot.velocity, dt);
            if (shot.hostile) {
                if (Intersector.distanceSegmentPoint(shot.pos, step, hero) < 13) {
                    hurt(shot.damage);
                    shots.remove(i);
                    continue;
                }
            } else {
                Foe target = null;
                for (Foe foe : foes) {
                    if (foe.summon > 0 || foe.health <= 0) continue;
                    if (Intersector.distanceSegmentPoint(shot.pos, step, foe.pos) < foe.radius()
                            && (target == null || shot.pos.dst2(foe.pos) < shot.pos.dst2(target.pos))) target = foe;
                }
                if (target != null) {
                    hit(target, shot.damage);
                    shots.remove(i);
                    continue;
                }
            }
            shot.pos.set(step);
            if ((shot.life -= dt) <= 0) shots.remove(i);
        }
    }

    private void updateFoe(Foe foe, float dt) {
        foe.flash = Math.max(0, foe.flash - dt);
        if ((foe.summon -= dt) > 0 || (foe.stun -= dt) > 0) return;
        float distance = foe.pos.dst(hero);
        if (distance < foe.radius() + 5) hurt(foe.boss ? 18 : foe.charge > 0 ? 16 : 10);
        if (attacks.act(foe, dt, distance)) return;
        boolean ranged = foe.kind == WISP || foe.kind == MOTH || foe.kind == STORM_OWL
                || foe.kind == FROST_QUEEN || foe.kind == BLOOM;
        if (ranged && distance < 164) {
            step.set(foe.pos).sub(hero).nor().rotateDeg(distance < 100 ? 30 : 90);
        } else {
            paths.steer(foe.pos, step);
        }
        // Give each attacker room so a crowd can't collapse into a single sprite.
        for (Foe other : foes) {
            if (foe == other || other.summon > 0) continue;
            float spacing = (foe.radius() + other.radius()) * 0.85f;
            float gap = foe.pos.dst(other.pos);
            if (gap < spacing) step.mulAdd(force.set(foe.pos).sub(other.pos).nor(), 1.5f * (1 - gap / spacing));
        }
        float speed = foe.boss ? (foe.enraged() ? 77 : 54) : ranged ? 53 : 46 + 7 * run.wave;
        moveFoe(foe, step.limit(1), speed * dt);
    }

    void moveFoe(Foe foe, Vector2 direction, float distance) {
        collisions.move(foe.pos, step.set(direction).scl(distance));
    }

    private void hit(Foe foe, int damage) {
        if (foe.health <= 0) return;
        boolean alreadyEnraged = foe.enraged();
        if (run.has(Upgrade.EXECUTE) && foe.health * 10 <= foe.maxHealth * 3) damage += damage / 2;
        foe.health = Math.max(0, foe.health - damage);
        foe.flash = 0.115f;
        shake = Math.max(shake, foe.health == 0 ? 2.4f : 1.6f);
        sound.play(Cue.HIT);
        popups.add(new Popup(foe.pos, Integer.toString(damage), BOLT));
        if (foe.boss) {
            run.bossHealth = foe.health;
            if (foe.health > 0 && !alreadyEnraged && foe.enraged()) {
                run.notice(run.stage().bossName + " enraged!");
                sound.play(Cue.BOSS);
            }
        } else {
            collisions.move(foe.pos, force.set(foe.pos).sub(hero).nor().scl(4));
        }
        if (foe.health == 0) {
            run.kill();
            drops.add(new Drop(COIN, foe.pos));
            if (run.kills % 5 == 0) {
                drops.add(new Drop(run.kills % 10 == 0 ? HEALTH : MANA, foe.pos));
            }
        }
    }

    boolean hurt(int amount) {
        if (run.health <= 0 || run.invulnerable > 0 || dodging) return false;
        if (run.has(Upgrade.AEGIS) && run.shieldCooldown <= 0) {
            run.shieldCooldown = RunState.SHIELD_SECONDS;
            run.invulnerable = 0.6f;
            popups.add(new Popup(hero, "BLOCK", MANA));
            sound.play(Cue.SHIELD);
            return false;
        }
        if (run.has(Upgrade.ARMOR)) amount = Math.max(1, amount - 3);
        run.health = Math.max(0, run.health - amount);
        run.invulnerable = 0.82f;
        shake = 3.2f;
        popups.add(new Popup(hero, "-" + amount, EMBER));
        if (run.health == 0 && run.has(Upgrade.PHOENIX) && !run.revived) {
            run.revived = true;
            run.health = Math.round(run.maxHealth * 0.30f);
            run.invulnerable = 2;
            run.notice("Phoenix revived you!");
            sound.play(Cue.POTION);
        } else {
            sound.play(Cue.HURT);
        }
        return true;
    }

    private void collect(float dt) {
        for (int i = drops.size() - 1; i >= 0; i--) {
            Drop drop = drops.get(i);
            float distance = drop.pos.dst(hero);
            if (distance > 83) continue;
            drop.pos.lerp(hero, Math.min(1, dt * 10));
            if (distance <= 18) {
                grant(drop.kind);
                drops.remove(i);
                sound.play(drop.kind == COIN ? Cue.COIN : Cue.POTION);
                popups.add(new Popup(hero, drop.kind == COIN ? "+3" : "+1", drop.kind));
            }
        }
    }

    private void grant(Icon kind) {
        if (kind == COIN) run.coins += 3;
        if (kind == HEALTH) run.healthPotions++;
        if (kind == MANA) run.manaPotions++;
    }

    private void finishWave() {
        for (Drop drop : drops) grant(drop.kind);
        drops.clear();
        shots.clear();
        attacks.zones.clear();
        charging = null;
        echoDelay = beamTime = slamTime = shake = 0;
        run.chain = 0;
        run.chainTime = run.frenzy = run.chilled = run.bloodRush = 0;
        run.clearGold = 10 + run.wave * 3;
        run.coins += run.clearGold;
        run.noticeTime = 0;
        if (run.wave == RunState.WAVES) {
            run.mode = Mode.WON;
            sound.play(Cue.WIN);
        } else {
            run.health = Math.min(run.health + 20, run.maxHealth);
            run.mana = run.maxMana;
            run.intermission = true;
            run.restTime = RunState.BREAK_SECONDS;
            run.mode = Mode.REST;
            celebration = 2f;
            sound.play(Cue.CLEAR);
        }
    }
}
