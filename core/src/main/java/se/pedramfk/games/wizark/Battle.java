package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import se.pedramfk.games.wizark.GroveArt.Icon;
import se.pedramfk.games.wizark.GroveSound.Cue;
import se.pedramfk.games.wizark.RunState.Mode;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import java.util.ArrayList;
import java.util.List;

import static se.pedramfk.games.wizark.GroveArt.Icon.*;

/** One run. Positions are ground coordinates, including the paths of flying spells. */
final class Battle {

    //static final float SLAM_RADIUS = 109, BEAM_LENGTH = 530;
    //static final float SLAM_RADIUS = 109, BEAM_LENGTH = 430;
    static final float SLAM_RADIUS = 109, BEAM_LENGTH = 350;
    static final float BLAST_RADIUS = 66;
    static final float DUEL_SHIELD_DELAY = 1.5f;
    static final float RESCUE_DISTANCE = 54, RESCUE_TIME = 1.6f;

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
        final BossApproach approach;
        final Vector2 heading = new Vector2();
        float windup, charge;
        float castTime;
        Foe patient;
        int pattern;
        int health;
        float attack, stun, flash, summon = 0.75f;
        float stunRecovery;

        float slowTime, rootTime;
        float slowAmount;

        Foe(Icon kind, Vector2 pos, int hp) {
            this(kind, pos, hp, false);
        }

        Foe(Icon kind, Vector2 pos, int hp, boolean boss) {
            this.boss = boss;
            this.kind = kind;
            approach = boss && kind != HEXFOX ? new BossApproach(kind) : null;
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

        boolean braced() {
            return kind == RIMEHORN && castTime > 0 && stun <= 0;
        }

        void applySlow(float amount, float duration) {
            slowAmount = Math.max(slowAmount, amount);
            slowTime = Math.max(slowTime, duration);
        }

    }

    static final class Shot {
        final Vector2 pos, velocity;
        final Icon icon;
        final int damage;
        final boolean hostile;
        final Fighter owner;
        float life = 2.4f;

        Shot(Vector2 pos, Vector2 velocity, int damage, Icon icon) {
            this(pos, velocity, damage, icon, null);
        }

        Shot(Vector2 pos, Vector2 velocity, int damage, Fighter owner) {
            this(pos, velocity, damage, BOLT, owner);
        }

        private Shot(Vector2 pos, Vector2 velocity, int damage, Icon icon, Fighter owner) {
            this.owner = owner;
            this.pos = pos.cpy();
            this.velocity = velocity;
            this.damage = damage;
            this.icon = icon;
            hostile = owner == null;
        }
    }

    static final class Drop {
        final Icon kind;
        final Vector2 pos;
        float life = 18; // Only Mirror Duel expires uncollected potions.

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
    GroveTreasure.State otherLevelProps;
    final List<Foe> foes = new ArrayList<>();
    final List<Shot> shots = new ArrayList<>();
    final List<Tower> towers = new ArrayList<>();
    final List<Drop> drops = new ArrayList<>();
    final List<Popup> popups = new ArrayList<>();
    final EnemyAttacks attacks = new EnemyAttacks(this);
    final CollisionMap collisions;
    final GroveSound sound;
    final Fighter[] fighters;
    final boolean versus;
    MirrorOpponent mirror;
    DuelSeries series;
    float shake, celebration, countdown;
    int shopper;
    private final Vector2 step = new Vector2(), force = new Vector2();
    private int pending;
    private float spawnTime, manaSpawn, eruptionTime, nextDuelDrop;
    private int eruptionTarget;

    Battle(CollisionMap collisions, GrovePaths paths, GroveSound sound, float x, float y) {
        this(collisions, paths, sound, x, y, new RunState(), null, false);
    }

    Battle(CollisionMap collisions, GrovePaths paths, GroveSound sound, float x, float y,
        RunState run, RunState partner, boolean versus) {
        // The first run also owns the shared wave, boss and menu state.
        this.run = run;
        this.collisions = collisions;
        this.sound = sound;
        this.versus = versus;
        fighters = new Fighter[partner == null ? 1 : 2];
        fighters[0] = new Fighter(this, 0, run, paths, x, y);
        if (partner != null) {
            partner.difficulty = run.difficulty;
            fighters[1] = new Fighter(this, 1, partner, new GrovePaths(collisions), x, y);
        }
        if (versus) {
            run.mode = Mode.PLAYING;
            countdown = 2;
            for (Fighter f : fighters) {
                f.run.duel = true;
                f.run.health = f.run.maxHealth = f.run.hero.baseHealth(true) + f.run.effect(Upgrade.HEART);
                // Give opening attacks a chance to land before the first Aegis block.
                if (f.run.has(Upgrade.AEGIS)) f.run.shieldCooldown = DUEL_SHIELD_DELAY;
                if (f.pyre != null) f.pyre.heat = f.run.effect(Upgrade.FUEL);
            }
        } else {
            for (Fighter f : fighters) {
                if (f.bastion == null) continue;
                // Preserve missing HP on checkpoints and waygate trips, including older Bastion saves.
                RunState stats = f.run;
                int maxHealth = stats.hero.baseHealth(false) + stats.effect(Upgrade.HEART);
                if (stats.health > 0) stats.health += maxHealth - stats.maxHealth;
                stats.maxHealth = maxHealth;
            }
            if (!run.intermission && !run.tutorial) run.remaining = run.pack().length + 1;
        }
    }

    boolean multiplayer() {
        return fighters.length == 2;
    }

    boolean twoHumans() {
        return multiplayer() && mirror == null;
    }

    Fighter other(Fighter fighter) {
        return fighters[1 - fighter.index];
    }

    Fighter closest(Vector2 point) {
        if (!multiplayer()) return fighters[0];
        Fighter a = fighters[0], b = fighters[1];
        return !a.alive() || (b.alive() && point.dst2(b.pos) < point.dst2(a.pos)) ? b : a;
    }

    boolean shopComplete(Shop shop) {
        for (Fighter fighter : fighters) {
            if (!shop.complete(fighter.run)) return false;
        }
        return true;
    }

    void cancelGroundAims() {
        for (Fighter fighter : fighters) {
            if (fighter.placement != null) fighter.placement.cancel();
        }
    }

    void openShop(Fighter visitor, Shop shop) {
        cancelGroundAims();
        shopper = visitor.index;
        visitor.run.openShop(shop);
        run.mode = Mode.SHOP;
    }

    void closeShop() {
        fighters[shopper].run.closeShop();
        run.mode = run.intermission ? Mode.REST : Mode.PLAYING;
    }

    int kills() {
        return run.kills + (multiplayer() ? fighters[1].run.kills : 0);
    }

    void awardGold(int amount) {
        for (Fighter fighter : fighters) fighter.run.coins += amount;
    }

    void startWave() {
        if (run.intermission) run.wave++;
        for (Fighter fighter : fighters) {
            RunState stats = fighter.run;
            stats.wave = run.wave;
            stats.intermission = false;
            stats.chain = 0;
            stats.chainTime = stats.frenzy = stats.bloodRush = stats.chilled = 0;
            stats.revived = false;
            fighter.paths.target(fighter.pos);
        }
        run.bossHealth = run.bossMax = 0;
        run.mode = Mode.PLAYING;
        pending = run.pack().length;
        run.remaining = pending + 1;
        spawnTime = 1.65f;
        manaSpawn = 5;
        eruptionTime = 6;
        eruptionTarget = 0;
        celebration = 0;
        popups.clear();
        if (treasure != null) treasure.stockWave(this);
        for (Fighter fighter : fighters) {
            drops.add(new Drop(MANA, findSpot(fighter, 110, 180)));
            if (run.wave <= 5) drops.add(new Drop(MANA, findSpot(fighter, 180, 240)));
            if (run.wave == 1) drops.add(new Drop(HEALTH, findSpot(fighter, 90, 185)));
        }
        if (run.wave == 1) {
            for (int i = 0; i < 4; i++) drops.add(new Drop(COIN, findSpot(fighters[0], 90, 185)));
        }
        String tip = run.stage().packHint();
        if (run.level == 2) tip = "Ember Vault  /  Keep moving to dodge eruptions";
        run.notice(tip != null ? tip : "Wave " + run.wave + "  /  " + run.stage().title);
        if (tip != null) run.noticeTime = 3.5f;
        sound.play(Cue.WAVE);
        int pack = Math.min(2 + run.wave, 5);
        for (int i = 0; i < pack; i++) spawn();
    }

    private Vector2 findSpot(Fighter anchor, float min, float max) {
        Vector2 spot = new Vector2();
        for (int i = 0; i < 80; i++) {
            float angle = MathUtils.random(MathUtils.PI2);
            float distance = MathUtils.random(min, max);
            spot.set(MathUtils.cos(angle), MathUtils.sin(angle)).scl(distance).add(anchor.pos);
            if (!anchor.paths.reachable(spot.x, spot.y)) continue;
            if (multiplayer() && other(anchor).pos.dst2(spot) < 70 * 70) continue;
            boolean crowded = false;
            for (Foe foe : foes) {
                if (foe.pos.dst2(spot) < 52 * 52) crowded = true;
            }
            if (!crowded || i >= 45) return spot;
        }
        // A very small enclosed area can have no reachable points at that distance.
        return spot.set(anchor.pos);
    }

    private void spawn() {
        Icon[] pack = run.pack();
        Icon kind = pack[pack.length - pending--];
        int hp = 18 + 6 * Math.min(5, run.wave) + Math.min(108, Math.max(0, run.wave - 5) * 3);
        switch (kind) {
            case BRIAR: hp += 5; break;
            case RAM: hp += 20; break;
            case WISP: hp -= 2 * Math.min(5, run.wave); break;
            case CINDERBUG: hp = Math.round(hp * 0.72f); break;
            case HAWKEYE:
            case MENDER: hp = Math.round(hp * 0.88f); break;
            case RIMEHORN: hp = Math.round(hp * 1.3f); break;
            default: break;
        }
        Fighter target = fighters[pending % fighters.length];
        if (multiplayer() && !target.alive()) target = other(target);
        if (multiplayer()) hp = Math.round(hp * 1.45f);
        foes.add(new Foe(kind, findSpot(target, 170, 246), run.difficulty.health(hp)));
    }

    private void summonBoss() {
        Stage stage = run.stage();
        int hp = stage.bossHP;
        if (run.wave > RunState.WAVES) {
            hp = 3400 + (stage.bossHP - 2200) / 3 + (run.wave - RunState.WAVES) * 115;
        }
        if (multiplayer()) hp = Math.round(hp * 1.65f);
        hp = run.difficulty.health(hp);
        run.bossMax = run.bossHealth = hp;
        Foe boss = new Foe(stage.boss, findSpot(closest(fighters[0].pos), 172, 212), hp, true);
        boss.summon = 1.05f;
        foes.add(boss);
        run.notice(stage.hint);
        run.noticeTime = 3;
        sound.play(Cue.BOSS);
    }

    void summonMinion(Fighter target, Icon kind) {
        if (foes.size() >= 6) return;
        int hp = 25 + Math.min(run.wave, 35) * 2;
        foes.add(new Foe(kind, findSpot(target, 88, 136), run.tutorial ? hp : run.difficulty.health(hp)));
        run.remaining++;
    }

    void healBoss(Foe boss, int amount) {
        if (boss.health <= 0) return;
        boss.health = Math.min(boss.maxHealth, boss.health + amount);
        run.bossHealth = boss.health;
        popups.add(new Popup(boss.pos, "+" + amount, HEALTH));
    }

    boolean placeWall(Rectangle bounds, float seconds) {
        for (Fighter fighter : fighters) {
            if (bounds.overlaps(new Rectangle(fighter.pos.x - 6, fighter.pos.y - 4, 12, 8))) return false;
        }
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
        run.manaPotions = run.potionLimit();
        for (int i = 0; i < 3; i++) summonMinion(fighters[0], BRIAR);
    }

    void explode(Fighter owner, Vector2 center) {
        if (!treasure.state.barrels.contains(center)) return;
        treasure.removeBarrel(center, this);
        blasts.add(new Blast(center));
        sound.play(Cue.SLAM);
        shake = 4;
        hitTowers(null, center, BLAST_RADIUS, 32);
        for (Fighter fighter : fighters) {
            if (fighter.pos.dst(center) <= BLAST_RADIUS) fighter.hurt(16, owner);
        }
        for (Foe foe : foes) {
            if (foe.summon <= 0 && foe.pos.dst(center) <= BLAST_RADIUS + foe.radius()) hit(owner, foe, 75 + owner.run.damage * 2);
        }
        for (Vector2 other : new ArrayList<>(treasure.state.barrels)) {
            if (center.dst(other) < BLAST_RADIUS) explode(owner, other);
        }
    }

    void rest(float dt) {
        for (Fighter fighter : fighters) fighter.run.advance(dt);
        celebration = Math.max(0, celebration - dt);
        agePopups(dt);
    }

    private void agePopups(float dt) {
        for (int i = popups.size() - 1; i >= 0; i--) {
            if ((popups.get(i).life -= dt) <= 0) popups.remove(i);
        }
        for (Fighter fighter : fighters) fighter.sunrayImpacts.removeIf(impact -> (impact.life -= dt) <= 0);
    }

    void update(float dt) {
        if (versus && run.mode == Mode.WON) return;
        if (countdown > 0) {
            countdown = Math.max(0, countdown - dt);
            if (countdown == 0) sound.play(Cue.WAVE);
            return;
        }
        for (Fighter fighter : fighters) {
            fighter.run.advance(dt);
            if (!versus && fighter.alive()) fighter.paths.target(fighter.pos);
        }
        blasts.removeIf(blast -> (blast.life -= dt) <= 0);
        for (int i = walls.size() - 1; i >= 0; i--) {
            Wall wall = walls.get(i);
            if ((wall.life -= dt) <= 0) {
                collisions.removeWall(wall.bounds);
                walls.remove(i);
            }
        }
        shake = Math.max(0, shake - dt * 23);
        agePopups(dt);
        towers.removeIf(t -> t.health <= 0);
        for (Tower tower : towers) tower.advance(dt);
        for (Fighter fighter : fighters) fighter.advanceSpells(dt);

        if (versus) {
            moveShots(dt);
            if (!fighters[0].alive() || !fighters[1].alive()) {
                cancelGroundAims();
                if (series != null) series.finishRound(run, fighters[1].run);
                run.mode = Mode.WON;
                sound.play(mirror != null && fighters[1].alive() ? Cue.LOSE : Cue.WIN);
            } else if (series != null) {
                duelDrops(dt);
            }
            return;
        }
        if (pending > 0 && (spawnTime -= dt) <= 0) {
            spawn();
            spawnTime = Math.max(0.82f, 1.8f - run.wave * 0.14f);
        }
        if (!run.tutorial && (manaSpawn -= dt) <= 0) {
            manaSpawn = run.bossHealth > 0 ? 4.5f : 6;
            for (Fighter fighter : fighters) {
                if (!fighter.alive() || fighter.run.manaPotions > 0) continue;
                if (drops.stream().noneMatch(drop -> drop.kind == MANA && drop.pos.dst2(fighter.pos) < 165 * 165)) {
                    drops.add(new Drop(MANA, findSpot(fighter, 105, 165)));
                }
            }
        }
        moveShots(dt);
        for (int i = foes.size() - 1; i >= 0; i--) {
            Foe foe = foes.get(i);
            foe.rootTime = Math.max(0, foe.rootTime - dt);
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
        if (run.remaining > 0 && run.level == 2 && (eruptionTime -= dt) <= 0) {
            Fighter target = fighters[eruptionTarget++ % fighters.length];
            if (!target.alive() && multiplayer()) target = other(target);
            attacks.zone(target.pos, EnemyAttacks.Element.FIRE);
            eruptionTime = 7;
        }
        if (run.remaining > 0) attacks.update(dt);
        if (!fighters[0].alive() && (!multiplayer() || !fighters[1].alive())) {
            run.mode = Mode.LOST;
            sound.play(Cue.LOSE);
            return;
        }
        if (multiplayer()) rescue(dt);
        collect(dt);
        if (run.tutorial) {
            if (foes.size() < 3) summonMinion(fighters[0], BRIAR);
            if (run.lesson == 6) {
                run.manaPotions = Math.max(1, run.manaPotions);
                run.mana = Math.min(run.mana, run.maxMana - 15);
            }
            return;
        }
        if (run.remaining == 0) finishWave();
        else if (pending == 0 && foes.isEmpty() && run.bossMax == 0) summonBoss();
    }

    private void rescue(float dt) {
        for (Fighter down : fighters) {
            if (down.alive()) continue;
            if (down.pos.dst2(other(down).pos) > RESCUE_DISTANCE * RESCUE_DISTANCE) {
                down.rescue = 0;
            } else if ((down.rescue += dt) >= RESCUE_TIME) {
                down.rescue = 0;
                down.run.health = down.run.maxHealth / 3;
                down.run.invulnerable = 2;
                popups.add(new Popup(down.pos, "REVIVED", HEALTH));
                sound.play(Cue.POTION);
            }
        }
    }

    void hitTowers(Fighter attacker, Vector2 center, float radius, int damage) {
        for (Tower tower : towers) {
            if (tower.owner != attacker && tower.pos.dst(center) <= radius + Tower.RADIUS) tower.hit(damage);
        }
    }

    private void moveShots(float dt) {
        for (int i = shots.size() - 1; i >= 0; i--) {
            Shot shot = shots.get(i);
            step.set(shot.pos).mulAdd(shot.velocity, Math.min(dt, shot.life));
            if (impact(shot, step) || (shot.life -= dt) <= 0) shots.remove(i);
            else shot.pos.set(step);
        }
    }

    private boolean impact(Shot shot, Vector2 end) {
        Fighter victim = null;
        Tower sentry = null;
        Foe target = null;
        float nearest = Float.MAX_VALUE;
        float width = shot.hostile ? 0 : shot.owner.strikeRadius();
        if (shot.hostile || versus) {
            for (Fighter fighter : fighters) {
                if (fighter == shot.owner || !fighter.alive()) continue;
                if (Intersector.distanceSegmentPoint(shot.pos, end, fighter.pos) < 13 + width
                        && shot.pos.dst2(fighter.pos) < nearest) {
                    victim = fighter;
                    nearest = shot.pos.dst2(fighter.pos);
                }
            }
            for (Tower tower : towers) {
                if (tower.health <= 0 || tower.owner == shot.owner) continue;
                if (Intersector.distanceSegmentPoint(shot.pos, end, tower.pos) < Tower.RADIUS + width
                        && shot.pos.dst2(tower.pos) < nearest) {
                    sentry = tower;
                    nearest = shot.pos.dst2(tower.pos);
                }
            }
        }
        if (!shot.hostile) {
            for (Foe foe : foes) {
                if (foe.summon > 0 || foe.health <= 0) continue;
                if (Intersector.distanceSegmentPoint(shot.pos, end, foe.pos) < foe.radius() + width
                        && shot.pos.dst2(foe.pos) < nearest) {
                    target = foe;
                    nearest = shot.pos.dst2(foe.pos);
                }
            }
            Vector2 barrel = null;
            if (treasure != null) {
                for (Vector2 point : treasure.state.barrels) {
                    if (Intersector.distanceSegmentPoint(shot.pos, end, point) <= 14 + width
                            && shot.pos.dst2(point) <= nearest) {
                        barrel = point;
                        nearest = shot.pos.dst2(point);
                    }
                }
            }
            if (barrel != null) {
                explode(shot.owner, barrel);
                return true;
            }
        }
        if (sentry != null) {
            sentry.hit(shot.damage);
            if (!shot.hostile) shot.owner.strikeHit(sentry.pos);
            return true;
        }
        if (victim != null) {
            if (shot.hostile && victim.dodging) victim.evadeProjectile();
            else if (victim.hurt(shot.damage, shot.owner) && !shot.hostile) {
                shot.owner.strikeHit(victim.pos);
                if (shot.owner.tempest != null) shot.owner.tempest.repel(victim);
            }
        }
        else if (target != null) {
            shot.owner.strikeHit(target.pos);
            hit(shot.owner, target, shot.damage);
            if (shot.owner.tempest != null) shot.owner.tempest.arcHit(target, shot.damage);
        }
        return victim != null || target != null;
    }

    private void updateFoe(Foe foe, float dt) {

        if (foe.approach != null) foe.approach.updateCooldown(foe, dt);
        foe.slowTime = Math.max(0, foe.slowTime - dt);

        if (foe.slowTime == 0) {
            foe.slowAmount = 0;
        }

        foe.stunRecovery = Math.max(0, foe.stunRecovery - dt);
        foe.flash = Math.max(0, foe.flash - dt);
        if ((foe.summon -= dt) > 0) return;
        if (foe.stun > 0) {
            foe.castTime = 0;
            foe.patient = null;
            foe.stun -= dt;
            if (foe.stun > 0) return;
        }
        if (foe.kind != MORLO && (foe.approach == null || foe.approach.height() < 12)) {
            for (Tower tower : towers) {
                if (foe.pos.dst(tower.pos) <= foe.radius() + Tower.RADIUS) tower.contact(foe.boss ? 18 : 10);
            }
            for (Fighter fighter : fighters) {
                if (foe.pos.dst(fighter.pos) < foe.radius() + 5) fighter.hurt(foe.boss ? 18 : foe.charge > 0 ? 16 : 10);
            }
        }
        Fighter target = closest(foe.pos);
        if (multiplayer() && other(target).alive() && !target.paths.reachable(foe.pos.x, foe.pos.y)) {
            target = other(target);
        }
        float distance = foe.pos.dst(target.pos);
        if (attacks.act(foe, dt, distance, target) || foe.rootTime > 0) return;
        boolean ranged = foe.kind == WISP || foe.kind == MOTH || foe.kind == HAWKEYE || foe.kind == MENDER
                || foe.kind == STORM_OWL || foe.kind == FROST_QUEEN || foe.kind == BLOOM || foe.kind == TORRO
                || foe.kind == HEXFOX;
        if (ranged && distance < 164) {
            step.set(foe.pos).sub(target.pos).nor().rotateDeg(distance < 100 ? 30 : 90);
        } else {
            // Nearby sentries draw melee attackers. Bosses keep their telegraphed paths.
            GrovePaths destination = target.paths;
            if (!ranged && !foe.boss) {
                float nearest = Math.min(175, distance);
                for (Tower tower : towers) {
                    if (tower.health <= 0 || foe.pos.dst(tower.pos) >= nearest
                            || !tower.paths.reachable(foe.pos.x, foe.pos.y)) continue;
                    nearest = foe.pos.dst(tower.pos);
                    destination = tower.paths;
                }
            }
            destination.steer(foe.pos, step);
        }
        // Give each attacker room so a crowd can't collapse into a single sprite.
        for (Foe other : foes) {
            if (foe == other || other.summon > 0) continue;
            float spacing = (foe.radius() + other.radius()) * 0.85f;
            float gap = foe.pos.dst(other.pos);
            if (gap < spacing) step.mulAdd(force.set(foe.pos).sub(other.pos).nor(), 1.5f * (1 - gap / spacing));
        }
        float speed = foe.boss ? (foe.enraged() ? 77 : 54) : ranged ? 53 : 46 + 7 * Math.min(run.wave, 9);
        if (foe.kind == CINDERBUG) speed = 136;
        if (foe.kind == RIMEHORN) speed = 78;

        // Keep telegraphed charges at their advertised distance and timing.
        moveFoe(foe, step.limit(1), run.difficulty.speed(speed) * (1f - foe.slowAmount) * dt);

    }

    void moveFoe(Foe foe, Vector2 direction, float distance) {
        collisions.move(foe.pos, step.set(direction).scl(distance));
    }

    void hit(Fighter owner, Foe foe, int damage) {
        hit(owner, foe, damage, false);
    }

    void hit(Fighter owner, Foe foe, int damage, boolean burn) {
        if (foe.health <= 0) return;
        boolean alreadyEnraged = foe.enraged();
        if (foe.health * 10 <= foe.maxHealth * 3) damage += Math.round(damage * owner.run.effect(Upgrade.EXECUTE) / 100f);
        if (foe.braced()) damage = Math.max(1, Math.round(damage * 0.35f));
        owner.rumble.hitDealt(Math.min(foe.health, damage));
        foe.health = Math.max(0, foe.health - damage);
        foe.flash = 0.115f;
        shake = Math.max(shake, foe.health == 0 ? 2.4f : 1.6f);
        sound.play(Cue.HIT);
        popups.add(new Popup(foe.pos, Integer.toString(damage), burn ? EMBER : BOLT));
        if (foe.boss) {
            run.bossHealth = foe.health;
            if (foe.health > 0 && !alreadyEnraged && foe.enraged()) {
                run.notice(run.stage().bossName + " enraged!");
                sound.play(Cue.BOSS);
            }
        } else if (!burn && foe.castTime <= 0 && foe.rootTime <= 0) {
            // A locked attack line must stay where the warning was drawn.
            collisions.move(foe.pos, force.set(foe.pos).sub(owner.pos).nor().scl(4));
        }
        if (foe.health == 0) {
            if (foe.kind == CINDERBUG) attacks.zone(foe.pos, EnemyAttacks.Element.FIRE);
            owner.run.kill();
            run.remaining--;
            if (foe.boss) {
                // Swampy's summoned allies vanish along with their summoner.
                for (Foe other : foes) other.health = 0;
                run.remaining = 0;
            }
            drops.add(new Drop(COIN, foe.pos));
            if (kills() % 3 == 0) drops.add(new Drop(MANA, foe.pos));
            if (kills() % 10 == 0) drops.add(new Drop(HEALTH, foe.pos));
        }
    }

    private void duelDrops(float dt) {
        drops.removeIf(drop -> (drop.life -= dt) <= 0);
        collect(dt);
        if (nextDuelDrop == 0) nextDuelDrop = MathUtils.random(4f, 7f);
        if (run.time < nextDuelDrop || drops.size() >= 2) return;

        Fighter first = fighters[0], second = fighters[1];
        first.paths.target(first.pos);
        second.paths.target(second.pos);
        Vector2 spot = new Vector2();
        for (int i = 0; i < 48; i++) {
            float angle = MathUtils.random(MathUtils.PI2);
            spot.set(MathUtils.cos(angle), MathUtils.sin(angle)).scl(MathUtils.random(100f, 210f))
                    .mulAdd(first.pos, 0.5f).mulAdd(second.pos, 0.5f);
            if (first.pos.dst2(spot) < 90 * 90 || second.pos.dst2(spot) < 90 * 90) continue;
            if (!drops.isEmpty() && drops.get(0).pos.dst2(spot) < 90 * 90) continue;
            if (!collisions.walkable(spot.x, spot.y) || !first.paths.reachable(spot.x, spot.y)
                    || !second.paths.reachable(spot.x, spot.y)) continue;
            // Keep at most one of each kind on the ground.
            boolean health = drops.isEmpty() ? MathUtils.randomBoolean() : drops.get(0).kind == MANA;
            drops.add(new Drop(health ? HEALTH : MANA, spot));
            nextDuelDrop = run.time + MathUtils.random(6f, 10f);
            return;
        }
        nextDuelDrop = run.time + 1;
    }

    private void collect(float dt) {
        for (int i = drops.size() - 1; i >= 0; i--) {
            Drop drop = drops.get(i);
            Fighter collector = null;
            float distance = series == null ? 83 : 36;
            for (Fighter fighter : fighters) {
                RunState stats = fighter.run;
                if (!fighter.alive()) continue;
                if (drop.kind == MANA && stats.manaPotions >= stats.potionLimit()
                        && (series == null || stats.mana >= stats.maxMana)) continue;
                if (drop.kind == HEALTH && stats.healthPotions >= stats.potionLimit()
                        && (series == null || stats.health >= stats.maxHealth)) continue;
                float gap = drop.pos.dst(fighter.pos);
                if (gap <= distance) {
                    collector = fighter;
                    distance = gap;
                }
            }
            if (collector == null) continue;
            drop.pos.lerp(collector.pos, Math.min(1, dt * 10));
            if (distance <= 18) {
                RunState stats = collector.run;
                String reward = "+1";
                if (drop.kind == COIN) {
                    awardGold(3);
                    reward = "+3";
                } else if (series != null && drop.kind == HEALTH && stats.health < stats.maxHealth) {
                    int gain = Math.min(RunState.HEAL, stats.maxHealth - stats.health);
                    stats.health += gain;
                    reward = "+" + gain + " HP";
                } else if (series != null && drop.kind == MANA && stats.mana < stats.maxMana) {
                    float gain = Math.min(RunState.RESTORE, stats.maxMana - stats.mana);
                    stats.mana += gain;
                    reward = "+" + MathUtils.ceil(gain) + " MP";
                } else if (drop.kind == HEALTH) stats.healthPotions++;
                else if (drop.kind == MANA) stats.manaPotions++;
                drops.remove(i);
                sound.play(drop.kind == COIN ? Cue.COIN : Cue.POTION);
                popups.add(new Popup(collector.pos, reward, drop.kind));
            }
        }
    }

    private void finishWave() {
        towers.clear();
        for (Drop drop : drops) if (drop.kind == COIN) awardGold(3);
        drops.clear();
        shots.clear();
        attacks.clear();
        walls.clear();
        collisions.clearWalls();
        blasts.clear();
        foes.clear();
        shake = 0;
        run.clearGold = 10 + Math.min(run.wave, 10) * 3 + (run.level == 2 ? 25 : 0);
        awardGold(run.clearGold);
        for (Fighter fighter : fighters) {
            fighter.resetSpells();
            RunState stats = fighter.run;
            stats.chain = 0;
            stats.chainTime = stats.frenzy = stats.chilled = stats.bloodRush = 0;
            stats.noticeTime = 0;
            if (run.wave % 5 == 0) stats.sigils++;
            stats.health = fighter.alive() ? Math.min(stats.health + 20, stats.maxHealth) : stats.maxHealth / 3;
            stats.mana = stats.maxMana;
            stats.intermission = true;
            stats.restTime = RunState.BREAK_SECONDS;
        }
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
