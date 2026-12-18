package se.pedramfk.games.wizark;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import se.pedramfk.games.wizark.EnemyAttacks.Pulse;
import se.pedramfk.games.wizark.EnemyAttacks.Turret;
import se.pedramfk.games.wizark.GroveArt.Icon;

/** Show the collision radius, windup and locked direction of boss attacks. */
final class BossEffects {
    private static final Color CRIMSON = Color.valueOf("ff2856");
    private static final Color SUN = Color.valueOf("ffcc55");

    static void draw(Battle battle, SpriteBatch batch, GroveArt art, TextureRegion ring, TextureRegion disc,
                     TextureRegion pixel) {
        EnemyAttacks attacks = battle.attacks;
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

    private static void circle(SpriteBatch batch, TextureRegion shape, Vector2 center, float radius) {
        batch.draw(shape, center.x - radius, center.y - radius, 2 * radius, 2 * radius);
    }
}
