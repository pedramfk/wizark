package se.pedramfk.games.wizark;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import se.pedramfk.games.wizark.Battle.Foe;
import se.pedramfk.games.wizark.EnemyAttacks.Pulse;
import se.pedramfk.games.wizark.EnemyAttacks.Turret;
import se.pedramfk.games.wizark.GroveArt.Icon;

/** Show the collision radius, windup and locked direction of enemy attacks. */
final class BossEffects {
    private static final Color CRIMSON = Color.valueOf("ff2856");
    private static final Color SUN = Color.valueOf("ffcc55");
    private static final Color LEAF = Color.valueOf("a5ff63");

    static void draw(Battle battle, SpriteBatch batch, GroveArt art, TextureRegion ring, TextureRegion disc,
                     TextureRegion pixel) {
        EnemyAttacks attacks = battle.attacks;
        for (Foe foe : battle.foes) {
            if (foe.castTime > 0) windup(foe, batch, ring, disc, pixel);
        }
        for (Pulse pulse : attacks.pulses) {
            float radius = pulse.radius;
            if (radius <= 0) {
                if (radius > -74) {
                    batch.setColor(SUN);
                    circle(batch, ring, pulse.center, 30 - radius * 0.45f);
                }
                continue;
            }

            // Keep the entire contact band visible as it grows across the screen.
            batch.setColor(1, 0.35f, 0.1f, 0.85f);
            circle(batch, ring, pulse.center, radius + Pulse.HALF_WIDTH);
            batch.setColor(SUN);
            circle(batch, ring, pulse.center, radius);
            if (radius > Pulse.HALF_WIDTH) {
                batch.setColor(1, 0.95f, 0.7f, 0.7f);
                circle(batch, ring, pulse.center, radius - Pulse.HALF_WIDTH);
            }
        }
        if (attacks.draining != null) {
            Vector2 source = attacks.draining.pos;
            float radius = attacks.drainRadius;
            batch.setColor(1, 0.06f, 0.25f, 0.21f);
            circle(batch, disc, source, radius);
            batch.setColor(CRIMSON);
            circle(batch, ring, source, radius);
            circle(batch, ring, source, radius * attacks.drainTime / EnemyAttacks.DRAIN_TIME);
            for (Fighter fighter : battle.fighters) {
                float distance = source.dst(fighter.pos);
                if (fighter.alive() && distance <= radius) {
                    batch.draw(pixel, source.x, source.y + 14, 0, 2, distance, 4, 1, 1,
                            MathUtils.atan2Deg360(fighter.pos.y - source.y, fighter.pos.x - source.x));
                }
            }
        }
        for (Turret turret : attacks.turrets) {
            float x = turret.position.x, y = turret.position.y;
            if (turret.cooldown <= Turret.LOCK_TIME) {
                batch.setColor(SUN);
                for (int d = 22; d < 380; d += 18) {
                    batch.draw(pixel, x + d * turret.aim.x - 1, y + 15 + d * turret.aim.y, 3, 3);
                }
            }
            batch.setColor(1, 1, 1, Math.min(1, turret.life * 2));
            batch.draw(art.get(Icon.TURRET, battle.run.time), x - Icon.TURRET.width / 2f, y - 3);
            batch.setColor(SUN);
            batch.draw(pixel, x - 12, y - 6, 24 * turret.life / Turret.LIFETIME, 2);
        }
        batch.setColor(Color.WHITE);
    }

    private static void windup(Foe foe, SpriteBatch batch, TextureRegion ring, TextureRegion disc, TextureRegion pixel) {
        float x = foe.pos.x, y = foe.pos.y + 16;
        switch (foe.kind) {
            case HAWKEYE:
                // The bright dashes converge on a solid line just before the shot.
                float locked = 1 - foe.castTime / EnemyAttacks.ARROW_LOCK;
                float angle = foe.heading.angleDeg();
                batch.setColor(1, 0.1f, 0.2f, 0.45f + 0.4f * locked);
                batch.draw(pixel, x, y - 2, 0, 2, EnemyAttacks.ARROW_RANGE, 4, 1, 1, angle);
                batch.setColor(SUN);
                for (int d = 0; d < EnemyAttacks.ARROW_RANGE; d += 16) {
                    batch.draw(pixel, x + d * foe.heading.x, y + d * foe.heading.y - 1, 0, 1,
                            3 + 13 * locked, 2, 1, 1, angle);
                }
                break;
            case MENDER:
                Vector2 target = foe.patient.pos;
                float progress = 1 - foe.castTime / EnemyAttacks.MEND_TIME;
                batch.setColor(0.26f, 0.97f, 0.21f, 0.55f);
                batch.draw(pixel, x, y - 1, 0, 1, foe.pos.dst(target), 2, 1, 1,
                        MathUtils.atan2Deg360(target.y - foe.pos.y, target.x - x));
                batch.setColor(LEAF);
                circle(batch, ring, target, 24 - progress * 8);
                for (int i = 0; i < 3; i++) {
                    float t = (progress + i / 3f) % 1;
                    float px = MathUtils.lerp(x, target.x, t), py = MathUtils.lerp(y, target.y + 16, t);
                    batch.draw(pixel, px - 4, py - 1, 8, 2);
                    batch.draw(pixel, px - 1, py - 4, 2, 8);
                }
                break;
            case RIMEHORN:
                batch.setColor(0.31f, 0.82f, 1, 0.5f);
                batch.draw(disc, x - 25, y - 25, 50, 50);
                batch.setColor(0.72f, 0.97f, 1, 1);
                batch.draw(ring, x - 25, y - 25, 50, 50);
                batch.setColor(SUN);
                circle(batch, ring, foe.pos, 16 + 54 * foe.castTime / EnemyAttacks.BRACE_TIME);
                break;
            default: break;
        }
    }

    private static void circle(SpriteBatch batch, TextureRegion shape, Vector2 center, float radius) {
        batch.draw(shape, center.x - radius, center.y - radius, 2 * radius, 2 * radius);
    }
}
