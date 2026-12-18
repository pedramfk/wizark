package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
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
    static final float BLAST_RADIUS = 66;

    static final class Wall {
        final Rectangle bounds;
        float life;

        Wall(Rectangle bounds, float life) {
            this.bounds = bounds;
            this.life = life;
        }
    }

    static final class Blast {
        final Vector2 center;
        float life = 0.4f;

        Blast(Vector2 center) {
            this.center = center;
        }
    }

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

    final RunState run;
    final List<Vector2> spawnPoints = new ArrayList<>();
    final List<Wall> walls = new ArrayList<>();
    final List<Blast> blasts = new ArrayList<>();
    GroveTreasure treasure;
    final List<Foe> foes = new ArrayList<>();
    final List<Shot> shots = new ArrayList<>();
    final List<Drop> drops = new ArrayList<>();
    final List<Popup> popups = new ArrayList<>();
    final Vector2 hero = new Vector2();
    final Vector2 spellOrigin = new Vector2(), beamEnd = new Vector2(), slamOrigin = new Vector2();
    final EnemyAttacks attacks = new EnemyAttacks(this);
    float beamTime, slamTime, shake, celebration;
    private final Vector2 step = new Vector2(), force = new Vector2();
    final GrovePaths paths;
    final CollisionMap collisions;
    private final GroveSound sound;
    private int pending, volleys;
    private float spawnTime, spellDelay, echoDelay;
    private Ability charging;
    private boolean dodging;
    private float rayTick, manaSpawn;
    private final Vector2 dashStart = new Vector2();
    private boolean dashing;
    private boolean beamHeld;
    final Vector2 rayDirection = new Vector2();
    private final Vector2 aimTarget = new Vector2();
    private static final float CHANNEL_TURN_SPEED = 115;

    Battle(CollisionMap collisions, GrovePaths paths, GroveSound sound, float x, float y) {
        this(collisions, paths, sound, x, y, new RunState());
    }

    Battle(CollisionMap collisions, GrovePaths paths, GroveSound sound, float x, float y, RunState run) {
        this.run = run;
        this.paths = paths;
        this.collisions = collisions;
        this.sound = sound;
        hero.set(x, y);
        paths.target(hero);
        if (!run.intermission && !run.tutorial) run.remaining = run.stage().pack.length + 1;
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
        manaSpawn = 1;
        celebration = 0;
        popups.clear();
        paths.target(hero);
        if (treasure != null) treasure.stockBarrels(this);
        drops.add(new Drop(MANA, findSpot(110, 180)));
        drops.add(new Drop(MANA, findSpot(180, 240)));
        if (run.wave == 1) {
            drops.add(new Drop(HEALTH, findSpot(90, 185)));
            for (int i = 0; i < 4; i++) drops.add(new Drop(COIN, findSpot(90, 185)));
        }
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
        int hp = (kind == RAM ? 38 : kind == BRIAR ? 23 : 18) + (kind == WISP ? 4 : 6) * Math.min(5, run.wave)
                + Math.min(108, Math.max(0, run.wave - 5) * 3);
        foes.add(new Foe(kind, findSpot(170, 246), hp));
    }

    private void summonBoss() {
        Stage stage = run.stage();
        int hp = stage.bossHP + Math.max(0, run.wave - RunState.WAVES) * 155;
        run.bossMax = run.bossHealth = hp;
        Foe boss = new Foe(stage.boss, findSpot(172, 212), hp, true);
        boss.summon = 1.05f;
        foes.add(boss);
        run.notice(stage.hint);
        run.noticeTime = 3;
        sound.play(Cue.BOSS);
    }

    void summonMinion(Icon kind) {
        if (foes.size() >= 6) return;
        foes.add(new Foe(kind, findSpot(88, 136), 25 + Math.min(run.wave, 35) * 2));
        run.remaining++;
    }

    void healBoss(Foe boss, int amount) {
        if (boss.health <= 0) return;
        boss.health = Math.min(boss.maxHealth, boss.health + amount);
        run.bossHealth = boss.health;
        popups.add(new Popup(boss.pos, "+" + amount, HEALTH));
    }

    boolean placeWall(Rectangle bounds, float seconds) {
        if (bounds.overlaps(new Rectangle(hero.x - 6, hero.y - 4, 12, 8))) return false;
        for (Foe foe : foes) {
            if (bounds.overlaps(new Rectangle(foe.pos.x - 6, foe.pos.y - 4, 12, 8))) return false;
        }
        walls.add(new Wall(bounds, seconds));
        collisions.addWall(bounds);
        return true;
    }

    void startTutorial() {
        run.tutorial = true;
        run.remaining = 0;
        run.mode = Mode.PLAYING;
        run.manaPotions = RunState.POTION_LIMIT;
        for (int i = 0; i < 3; i++) summonMinion(BRIAR);
    }

    void moveHero(float x, float y, boolean dash, Vector2 aim, boolean holdBeam) {
        dashStart.set(hero);
        hero.set(x, y);
        dashing = dash;
        beamHeld = holdBeam;
        aimTarget.set(aim);
        if (run.tutorial && run.lesson == 0 && !dashStart.epsilonEquals(hero, 0.01f)) run.lesson++;
    }

    boolean cast(Ability spell, Vector2 aim) {
        if (charging != null || !run.cast(spell)) return false;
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
                sound.play(Cue.BOLT);
                break;
            case DASH:
                sound.play(Cue.DASH);
                break;
            case SLAM:
            case BEAM:
                charging = spell;
                spellOrigin.set(hero);
                rayDirection.set(aim);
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
            sound.play(Cue.BEAM);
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
        for (Foe foe : foes) {
            if (foe.summon <= 0 && foe.health > 0 &&
                    Intersector.distanceSegmentPoint(spellOrigin, beamEnd, foe.pos) < foe.radius() + beamRadius()) {
                hit(foe, damage);
            }
        }
        if (treasure != null) {
            for (Vector2 barrel : new ArrayList<>(treasure.state.barrels)) {
                if (Intersector.distanceSegmentPoint(spellOrigin, beamEnd, barrel) < 14 + beamRadius()) explode(barrel);
            }
        }
    }

    private void shockwave(float power) {
        slamTime = 0.34f;
        sound.play(Cue.SLAM);
        float radius = slamRadius();
        int level = run.level(Upgrade.QUAKE);
        shots.removeIf(shot -> shot.hostile && shot.pos.dst(slamOrigin) < radius);
        for (Foe foe : foes) {
            if (foe.summon > 0 || foe.health <= 0 || foe.pos.dst(slamOrigin) >= radius + foe.radius()) continue;
            foe.stun = (foe.boss ? 0.35f : 1.75f) + level * 0.24f;
            foe.charge = foe.windup = 0;
            hit(foe, Math.round(run.damage * (2 + 2 * level) * power));
        }
        if (treasure != null) {
            for (Vector2 barrel : new ArrayList<>(treasure.state.barrels)) {
                if (barrel.dst(slamOrigin) <= radius + 14) explode(barrel);
            }
        }
    }

    private void explode(Vector2 center) {
        if (!treasure.state.barrels.contains(center)) return;
        treasure.removeBarrel(center, this);
        blasts.add(new Blast(center));
        sound.play(Cue.SLAM);
        shake = 4;
        if (hero.dst(center) <= BLAST_RADIUS) hurt(16);
        for (Foe foe : foes) {
            if (foe.summon <= 0 && foe.pos.dst(center) <= BLAST_RADIUS + foe.radius()) hit(foe, 75 + run.damage * 2);
        }
        for (Vector2 other : new ArrayList<>(treasure.state.barrels)) {
            if (center.dst(other) < BLAST_RADIUS) explode(other);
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
        blasts.removeIf(blast -> (blast.life -= dt) <= 0);
        for (int i = walls.size() - 1; i >= 0; i--) {
            Wall wall = walls.get(i);
            if ((wall.life -= dt) <= 0) {
                collisions.removeWall(wall.bounds);
                walls.remove(i);
            }
        }
        paths.target(hero);
        shake = Math.max(0, shake - dt * 23);
        beamTime = Math.max(0, beamTime - dt);
        slamTime = Math.max(0, slamTime - dt);
        agePopups(dt);
        if (dashing && run.has(Upgrade.RAMMING)) {
            for (Foe foe : foes) {
                if (foe.summon > 0 || Intersector.distanceSegmentPoint(dashStart, hero, foe.pos) > foe.radius() + 11) continue;
                float duration = (foe.boss ? 0.4f : 1.2f) + 0.25f * run.level(Upgrade.RAMMING);
                foe.stun = Math.max(foe.stun, duration);
                foe.charge = foe.windup = 0;
            }
        }
        if (run.channelTime > 0) channel(dt);
        if (echoDelay > 0 && (echoDelay -= dt) <= 0) shockwave(run.effect(Upgrade.ECHO) / 100f);
        if (pending > 0 && (spawnTime -= dt) <= 0) {
            spawn();
            spawnTime = Math.max(0.82f, 1.8f - run.wave * 0.14f);
        }
        if ((run.bossHealth > 0 || run.manaPotions == 0) && (manaSpawn -= dt) <= 0 && !run.tutorial) {
            manaSpawn = 5;
            if (drops.stream().noneMatch(drop -> drop.kind == MANA && drop.pos.dst2(hero) < 165 * 165)) {
                drops.add(new Drop(MANA, findSpot(105, 165)));
            }
        }
        if (charging != null && (spellDelay -= dt) <= 0) release();
        moveShots(dt);
        for (int i = foes.size() - 1; i >= 0; i--) {
            Foe foe = foes.get(i);
            if (foe.health <= 0) {
                foes.remove(i);
            } else if (run.tutorial) {
                foe.summon -= dt;
                foe.flash -= dt;
                foe.stun -= dt;
            } else if (run.remaining > 0) {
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
        if (run.tutorial) {
            if (foes.size() < 3) summonMinion(BRIAR);
            if (run.lesson == 6) {
                run.manaPotions = Math.max(1, run.manaPotions);
                run.mana = Math.min(run.mana, run.maxMana - 15);
            }
            return;
        }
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
                    if (Intersector.distanceSegmentPoint(shot.pos, step, foe.pos) < foe.radius() + strikeRadius()
                            && (target == null || shot.pos.dst2(foe.pos) < shot.pos.dst2(target.pos))) target = foe;
                }
                Vector2 barrel = firstBarrel(shot.pos, step);
                if (barrel != null && (target == null || barrel.dst2(shot.pos) <= target.pos.dst2(shot.pos))) {
                    explode(barrel);
                    shots.remove(i);
                    continue;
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

    private Vector2 firstBarrel(Vector2 start, Vector2 end) {
        if (treasure == null) return null;
        Vector2 closest = null;
        for (Vector2 point : treasure.state.barrels) {
            if (Intersector.distanceSegmentPoint(start, end, point) > 14 + strikeRadius()) continue;
            if (closest == null || point.dst2(start) < closest.dst2(start)) closest = point;
        }
        return closest;
    }

    private void updateFoe(Foe foe, float dt) {
        foe.flash = Math.max(0, foe.flash - dt);
        if ((foe.summon -= dt) > 0 || (foe.stun -= dt) > 0) return;
        float distance = foe.pos.dst(hero);
        if (foe.kind != MORLO && distance < foe.radius() + 5) hurt(foe.boss ? 18 : foe.charge > 0 ? 16 : 10);
        if (attacks.act(foe, dt, distance)) return;
        boolean ranged = foe.kind == WISP || foe.kind == MOTH || foe.kind == STORM_OWL
                || foe.kind == FROST_QUEEN || foe.kind == BLOOM || foe.kind == TORRO || foe.kind == HEXFOX;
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
        float speed = foe.boss ? (foe.enraged() ? 77 : 54) : ranged ? 53 : 46 + 7 * Math.min(run.wave, 9);
        moveFoe(foe, step.limit(1), speed * dt);
    }

    void moveFoe(Foe foe, Vector2 direction, float distance) {
        collisions.move(foe.pos, step.set(direction).scl(distance));
    }

    private void hit(Foe foe, int damage) {
        if (foe.health <= 0) return;
        boolean alreadyEnraged = foe.enraged();
        if (foe.health * 10 <= foe.maxHealth * 3) damage += Math.round(damage * run.effect(Upgrade.EXECUTE) / 100f);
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
            if (foe.boss) {
                // Swampy's summoned allies vanish along with their summoner.
                for (Foe other : foes) other.health = 0;
                run.remaining = 0;
            }
            drops.add(new Drop(COIN, foe.pos));
            if (run.kills % 3 == 0) drops.add(new Drop(MANA, foe.pos));
            if (run.kills % 10 == 0) drops.add(new Drop(HEALTH, foe.pos));
        }
    }

    boolean hurt(int amount) {
        if (run.tutorial || run.health <= 0 || run.invulnerable > 0 || dodging) return false;
        if (run.has(Upgrade.AEGIS) && run.shieldCooldown <= 0) {
            run.shieldCooldown = run.effect(Upgrade.AEGIS);
            run.invulnerable = 0.6f;
            popups.add(new Popup(hero, "BLOCK", MANA));
            sound.play(Cue.SHIELD);
            return false;
        }
        amount = Math.round(amount * (1 + Math.max(0, run.wave - 5) * 0.026f));
        amount = Math.max(1, amount - run.effect(Upgrade.ARMOR));
        run.health = Math.max(0, run.health - amount);
        run.invulnerable = 0.82f;
        shake = 3.2f;
        popups.add(new Popup(hero, "-" + amount, EMBER));
        if (run.health == 0 && run.has(Upgrade.PHOENIX) && !run.revived) {
            run.revived = true;
            run.health = Math.round(run.maxHealth * run.effect(Upgrade.PHOENIX) / 100f);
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
            if (drop.kind == MANA && run.manaPotions >= RunState.POTION_LIMIT) continue;
            if (drop.kind == HEALTH && run.healthPotions >= RunState.POTION_LIMIT) continue;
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
        for (Drop drop : drops) if (drop.kind == COIN) grant(drop.kind);
        drops.clear();
        shots.clear();
        attacks.clear();
        walls.clear();
        collisions.clearWalls();
        blasts.clear();
        foes.clear();
        charging = null;
        echoDelay = beamTime = slamTime = shake = run.channelTime = 0;
        run.chain = 0;
        run.chainTime = run.frenzy = run.chilled = run.bloodRush = 0;
        run.clearGold = 10 + Math.min(run.wave, 10) * 3;
        run.coins += run.clearGold;
        run.noticeTime = 0;
        if (run.wave % 5 == 0) run.sigils++;
        if (treasure != null) treasure.reroll(this);
        run.health = Math.min(run.health + 20, run.maxHealth);
        run.mana = run.maxMana;
        run.intermission = true;
        run.restTime = RunState.BREAK_SECONDS;
        if (run.wave >= RunState.WAVES) {
            run.mode = Mode.WON;
            sound.play(Cue.WIN);
        } else {
            run.mode = Mode.REST;
            celebration = 2f;
            sound.play(Cue.CLEAR);
        }
    }
}
