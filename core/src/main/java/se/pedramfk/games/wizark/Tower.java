package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.Vector2;
import se.pedramfk.games.wizark.Battle.Foe;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import static se.pedramfk.games.wizark.Upgrade.*;

/** A stationary sentry. The builder owns its damage, chills and kills. */
final class Tower {
    static final float RADIUS = 15, FLASH = 0.16f;
    final Fighter owner;
    final Vector2 pos, endpoint = new Vector2();
    final GrovePaths paths;
    private final Battle battle;
    int health, maxHealth;
    float flash, hitFlash;
    private float reload, contactDelay;

    Tower(Fighter owner, Vector2 center, Battle battle) {
        this.owner = owner;
        this.battle = battle;
        pos = center.cpy();
        health = maxHealth = 55 + owner.run.effect(MASONRY);
        paths = battle.versus ? null : new GrovePaths(battle.collisions);
        if (paths != null) paths.target(pos);
    }

    static float range(RunState run) { return (run.duel ? 180 : 215) + 20 * run.level(PRISM); }

    int damage() {
        // Two persistent towers can fire together while Bastion is attacking.
        int base = Math.round(owner.run.damage * (battle.versus ? 0.28f : 0.7f)) + owner.run.effect(ARTILLERY);
        return Math.round(base * owner.spellMultiplier(owner.run.effect(CHANNEL), 0));
    }

    void hit(int amount) {
        if (amount <= 0 || health <= 0) return;
        health = Math.max(0, health - amount);
        hitFlash = FLASH;
        battle.popups.add(new Battle.Popup(pos, "-" + amount, GroveArt.Icon.EMBER));
        if (health == 0) battle.sound.play(GroveSound.Cue.HURT);
    }

    void contact(int amount) {
        if (contactDelay > 0) return;
        hit(amount);
        contactDelay = 0.65f;
    }

    void advance(float dt) {
        if (health <= 0) return;
        // A mid-wave Masonry purchase raises both values without repairing prior hits.
        int upgraded = 55 + owner.run.effect(MASONRY);
        health += upgraded - maxHealth;
        maxHealth = upgraded;
        flash = Math.max(0, flash - dt);
        hitFlash = Math.max(0, hitFlash - dt);
        contactDelay = Math.max(0, contactDelay - dt);
        reload = Math.max(0, reload - dt);
        if (reload > 0 || !owner.alive()) return;
        float nearest = range(owner.run) * range(owner.run);
        if (battle.versus) {
            Fighter rival = battle.other(owner);
            boolean inRange = rival.alive() && rival.pos.dst2(pos) <= nearest;
            if (inRange) nearest = rival.pos.dst2(pos);
            Tower target = null;
            for (Tower tower : battle.towers) {
                if (tower.owner == owner || tower.health <= 0 || tower.pos.dst2(pos) > nearest) continue;
                target = tower;
                nearest = pos.dst2(tower.pos);
            }
            if (target != null) {
                endpoint.set(target.pos);
                target.hit(damage());
            } else if (inRange) {
                endpoint.set(rival.pos);
                owner.magicHit(rival, damage());
            } else return;
        } else {
            Foe target = null;
            for (Foe foe : battle.foes) {
                if (foe.summon > 0 || foe.health <= 0 || foe.pos.dst2(pos) > nearest) continue;
                target = foe;
                nearest = pos.dst2(foe.pos);
            }
            if (target == null) return;
            endpoint.set(target.pos);
            owner.magicHit(target, damage());
        }
        flash = FLASH;
        reload = battle.versus ? 1.5f : 0.85f;
        battle.sound.play(GroveSound.Cue.BOLT);
    }
}
