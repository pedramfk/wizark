package se.pedramfk.games.wizark;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.maps.tiled.objects.TiledMapTileMapObject;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import se.pedramfk.games.wizark.Battle.Drop;
import se.pedramfk.games.wizark.Battle.Foe;
import se.pedramfk.games.wizark.Battle.Popup;
import se.pedramfk.games.wizark.Battle.Shot;
import se.pedramfk.games.wizark.Fighter.SunrayImpact;
import se.pedramfk.games.wizark.EnemyAttacks.Element;
import se.pedramfk.games.wizark.EnemyAttacks.Zone;
import se.pedramfk.games.wizark.GroveArt.Icon;
import se.pedramfk.games.wizark.LandmarkShops.Site;
import se.pedramfk.games.wizark.RunState.Mode;
import se.pedramfk.games.wizark.sprites.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static se.pedramfk.games.wizark.GroveArt.Icon.*;

/** Draw ground effects, depth-sorted actors, then airborne spells and feedback. */
final class GroveRenderer implements Disposable {
    private static final Color CYAN = Color.valueOf("6bfaff");
    private static final Color RED = Color.valueOf("ff593f");
    private static final Color GOLD = Color.valueOf("ffdb67");
    private static final Color INK = Color.valueOf("14192d");
    private static final Color MINT = Color.valueOf("83f7d1");
    private static final Color VENOM = Color.valueOf("d3fc51");
    private static final Color ICE = Color.valueOf("a5d9ff");
    private static final Color THORNS = Color.valueOf("ff974a");
    private static final Color VIOLET = Color.valueOf("e4b4ff");
    private static final float MUZZLE = 34;
    private static final int AIM_LENGTH = 30, AIM_HALF_WIDTH = 18;
    private static final Comparator<Foe> BY_DEPTH = Comparator.comparingDouble(f -> -f.pos.y);
    private final List<Foe> sorted = new ArrayList<>();
    private final List<Fighter> wizards = new ArrayList<>(2);
    private final GroveArt art;
    private final SpriteBatch batch;
    private final BitmapFont numbers = new BitmapFont();
    private final Texture shapes;
    private final TextureRegion ring, disc, pixel, beamGlow, beamCore, aimArrow;
    private float time;

    GroveRenderer(SpriteBatch batch, GroveArt art) {
        this.batch = batch;
        this.art = art;
        Pixmap atlas = new Pixmap(384, 128, Pixmap.Format.RGBA8888);
        atlas.setBlending(Pixmap.Blending.None);
        atlas.setColor(Color.WHITE);
        atlas.fillCircle(64, 64, 63);
        atlas.fillCircle(192, 64, 63);
        atlas.setColor(Color.CLEAR);
        atlas.fillCircle(64, 64, 61);
        for (int y = 0; y < 128; y++) {
            float cross = 1 - Math.abs(2 * y / 127f - 1);
            for (int x = 0; x < 64; x++) {
                float tip = Math.min(1, (63 - x) / 9f);
                atlas.setColor(1, 1, 1, cross * cross * tip);
                atlas.drawPixel(256 + x, y);
            }
        }
        for (int x = 0; x < 64; x++) {
            atlas.setColor(1, 1, 1, Math.min(1, (63 - x) / 6f));
            atlas.drawPixel(320 + x, 0);
        }
        drawAimGuide(atlas, 320, 4);
        shapes = new Texture(atlas);
        atlas.dispose();
        ring = new TextureRegion(shapes, 0, 0, 128, 128);
        disc = new TextureRegion(shapes, 128, 0, 128, 128);
        pixel = new TextureRegion(shapes, 192, 64, 1, 1);
        beamGlow = new TextureRegion(shapes, 256, 0, 64, 128);
        beamCore = new TextureRegion(shapes, 320, 0, 64, 1);
        aimArrow = new TextureRegion(shapes, 320, 4, AIM_HALF_WIDTH * 2 + 1, AIM_LENGTH);
    }

    // The guide points up in the unused space below the beam core in the atlas.
    private static void drawAimGuide(Pixmap atlas, int x, int y) {
        final int tipLength = 11;
        for (int d = 0; d < AIM_LENGTH; d++) {
            float bend = Math.max(0, 1 - d / (float) tipLength);
            float flare = Math.max(0, d - tipLength) / (float) (AIM_LENGTH - 1 - tipLength);
            float edge = 12 * (1 - bend * bend) + 4 * flare * flare;
            float fade = Math.min(1, (AIM_LENGTH - d) / 8f);
            for (int i = -AIM_HALF_WIDTH; i <= AIM_HALF_WIDTH; i++) {
                int offset = Math.abs(i);
                float rail = Math.max(0, 1 - Math.abs(offset - edge)) * 0.45f;
                float core = MathUtils.clamp(2 + flare * flare - offset, 0, 1) * MathUtils.clamp((d - 1) / 2f, 0, 1);
                float alpha = Math.max(core, rail);
                if (d < tipLength) {
                    // Sweep the rails into a bright, hollow arrowhead with an inset chevron.
                    float rim = Math.max(0, 1 - Math.abs(offset - edge) * 0.55f);
                    float inset = Math.max(0, 1 - Math.abs(offset - (d - 2) * 1.5f) * 0.65f);
                    alpha = Math.max(alpha, Math.max(rim, inset) * Math.min(1, (tipLength - d) / 3f));
                }
                atlas.setColor(1, 1, 1, fade * alpha);
                atlas.drawPixel(x + AIM_HALF_WIDTH + i, y + d);
            }
        }
    }

    void draw(Battle battle, Player[] players, List<TiledMapTileMapObject> landmarks, OrthographicCamera camera,
              LocalControls controls, LandmarkShops shops) {
        time = battle.run.time;
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        if (battle.treasure != null) {
            for (Vector2 barrel : battle.treasure.state.barrels) {
                stroke(barrel.x - 9, barrel.y - 2, 0, 18, 4, RED, 0.9f);
                centered(SPARK, barrel.x + 5, barrel.y + 13 + MathUtils.sin(time * 9));
            }
        }
        for (Drop drop : battle.drops) {
            float x = drop.pos.x, y = drop.pos.y;
            centered(SHADOW, x, y);
            centered(drop.kind, x, y + 11 + 2 * MathUtils.sin(time * 4 + x));
        }
        for (Zone zone : battle.attacks.zones) hazard(zone);
        BossEffects.draw(battle, batch, art, ring, disc, pixel);
        for (Battle.Wall wall : battle.walls) wall(wall);
        for (Battle.Blast blast : battle.blasts) explosion(blast);
        for (Tower tower : battle.towers) if (tower.health > 0) tower(tower);
        for (Foe foe : battle.foes) {
            if (foe.windup > 0) chargeLane(foe);
            if (foe.approach != null && foe.approach.active) approachLane(foe);
        }
        wizards.clear();
        for (Fighter fighter : battle.fighters) {
            sunrayCircle(fighter);
            if (fighter.tempest != null) lightning(fighter);
            if (fighter.bastion != null) bastion(fighter.bastion);
            if (fighter.pyre != null && fighter.pyre.burns > 0) forge(fighter);
            if (fighter.druid != null) garden(fighter);
            // Cast beneath the actors so even the widest beam keeps both silhouettes readable.
            if (fighter.beamTime > 0) {
                if (fighter.pyre != null) blaze(fighter);
                else if (fighter.druid != null) vine(fighter);
                else if (fighter.sunrayBeam) sunray(fighter, players[fighter.index]);
                else beam(fighter, players[fighter.index]);
            }
            for (SunrayImpact impact : fighter.sunrayImpacts) sunraySparks(impact, spellColor(fighter));
            if (fighter.slamTime > 0) {
                float t = fighter.slamTime / 0.34f;
                float radius = fighter.slamRadius();
                circle(disc, fighter.slamOrigin, radius, spellColor(fighter), t * 0.22f);
                circle(ring, fighter.slamOrigin, radius * (1 - t * t), spellColor(fighter), t);
                circle(ring, fighter.slamOrigin, radius, Color.WHITE, t);
            }
            if (fighter.run.frenzy > 0) circle(ring, fighter.pos, 20, GOLD, 0.8f);
            if (battle.multiplayer()) {
                Color color = fighter.index == 0 ? CYAN : GOLD;
                float radius = fighter.alive() ? 16 : Battle.RESCUE_DISTANCE;
                circle(disc, fighter.pos, radius, color, 0.14f);
                circle(ring, fighter.pos, radius, color, 0.8f);
            }
            wizards.add(fighter);
        }
        wizards.sort((a, b) -> Float.compare(b.pos.y, a.pos.y));
        sorted.clear();
        sorted.addAll(battle.foes);
        sorted.sort(BY_DEPTH);
        int next = 0;
        int nextWizard = 0;
        // The landmark list is static and already sorted from back to front.
        for (int i = 0; i <= landmarks.size(); i++) {
            TiledMapTileMapObject object = i < landmarks.size() ? landmarks.get(i) : null;
            float depth = object == null ? Float.NEGATIVE_INFINITY : object.getY();
            while (next < sorted.size() && sorted.get(next).pos.y >= depth) {
                Foe foe = sorted.get(next++);
                while (nextWizard < wizards.size() && wizards.get(nextWizard).pos.y > foe.pos.y) {
                    Fighter fighter = wizards.get(nextWizard++);
                    wizard(players[fighter.index], fighter.run);
                }
                enemy(foe);
            }
            while (nextWizard < wizards.size() && wizards.get(nextWizard).pos.y > depth) {
                Fighter fighter = wizards.get(nextWizard++);
                wizard(players[fighter.index], fighter.run);
            }
            if (object != null) landmark(object, battle);
        }
        atmosphere(battle.run.stage(), camera);
        if (battle.celebration > 0) {
            for (Fighter fighter : wizards) celebrate(fighter.pos, battle.celebration);
        }
        for (Foe foe : sorted) markers(foe, camera);
        for (Fighter fighter : wizards) {
            if (fighter.pyre != null && fighter.alive() && !fighter.run.intermission) heat(fighter);
            if (fighter.tempest != null) {
                for (Tempest.Burn burn : fighter.tempest.burns) embers(burn);
            }
        }
        for (Shot shot : battle.shots) {
            Icon icon = shot.icon;
            if (!shot.hostile && shot.owner.tempest != null) {
                float x = shot.pos.x, y = shot.pos.y + 16;
                Color hue = spellColor(shot.owner);
                arc(x - shot.velocity.x * 0.065f, y - shot.velocity.y * 0.065f, x, y, hue, 1);
                circle(disc, x, y, 7 + shot.owner.strikeRadius() * 0.65f, hue, 0.65f);
                centered(SPARK, x, y);
                continue;
            }
            if (icon == FEATHER || icon == SHARD || icon == ARROW) {
                batch.draw(art.get(icon, time), shot.pos.x - icon.width / 2f, shot.pos.y + 16 - icon.height / 2f,
                        icon.width / 2f, icon.height / 2f, icon.width, icon.height, 1, 1, shot.velocity.angleDeg());
                continue;
            }
            for (int i = 3; i >= 1; i--) {
                float size = 10 - 2 * i;
                batch.setColor(1, 1, 1, 0.85f - i * 0.2f);
                batch.draw(art.get(icon, time), shot.pos.x - shot.velocity.x * i * 0.021f - size / 2,
                        shot.pos.y + 16 - shot.velocity.y * i * 0.021f - size / 2, size, size);
            }
            if (shot.hostile) centered(icon, shot.pos.x, shot.pos.y + 16);
            else {
                Color spellColor = spellColor(shot.owner);
                float radius = 9 + shot.owner.strikeRadius() * 0.65f;
                if (spellColor != CYAN) circle(disc, shot.pos.x, shot.pos.y + 16, radius, spellColor, 0.85f);
                batch.setColor(spellColor == CYAN ? Color.WHITE : spellColor);
                batch.draw(art.get(BOLT, time), shot.pos.x - radius, shot.pos.y + 16 - radius, radius * 2, radius * 2);
                batch.setColor(Color.WHITE);
            }
        }
        for (Fighter fighter : wizards) {
            if (battle.run.mode != Mode.PLAYING || !fighter.alive()) continue;
            if (!controls.pad(fighter.index).active && fighter.index == 0) continue;
            // The stick has no mouse pointer. Mark the bolt path just beyond the wand.
            Player player = players[fighter.index];
            if (fighter.run.channelTime > 0 || fighter.ramming() || (fighter.bastion != null && fighter.bastion.aiming)) continue;
            Vector2 direction = player.getAim();
            if (direction.isZero()) continue;
            float x = player.getX() + direction.x * MUZZLE;
            float y = player.getY() + 16 + direction.y * MUZZLE;
            float width = aimArrow.getRegionWidth();
            tint(CYAN, 0.78f);
            batch.draw(aimArrow, x - width / 2, y, width / 2, 0,
                    width, AIM_LENGTH, 1, 1, direction.angleDeg() - 90);
            batch.setColor(Color.WHITE);
        }
        for (Popup pop : battle.popups) {
            float progress = 1 - pop.life / 0.65f;
            float x = pop.pos.x, y = pop.pos.y + 32 + progress * 33;
            if (pop.life > 0.38f) {
                for (int i = 0; i < 6; i++) {
                    float angle = i * MathUtils.PI / 3 + x;
                    centered(SPARK, x + MathUtils.cos(angle) * progress * 64,
                            pop.pos.y + 16 + MathUtils.sin(angle) * progress * 64);
                }
            }
            numbers.setColor(INK);
            numbers.draw(batch, pop.text, x + 1, y - 1, 0, Align.center, false);
            numbers.setColor(pop.kind == EMBER ? RED : pop.kind == BOLT ? Color.WHITE : pop.kind == MANA ? CYAN : GOLD);
            numbers.draw(batch, pop.text, x, y, 0, Align.center, false);
        }
        if (!battle.versus && (battle.run.mode == Mode.REST || battle.run.mode == Mode.PLAYING)) {
            if (!battle.run.tutorial && shops.gate != null) waygate(battle, shops, controls, camera);
            for (Site site : shops.sites) {
                Fighter visitor = battle.closest(site.position);
                if (shops.nearest(visitor.pos) == site) {
                    sign(site, camera, visitor.pos, controls.label(visitor.index, Gamepad.Action.TRADE),
                            site.shop.complete(visitor.run));
                } else if (battle.run.mode == Mode.REST) {
                    sign(site, camera, null, "", battle.shopComplete(site.shop));
                }
            }
        }
        batch.setColor(Color.WHITE);
        batch.end();
    }

    private void waygate(Battle battle, LandmarkShops shops, LocalControls controls, OrthographicCamera camera) {
        RunState run = battle.run;
        Vector2 gate = shops.gate;
        Fighter visitor = battle.closest(gate);
        boolean near = shops.atGate(visitor.pos);
        if (!near && !run.waygateOpen()) return;
        if (run.waygateOpen()) {
            for (int i = 0; i < 10; i++) {
                float phase = (time * 0.6f + i * 0.1f) % 1;
                float offset = MathUtils.sin(time * 2 + i * 2.4f) * (18 + 12 * phase);
                tint(i % 2 == 0 ? GOLD : VIOLET, MathUtils.sin(phase * MathUtils.PI));
                batch.draw(art.get(SPARK, time), gate.x + offset - 5, gate.y + 10 + phase * 90, 10, 10);
            }
        }
        float top = camera.position.y + camera.viewportHeight * camera.zoom / 2;
        float y = gate.y + 119;
        if (y > top - 102 * camera.zoom) y = gate.y - 115;
        String label = run.waygateOpen() ? (near ? controls.label(visitor.index, Gamepad.Action.TRADE)
                + "   Travel to " : "Waygate to ") + run.destination()
                : run.wave <= RunState.WAVES ? "Gate opens after wave 30" : "Gate closed in combat";
        float width = Math.max(168, label.length() * 8 + 14);
        tint(run.waygateOpen() ? VIOLET : GOLD, 1);
        batch.draw(pixel, gate.x - width / 2, y - 13, width, 26);
        batch.setColor(INK);
        batch.draw(pixel, gate.x - width / 2 + 2, y - 11, width - 4, 22);
        numbers.setColor(near && run.waygateOpen() ? MINT : Color.WHITE);
        numbers.draw(batch, label, gate.x, y + 6, 0, Align.center, false);
        batch.setColor(Color.WHITE);
    }

    private Color spellColor(Fighter fighter) {
        if (fighter.bastion != null) return GOLD;
        if (fighter.pyre != null) return THORNS;
        if (fighter.druid != null) return VENOM;
        if (fighter.tempest != null && fighter.run.staff == Upgrade.STAFF) return VIOLET;
        return fighter.run.staff == Upgrade.STAFF ? CYAN : fighter.run.staff.skinColor();
    }

    private void tower(Tower tower) {
        float x = tower.pos.x, y = tower.pos.y;
        Color owner = tower.owner.index == 0 ? CYAN : GOLD;
        centered(SHADOW, x, y);
        circle(ring, tower.pos, Tower.RADIUS, owner, 0.9f);
        batch.setColor(tower.hitFlash > 0 ? RED : Color.WHITE);
        batch.draw(art.get(SENTRY, time), x - 16, y - 3);
        batch.setColor(INK);
        batch.draw(pixel, x - 16, y + 42, 32, 5);
        batch.setColor(owner);
        batch.draw(pixel, x - 15, y + 43, 30f * tower.health / tower.maxHealth, 3);
        batch.setColor(Color.WHITE);
        if (tower.flash > 0) {
            float fade = tower.flash / Tower.FLASH;
            float dx = tower.endpoint.x - x, dy = tower.endpoint.y + 14 - (y + 34);
            float angle = MathUtils.atan2Deg360(dy, dx);
            float length = Vector2.len(dx, dy);
            stroke(x, y + 34, angle, length, 6, GOLD, 0.42f * fade);
            stroke(x, y + 34, angle, length, 2, Color.WHITE, fade);
            circle(disc, x, y + 34, 8, GOLD, fade);
        }
    }

    private void bastion(Bastion kit) {
        Vector2 pos = kit.caster.pos;
        if (kit.aiming) {
            Color color = kit.buildable() ? MINT : RED;
            circle(ring, pos, kit.reach(), GOLD, 0.35f);
            circle(ring, kit.center, Tower.range(kit.run), color, 0.45f);
            circle(disc, kit.center, Tower.RADIUS, color, 0.5f);
            circle(ring, kit.center, Tower.RADIUS, color, 1);
            tint(color, 0.78f);
            batch.draw(art.get(SENTRY, time), kit.center.x - 16, kit.center.y - 3);
        }
        if (kit.ramming()) {
            float angle = kit.direction.angleDeg();
            float length = Math.min(75, kit.start.dst(pos));
            for (int i = -1; i <= 1; i++) {
                float x = pos.x - i * kit.direction.y * kit.width();
                float y = pos.y + 8 + i * kit.direction.x * kit.width();
                stroke(x, y, angle + 180, length, i == 0 ? 10 : 4, GOLD, 0.45f);
            }
            for (int i = -6; i <= 6; i++) {
                float a = angle + i * 12;
                float x = pos.x + MathUtils.cosDeg(a) * (kit.width() + 6);
                float y = pos.y + 14 + MathUtils.sinDeg(a) * (kit.width() + 6);
                circle(disc, x, y, 4, GOLD, 0.85f);
                circle(disc, x, y, 2, Color.WHITE, 0.95f);
            }
        }
        if (kit.flash > 0) {
            float fade = kit.flash / Bastion.IMPACT_TIME;
            float radius = kit.impactRadius();
            circle(disc, kit.impact, radius, GOLD, 0.24f * fade);
            circle(ring, kit.impact, radius, GOLD, fade);
            circle(ring, kit.impact, radius * (1 - fade), Color.WHITE, fade);
            if (kit.run.has(Upgrade.FORK)) circle(ring, kit.impact, radius + 32, THORNS, fade);
        }
        batch.setColor(Color.WHITE);
    }

    private void heat(Fighter fighter) {
        Pyre pyre = fighter.pyre;
        float y = fighter.pos.y + 58;
        for (int i = 0; i < pyre.capacity(); i++) {
            float x = fighter.pos.x + (i - (pyre.capacity() - 1) / 2f) * 9;
            circle(disc, x, y, 4, INK, 0.9f);
            if (i < pyre.heat) {
                circle(disc, x, y, 3, THORNS, 1);
                circle(disc, x, y, 1.6f, GOLD, 1);
                stroke(x, y + 2, 90, 2 + MathUtils.sin(time * 10 + i), 2, THORNS, 1);
            }
        }
        batch.setColor(Color.WHITE);
    }

    private void forge(Fighter caster) {
        float r = caster.slamRadius(), pulse = caster.pyre.nextBurn / Pyre.BURN_INTERVAL;
        circle(disc, caster.slamOrigin, r, RED, 0.12f + 0.12f * pulse);
        circle(ring, caster.slamOrigin, r, THORNS, 0.72f);
        circle(ring, caster.slamOrigin, r * (1 - pulse), GOLD, pulse);
        for (int i = 0; i < 32; i++) {
            float t = (time * 2 + i * 0.37f) % 1;
            float x = caster.slamOrigin.x + MathUtils.cos(i * 2.4f) * r * 0.9f;
            float y = caster.slamOrigin.y + MathUtils.sin(i * 2.4f) * r * 0.9f;
            stroke(x, y + 12 * t, 80, 9 * (1 - t), 4, THORNS, 1 - t);
            circle(disc, x, y + 6 * t, 3, GOLD, 1 - t);
        }
    }

    private void blaze(Fighter caster) {
        float fade = caster.beamTime / Fighter.BEAM_FADE;
        float angle = caster.rayDirection.angleDeg(), half = caster.pyre.halfAngle;
        float x = caster.spellOrigin.x, y = caster.spellOrigin.y + 12;
        float reach = caster.pyre.range();
        for (int i = -30; i <= 30; i++) {
            float a = angle + half * i / 30;
            float span = reach * (0.91f + 0.09f * MathUtils.sin(time * 24 + i * 3.5f));
            sunrayLayer(beamGlow, x, y, a, reach, 28, RED, fade * 0.48f);
            sunrayLayer(beamCore, x, y, a, span, 6, THORNS, fade * 0.68f);
            if (i % 3 == 0) {
                sunrayLayer(beamCore, x, y, a, span * 0.76f, 4, GOLD, fade);
                circle(disc, x + MathUtils.cosDeg(a) * span, y + MathUtils.sinDeg(a) * span, 4, GOLD, fade);
            }
        }
        batch.setColor(Color.WHITE);
    }

    private void garden(Fighter caster) {
        Druid druid = caster.druid;
        Color hue = caster.index == 0 ? MINT : GOLD;
        for (Druid.Seed seed : druid.seeds) {
            float alpha = Math.min(1, seed.life * 2);
            circle(ring, seed.pos, druid.radius(), hue, alpha * 0.32f);
            circle(disc, seed.pos, 9, INK, alpha * 0.85f);
            circle(ring, seed.pos, 10, hue, alpha);
            float bob = MathUtils.sin(time * 4 + seed.pos.x);
            stroke(seed.pos.x, seed.pos.y - 4, 90, 10 + bob, 3, MINT, alpha);
            stroke(seed.pos.x, seed.pos.y, 145, 7, 4, VENOM, alpha);
            stroke(seed.pos.x, seed.pos.y + 2, 40, 6, 4, VENOM, alpha);
            circle(disc, seed.pos.x, seed.pos.y + 7 + bob, 3, GOLD, alpha);
        }
        float fade = druid.burstTime / Druid.BURST_TIME;
        for (Druid.Seed seed : druid.bursts) {
            float radius = druid.radius() * (1 - fade * fade);
            circle(disc, seed.pos, radius, MINT, 0.22f * fade);
            circle(ring, seed.pos, radius, VENOM, fade);
            for (int i = 0; i < 12; i++) {
                float a = 30 * i + fade * 32;
                float x = seed.pos.x + radius * MathUtils.cosDeg(a);
                float y = seed.pos.y + radius * MathUtils.sinDeg(a);
                stroke(x, y, a + 140, 13, 5, MINT, fade);
                circle(disc, x, y, 3, GOLD, fade);
            }
        }
    }

    private void vine(Fighter caster) {
        float fade = caster.beamTime / Fighter.BEAM_FADE;
        float angle = caster.rayDirection.angleDeg(), span = caster.spellOrigin.dst(caster.beamEnd);
        float x = caster.spellOrigin.x, y = caster.spellOrigin.y + 15;
        stroke(x, y, angle, span, 2 * caster.beamRadius(), MINT, fade * 0.32f);
        for (int i = 0; i < 36; i++) {
            float d = span * i / 36, offset = MathUtils.sin(time * 15 + i * 0.55f) * caster.beamRadius() * 0.45f;
            float px = x + d * caster.rayDirection.x - offset * caster.rayDirection.y;
            float py = y + d * caster.rayDirection.y + offset * caster.rayDirection.x;
            stroke(px, py, angle, span / 36 + 2, 6, MINT, fade);
            if (i % 2 == 0) stroke(px, py, angle + (i % 4 == 0 ? 50 : -50), 13, 5, VENOM, fade);
        }
        batch.setColor(Color.WHITE);
    }

    private void embers(Tempest.Burn burn) {
        float fade = burn.fade();
        for (int i = 0; i < 7; i++) {
            float t = (time * 1.8f + i * 0.37f) % 1;
            float x = burn.pos.x + MathUtils.sin(i * 2.4f + t) * 11;
            float y = burn.pos.y + 4 + t * 26;
            stroke(x, y, 85, 7 * (1 - t), 3, THORNS, fade * (1 - t));
            circle(disc, x, y, 1.6f, GOLD, fade * (1 - t));
        }
    }

    private void lightning(Fighter caster) {
        Tempest spell = caster.tempest;
        Color hue = spellColor(caster);
        if (spell.chainFlash > 0) {
            arc(spell.chainStart.x, spell.chainStart.y + 16, spell.chainEnd.x, spell.chainEnd.y + 16,
                    hue, spell.chainFlash / Tempest.FLASH);
        }
        if (spell.surgeFlash > 0) {
            float fade = spell.surgeFlash / Tempest.FLASH;
            if (spell.burnRadius > 0) {
                Vector2 start = spell.surgeStart, end = spell.surgeEnd;
                float radius = spell.burnRadius;
                if (!start.equals(end)) {
                    float angle = MathUtils.atan2Deg360(end.y - start.y, end.x - start.x);
                    stroke(start.x, start.y, angle, start.dst(end), 2 * radius, THORNS, 0.24f * fade);
                    circle(disc, start, radius, THORNS, 0.24f * fade);
                }
                circle(disc, end, radius, THORNS, 0.24f * fade);
                circle(ring, end, radius, THORNS, fade);
            }
            arc(spell.surgeStart.x, spell.surgeStart.y + 8, spell.surgeEnd.x, spell.surgeEnd.y + 8, hue, fade);
            circle(ring, spell.surgeEnd, Tempest.SURGE_WIDTH, hue, fade);
        }
        if (!spell.visible()) return;
        float x = spell.center.x, y = spell.center.y, radius = spell.radius();
        float flash = spell.stormFlash / Tempest.FLASH;
        Color owner = caster.index == 0 ? CYAN : GOLD;
        if (spell.aiming) {
            circle(ring, caster.pos, spell.reach(), hue, 0.35f);
            float angle = MathUtils.atan2Deg360(y - caster.pos.y, x - caster.pos.x);
            stroke(caster.pos.x, caster.pos.y, angle, caster.pos.dst(spell.center), 2, owner, 0.65f);
            circle(ring, spell.center, 13 + MathUtils.sin(time * 9), owner, 1);
        }
        circle(disc, x, y, radius, hue, 0.12f + flash * 0.19f);
        circle(ring, x, y, radius, owner, 0.95f);
        if (spell.warning > 0) {
            circle(ring, x, y, radius * (1 - spell.warning / Tempest.WARNING), Color.WHITE, 0.85f);
        }
        for (int i = 0; i < 6; i++) {
            float angle = time * 90 + 60 * i;
            float dx = MathUtils.cosDeg(angle), dy = MathUtils.sinDeg(angle);
            stroke(x + dx * radius, y + dy * radius, angle + 180, 11, 3, owner, 1);
            if (flash > 0 && i % 2 == 0) {
                arc(x + dx * 40, y + 145, x + dx * radius * 0.55f, y + dy * radius * 0.55f, hue, flash);
            }
        }
        if (flash > 0) {
            arc(x, y + 180, x, y, owner, flash);
            circle(ring, x, y, radius * (1 - flash), Color.WHITE, flash);
        }
        centered(SPARK, x, y);
    }

    // Animate the jagged core without consuming random numbers from combat.
    private void arc(float x, float y, float endX, float endY, Color hue, float alpha) {
        float dx = endX - x, dy = endY - y;
        float length = Vector2.len(dx, dy);
        int steps = Math.max(4, (int) (length / 12));
        float px = x, py = y;
        for (int i = 1; i <= steps; i++) {
            float t = (float) i / steps;
            float jitter = i == steps ? 0 : MathUtils.sin(i * 8.6f + (int) (time * 26) + x)
                    * Math.min(0.11f, 9 / Math.max(1, length));
            float nx = x + dx * t - dy * jitter, ny = y + dy * t + dx * jitter;
            float angle = MathUtils.atan2(ny - py, nx - px) * MathUtils.radiansToDegrees;
            float span = Vector2.dst(px, py, nx, ny) + 1;
            stroke(px, py, angle, span, 6, hue, alpha * 0.72f);
            stroke(px, py, angle, span, 2, Color.WHITE, alpha);
            px = nx;
            py = ny;
        }
        batch.setColor(Color.WHITE);
    }

    private void beam(Fighter fighter, Player player) {
        float power = fighter.beamTime / Fighter.BEAM_FADE;
        float angle = fighter.rayDirection.angleDeg();
        float radius = fighter.beamRadius();
        float span = fighter.spellOrigin.dst(fighter.beamEnd) - MUZZLE;
        Color hue = spellColor(fighter);
        float x = fighter.spellOrigin.x + fighter.rayDirection.x * MUZZLE;
        float y = fighter.spellOrigin.y + 16 + fighter.rayDirection.y * MUZZLE;
        conduit(fighter, player, x, y, hue, power);
        sunrayLayer(beamGlow, x, y, angle, span, radius * 3, hue, power);
        sunrayLayer(beamCore, x, y, angle, span, radius * 1.3f * power, hue, power);
        sunrayLayer(beamCore, x, y, angle, span, radius * 0.6f * power, Color.WHITE, power);
        batch.setColor(Color.WHITE);
    }

    private void conduit(Fighter fighter, Player player, float x, float y, Color hue, float power) {
        Vector2 tip = player.beamTip();
        float ax = fighter.spellOrigin.x + tip.x, ay = fighter.spellOrigin.y + tip.y;
        float angle = MathUtils.atan2Deg360(y - ay, x - ax);
        float length = Vector2.dst(ax, ay, x, y);
        stroke(ax, ay, angle, length, 5 * power, hue, 0.85f * power);
        stroke(ax, ay, angle, length, 2 * power, Color.WHITE, power);
        circle(disc, x, y, 6 * power, hue, power);
    }

    private void sunrayCircle(Fighter fighter) {
        float charge = fighter.sunrayCharge();
        float remaining = fighter.run.channelTime;
        if (charge <= 0 && remaining <= 0) return;
        float age = fighter.run.channelDuration() - remaining;
        float power = remaining > 0 ? 1 : charge;
        float radius = remaining > 0 ? 34 + 1.5f * MathUtils.sin(time * 10) : 50 - 16 * charge;
        Vector2 pos = fighter.spellOrigin;
        Color hue = spellColor(fighter);
        circle(disc, pos, radius, hue, power * 0.19f);
        circle(ring, pos, radius, GOLD, power * 0.9f);
        circle(ring, pos, radius - 7, hue, power * 0.8f);
        for (int i = 0; i < 6; i++) {
            float angle = time * 54 + i * 60;
            float x = pos.x + radius * MathUtils.cosDeg(angle);
            float y = pos.y + radius * MathUtils.sinDeg(angle);
            stroke(x, y, angle + 139, 8, 2, Color.WHITE, power * 0.8f);
            stroke(x, y, angle - 139, 8, 2, Color.WHITE, power * 0.8f);
        }
        if (remaining > 0 && age < 0.30f) {
            float travel = age / 0.30f;
            circle(ring, pos, 32 + 71 * travel, GOLD, (1 - travel) * 0.85f);
        }
        batch.setColor(Color.WHITE);
    }

    private void sunray(Fighter fighter, Player player) {
        float remaining = fighter.run.channelTime;
        float fade = remaining > 0 ? 1 : fighter.beamTime / Fighter.BEAM_FADE;
        float launch = Math.max(0, 1 - (fighter.run.channelDuration() - remaining) / 0.22f);
        Vector2 axis = fighter.rayDirection;
        float angle = axis.angleDeg();
        float x = fighter.spellOrigin.x + axis.x * MUZZLE;
        float y = fighter.spellOrigin.y + 16 + axis.y * MUZZLE;
        float radius = fighter.beamRadius();
        float span = fighter.spellOrigin.dst(fighter.beamEnd) - MUZZLE;
        Color hue = spellColor(fighter);
        if (remaining > 0) conduit(fighter, player, x, y, hue, 1);

        // A narrow white filament leaves the colored rim free to show the damage width.
        float width = radius * (1 + 0.06f * MathUtils.sin(time * 31) + launch * 0.24f) * fade;
        sunrayLayer(beamGlow, x, y, angle, span, radius * 4.8f, hue, 0.90f * fade);
        sunrayLayer(beamCore, x, y, angle, span, width * 1.8f, hue, 0.5f * fade);
        sunrayLayer(beamCore, x, y, angle, span, width * 1.22f, GOLD, 0.95f * fade);
        sunrayLayer(beamCore, x, y, angle, span, width * 0.65f, Color.WHITE, fade);

        // Streaks move away from the caster. Every fifth streak grows into a traveling spark.
        for (int i = 0; i < 32; i++) {
            float phase = time * (0.86f + 0.08f * (i % 5)) + i * 0.618f;
            float along = (phase - MathUtils.floor(phase)) * span;
            float offset = (i % 2 == 0 ? -1 : 1) * width * (0.6f + (i % 7) * 0.12f);
            float px = x + axis.x * along - axis.y * offset;
            float py = y + axis.y * along + axis.x * offset;
            float alpha = fade * Math.min(1, (span - along) / 70);
            stroke(px, py, angle, Math.min(8 + i % 4 * 5, span - along), 2,
                    i % 3 == 0 ? Color.WHITE : hue, alpha);
            if (i % 5 == 0) {
                tint(GOLD, alpha);
                batch.draw(art.get(SPARK, time), px - 4, py - 4, 8, 8);
            }
        }
        // A foreshortened lens at the wand and expanding wavefronts down the ray.
        for (int i = 0; i < 4; i++) {
            float phase = i == 0 ? 0 : (time * 1.3f + i / 3f) % 1;
            float cx = x + axis.x * phase * span, cy = y + axis.y * phase * span;
            float r = width * (1.3f + phase * 0.55f);
            tint(i == 0 ? GOLD : Color.WHITE, (1 - phase) * fade);
            batch.draw(ring, cx - r, cy - r, r, r, 2 * r, 2 * r, 0.38f, 1, angle);
        }
        circle(disc, x, y, (8 + 4 * launch) * fade, Color.WHITE, fade);
        for (int side = -1; side <= 1; side += 2) {
            stroke(x, y, angle + 90 * side, (width + 9 + 12 * launch) * fade, 2, GOLD, fade);
        }
        batch.setColor(Color.WHITE);
    }

    private void sunrayLayer(TextureRegion texture, float x, float y, float angle, float span, float width, Color hue, float alpha) {
        tint(hue, alpha);
        batch.draw(texture, x, y - width / 2, 0, width / 2, span, width, 1, 1, angle);
    }

    private void sunraySparks(SunrayImpact impact, Color hue) {
        float fade = impact.life / SunrayImpact.DURATION, age = 1 - fade;
        float x = impact.pos.x, y = impact.pos.y + 16;
        circle(ring, x, y, 9 + 25 * age, GOLD, fade * 0.9f);
        for (int i = 0; i < 7; i++) {
            float angle = impact.angle + (i - 3) * 24;
            float travel = age * (28 + (i * 13) % 18);
            stroke(x + MathUtils.cosDeg(angle) * travel, y + MathUtils.sinDeg(angle) * travel,
                    angle, 15 * fade, 2 + fade, i % 2 == 0 ? GOLD : hue, fade);
        }
        batch.setColor(Color.WHITE);
    }

    private void wall(Battle.Wall wall) {
        Rectangle box = wall.bounds;
        float alpha = Math.min(1, wall.life * 3);
        boolean vertical = box.width < box.height;
        float length = Math.max(box.width, box.height);
        tint(INK, alpha);
        batch.draw(pixel, box.x, box.y, box.width, box.height + 5);
        for (int i = 0; i < length; i += 20) {
            float span = Math.min(20, length - i) - 2;
            float x = box.x + 1 + (vertical ? 0 : i), y = box.y + 1 + (vertical ? i : 0);
            tint(THORNS, alpha);
            batch.draw(pixel, x, y, vertical ? 10 : span, vertical ? span : 10);
            tint(GOLD, alpha);
            batch.draw(pixel, x, y + (vertical ? span : 10), vertical ? 10 : span, 4);
        }
        batch.setColor(Color.WHITE);
    }

    private void explosion(Battle.Blast blast) {
        float t = blast.life / 0.4f;
        float radius = Battle.BLAST_RADIUS;
        circle(disc, blast.center, radius, RED, t * 0.55f);
        circle(ring, blast.center, radius * (1 - t * t), GOLD, t);
        for (int i = 0; i < 12; i++) {
            float angle = MathUtils.PI2 * i / 12;
            float distance = radius * (1 - t) * (i % 2 == 0 ? 1f : 0.65f);
            float x = blast.center.x + MathUtils.cos(angle) * distance;
            float y = blast.center.y + MathUtils.sin(angle) * distance;
            tint(Color.WHITE, t);
            batch.draw(art.get(EMBER, time), x - 10, y - 10, 20, 20);
        }
        batch.setColor(Color.WHITE);
    }

    private void hazard(Zone zone) {
        Element element = zone.element;
        Color hue;
        switch (element) {
            case THORNS: hue = THORNS; break;
            case VENOM: hue = VENOM; break;
            case ICE: hue = ICE; break;
            default: hue = RED;
        }
        float radius = element.radius;
        if (zone.countdown > 0) {
            // The moving ring meets the fixed damage boundary at impact.
            float progress = 1 - zone.countdown / element.warning;
            circle(disc, zone.center, radius, RED, 0.13f + 0.20f * progress);
            circle(ring, zone.center, radius, RED, 1);
            circle(ring, zone.center, radius * progress, hue == RED ? GOLD : hue, 1);
            return;
        }

        float elapsed = -zone.countdown;
        float flash = Math.max(0, 1 - elapsed * 6);
        circle(disc, zone.center, radius, hue, 0.38f + 0.42f * flash);
        circle(ring, zone.center, radius, hue, 1);
        // Poison lingers and bubbles. The other attacks erupt once.
        for (int i = 0; i < 10; i++) {
            float phase = element == Element.VENOM ? (elapsed * 1.4f + 0.37f * i) % 1 : elapsed / element.duration;
            float angle = MathUtils.PI2 * i / 10;
            float r = radius * (i % 2 == 0 ? 0.45f : 0.78f);
            float x = zone.center.x + MathUtils.cos(angle) * r;
            float y = zone.center.y + MathUtils.sin(angle) * r;
            float rise = MathUtils.sin(phase * MathUtils.PI);
            switch (element) {
                case VENOM:
                    circle(disc, x, y + phase * 7, 3 * rise, Color.WHITE, 0.78f);
                    break;
                case THORNS:
                    stroke(x, y, 80 + i % 3 * 10, 18 * rise, 5, THORNS, 1);
                    stroke(x, y, 80 + i % 3 * 10, 23 * rise, 2, GOLD, 1);
                    break;
                case ICE:
                case FIRE:
                    tint(hue, rise);
                    batch.draw(art.get(SPARK, time), x - 5, y - 5 + phase * 20, 10, 10);
                    break;
            }
        }
        batch.setColor(Color.WHITE);
    }

    private void approachLane(Foe foe) {
        BossApproach move = foe.approach;
        Vector2 end = move.path[BossApproach.STEPS];
        float radius = foe.radius() + 5;
        float alpha = move.windup > 0 ? 0.95f : 0.58f;
        // The last ring is the boss's contact radius. Dots follow the actual turns.
        circle(disc, end, radius, RED, 0.18f);
        circle(ring, end, radius, RED, alpha);
        if (move.windup > 0) circle(ring, end, radius * move.warningFraction(), GOLD, 1);
        Vector2 last = foe.pos;
        for (int i = (int) (move.progress * BossApproach.STEPS) + 1; i <= BossApproach.STEPS; i++) {
            Vector2 point = move.path[i];
            if (last.dst2(point) < 1) continue;
            float angle = MathUtils.atan2Deg360(point.y - last.y, point.x - last.x);
            stroke(last.x, last.y, angle, last.dst(point) + 1, 5, INK, alpha);
            stroke(last.x, last.y, angle, last.dst(point) + 1, 2, RED, alpha);
            if (i % 3 == 0) circle(disc, point, 3, GOLD, alpha);
            last = point;
        }
        batch.setColor(Color.WHITE);
    }

    private void chargeLane(Foe foe) {
        float radius = foe.radius() + 5;
        float length = EnemyAttacks.chargeLength(foe);
        float angle = foe.heading.angleDeg();
        float dx = foe.heading.x, dy = foe.heading.y;
        float x = foe.pos.x, y = foe.pos.y;
        stroke(x, y, angle, length, radius * 2, RED, 0.23f);
        stroke(x - dy * radius, y + dx * radius, angle, length, 2, RED, 0.96f);
        stroke(x + dy * radius, y - dx * radius, angle, length, 2, RED, 0.96f);
        circle(disc, x + dx * length, y + dy * length, radius, RED, 0.2f);
        // March the chevrons along the locked heading, even when the player moves.
        for (float d = 14 + (time * 80) % 32; d < length; d += 32) {
            stroke(x + dx * d, y + dy * d, angle + 140, 10, 3, GOLD, 0.88f);
            stroke(x + dx * d, y + dy * d, angle - 140, 10, 3, GOLD, 0.88f);
        }
        batch.setColor(Color.WHITE);
    }

    private void bindingRing(float x, float y, float radius, float remaining) {
        float fade = Math.min(1, remaining * 5);
        circle(ring, x, y, radius, VIOLET, fade);
        for (int i = 0; i < 4; i++) {
            float angle = 45 + 90 * i;
            stroke(x + MathUtils.cosDeg(angle) * (radius + 2), y + MathUtils.sinDeg(angle) * (radius + 2),
                    angle + 180, 7, 3, MINT, fade);
        }
        batch.setColor(Color.WHITE);
    }

    private void wizard(Player player, RunState run) {
        float x = player.getX(), y = player.getY() + 20;
        if (run.rootTime > 0) bindingRing(x, player.getY(), 16, run.rootTime);
        if (run.stunTime > 0) {
            for (int i = 0; i < 3; i++) {
                float angle = time * 10 + i * MathUtils.PI2 / 3;
                centered(SPARK, x + MathUtils.cos(angle) * 15, y + 24 + MathUtils.sin(angle) * 5);
            }
        }
        float danger = run.lowHealth() ? run.pulse() : 0;
        boolean shield = run.has(Upgrade.AEGIS) && run.shieldCooldown <= 0;
        if (shield) circle(disc, x, y, 29, CYAN, 0.11f);
        if (danger > 0) circle(disc, x, y, 26, RED, danger * 0.24f);
        if (run.health == 0) tint(ICE, 0.57f);
        else if (run.invulnerable > 0 && (int) (run.invulnerable * 16) % 2 == 0) {
            if (run.shieldCooldown > 0 && run.shieldCooldown > run.effect(Upgrade.AEGIS) - 0.6f) tint(CYAN, 0.88f);
            else batch.setColor(1, 0.55f, 0.55f, 0.75f);
        } else if (run.chilled > 0) {
            batch.setColor(ICE);
        } else {
            batch.setColor(1, 1 - danger * 0.55f, 1 - danger * 0.45f, 1);
        }
        player.draw(batch);
        batch.setColor(Color.WHITE);
        if (run.afterglow > 0) {
            float fade = Math.min(1, run.afterglow * 12);
            circle(ring, x, y, 24, GOLD, 0.85f * fade);
            for (int i = 0; i < 4; i++) {
                float angle = time * 360 + i * 90;
                circle(disc, x + MathUtils.cosDeg(angle) * 24, y + MathUtils.sinDeg(angle) * 24,
                        2.5f, Color.WHITE, fade);
            }
        }
        if (shield) {
            circle(ring, x, y, 29, CYAN, 0.74f);
            centered(SPARK, x - 17, y + 22);
        } else if (run.shieldCooldown > 0 && run.shieldCooldown > run.effect(Upgrade.AEGIS) - 0.3f) {
            float t = (run.effect(Upgrade.AEGIS) - run.shieldCooldown) / 0.3f;
            circle(ring, x, y, 29 + 20 * t, CYAN, 1 - t);
        }
    }

    private void landmark(TiledMapTileMapObject object, Battle battle) {
        TextureRegion region = object.getTextureRegion();
        float w = region.getRegionWidth() * object.getScaleX();
        float h = region.getRegionHeight() * object.getScaleY();
        float x = object.getX(), y = object.getY();
        boolean obscures = false;
        for (Fighter fighter : wizards) obscures |= covers(fighter.pos, x, y, w, h);
        for (int i = 0; !obscures && i < sorted.size(); i++) {
            obscures = covers(sorted.get(i).pos, x, y, w, h);
        }
        tint(battle.run.stage().light, obscures ? 0.25f : 1);
        batch.draw(region, object.getX(), object.getY(), object.getOriginX(), object.getOriginY(),
                region.getRegionWidth(), region.getRegionHeight(), object.getScaleX(), object.getScaleY(), object.getRotation());
        batch.setColor(Color.WHITE);
    }

    private boolean covers(Vector2 feet, float x, float y, float w, float h) {
        return feet.y >= y && feet.y < y + h && feet.x >= x && feet.x <= x + w;
    }

    private void enemy(Foe foe) {
        float x = foe.pos.x, y = foe.pos.y;
        if (foe.summon > 0) {
            circle(ring, foe.pos, foe.radius() + foe.summon * 12, RED, 0.95f);
        } else if (foe.enraged()) {
            for (int i = 0; i < 8; i++) {
                float t = (time * 1.7f + 0.37f * i) % 1;
                float side = (i % 2 == 0 ? -1 : 1) * (foe.radius() - i % 3 * 3);
                tint(RED, 1 - t);
                batch.draw(pixel, x + side, y + foe.kind.height * t, 3, 5);
            }
        }
        centered(SHADOW, x, y);
        if (foe.rootTime > 0) bindingRing(x, y, foe.radius(), foe.rootTime);
        if (foe.approach != null) y += foe.approach.height();
        if (foe.summon > 0) batch.setColor(1, 1, 1, Math.max(0, 1 - foe.summon));
        else if (foe.flash > 0) batch.setColor(1, 0.45f, 0.45f, 1);
        else if (foe.stun > 0) batch.setColor(0.55f, 0.85f, 1, 1);
        else if (foe.enraged() || foe.charge > 0) batch.setColor(1, 0.83f + 0.13f * MathUtils.sin(time * 10), 0.78f, 1);
        batch.draw(art.get(foe.kind, time), x - foe.kind.width / 2f, y - 3);
        batch.setColor(Color.WHITE);
    }

    private void markers(Foe foe, OrthographicCamera camera) {
        float x = foe.pos.x, y = foe.pos.y + foe.kind.height;
        if (foe.approach != null) y += foe.approach.height();
        float dx = x - camera.position.x, dy = foe.pos.y + foe.kind.height * 0.5f - camera.position.y;
        float halfW = camera.viewportWidth * camera.zoom * 0.5f - 18;
        float halfH = camera.viewportHeight * camera.zoom * 0.5f - 68;
        float ratio = Math.max(Math.abs(dx) / halfW, Math.abs(dy) / halfH);
        if (ratio > 1 && (Math.abs(dx) > halfW || Math.abs(dy) > halfH + foe.kind.height / 2f)) {
            float px = camera.position.x + dx / ratio, py = camera.position.y + dy / ratio;
            batch.setColor(INK);
            batch.draw(disc, px - 7, py - 7, 14, 14);
            batch.setColor(RED);
            batch.draw(disc, px - 4, py - 4, 8, 8);
        }
        if (foe.stun > 0) centered(SPARK, x, y + 9);
        if (foe.summon <= 0) {
            batch.setColor(INK);
            batch.draw(pixel, x - 13, y, 26, 5);
            batch.setColor(foe.castTime > 0 || foe.windup > 0 || (foe.attack < 0.55f && foe.kind != BRIAR) ? GOLD : RED);
            batch.draw(pixel, x - 12, y + 1, 24f * foe.health / foe.maxHealth, 3);
        }
        batch.setColor(Color.WHITE);
    }

    private void sign(Site site, OrthographicCamera camera, Vector2 visitor, String shortcut, boolean complete) {
        float roof = site.shop.signHeight;
        float x = Math.round(site.position.x);
        float y = Math.round(site.position.y + site.height * roof + 15);
        boolean near = visitor != null;
        int keyWidth = Math.max(20, shortcut.length() * 8 + 5);
        int checkWidth = complete ? 16 : 0;
        float width = (near ? 86 + keyWidth : 74) + checkWidth;
        Color edge = near ? MINT : GOLD;
        if (!near && (Math.abs(x - camera.position.x) > camera.viewportWidth * camera.zoom / 2 - width / 2
                || Math.abs(y - camera.position.y) > camera.viewportHeight * camera.zoom / 2 - 100)) return;
        if (near) {
            // Keep the key prompt visible when the building's roof is under the HUD.
            y = Math.max(y, visitor.y + (wizards.size() > 1 ? 60 + 35 * camera.zoom : 64));
            if (y > camera.position.y + camera.viewportHeight * camera.zoom / 2 - 112) y = visitor.y - 28;
        }
        float left = x - width / 2;
        batch.setColor(INK);
        batch.draw(pixel, left - 1, y - 13, width + 2, 26);
        batch.setColor(edge);
        batch.draw(pixel, left, y - 12, width, 24);
        batch.setColor(INK);
        batch.draw(pixel, left + 1, y - 11, width - 2, 22);
        if (near) {
            batch.setColor(MINT);
            batch.draw(pixel, left + 3, y - 9, keyWidth, 18);
            numbers.setColor(INK);
            numbers.draw(batch, shortcut, left + 3 + keyWidth / 2f, y + 6, 0, Align.center, false);
        }
        numbers.setColor(edge);
        float titleX = x + (near ? keyWidth / 2f + 2 : 0) - checkWidth / 2f;
        numbers.draw(batch, site.shop.title, titleX, y + 6, 0, Align.center, false);
        if (complete) centered(CHECK, left + width - 11, y);
        batch.setColor(Color.WHITE);
    }

    private void atmosphere(Stage stage, OrthographicCamera camera) {
        // Deterministic parallax particles leave the random sequence for combat untouched.
        Color hue;
        float drift;
        switch (stage.location) {
            case 2: hue = MINT; drift = -19; break;
            case 3: hue = THORNS; drift = 24; break;
            case 4: hue = ICE; drift = -38; break;
            case 5: hue = VIOLET; drift = 16; break;
            default: hue = GOLD; drift = 7;
        }
        float w = camera.viewportWidth * camera.zoom, h = camera.viewportHeight * camera.zoom;
        int count = stage.location == 4 ? 90 : 24;
        for (int i = 0; i < count; i++) {
            float phase = time * (1 + (i % 3) * 0.4f) + i * 19;
            float u = i * 0.618f + (14 * MathUtils.sin(phase) - camera.position.x * 0.7f) / w;
            float v = i * 0.273f + (time * drift - camera.position.y * 0.7f) / h;
            float x = camera.position.x + (u - MathUtils.floor(u) - 0.5f) * w;
            float y = camera.position.y + (v - MathUtils.floor(v) - 0.5f) * h;
            tint(hue, 0.42f + 0.29f * MathUtils.cos(phase));
            if (stage.location == 5 || (stage.location == 4 && i % 3 == 0)) {
                batch.draw(art.get(SPARK, time), x, y, 6, 6);
            } else {
                batch.draw(pixel, x, y, stage.location == 2 ? 4 : 2, 2);
            }
        }
        batch.setColor(Color.WHITE);
    }

    private void celebrate(Vector2 hero, float remaining) {
        float age = 2 - remaining;
        for (int i = 0; i < 28; i++) {
            float t = age - i % 4 * 0.13f;
            if (t <= 0 || t >= 1.5f) continue;
            float vx = MathUtils.sin(i * 2.4f) * 105;
            float vy = 104 + (i * 43) % 103;
            tint(i % 3 == 0 ? MINT : GOLD, Math.min(1, 1.5f - t));
            batch.draw(art.get(SPARK, time), hero.x + vx * t - 4, hero.y + 20 + t * (vy - 115 * t));
        }
        batch.setColor(Color.WHITE);
    }

    private void centered(Icon icon, float x, float y) {
        batch.setColor(Color.WHITE);
        batch.draw(art.get(icon, time), x - icon.width / 2f, y - icon.height / 2f);
    }

    private void stroke(float x, float y, float angle, float length, float width, Color color, float alpha) {
        tint(color, alpha);
        batch.draw(pixel, x, y - width / 2, 0, width / 2, length, width, 1, 1, angle);
    }

    private void tint(Color color, float alpha) {
        batch.setColor(color.r, color.g, color.b, alpha);
    }

    private void circle(TextureRegion region, Vector2 pos, float radius, Color color, float alpha) {
        circle(region, pos.x, pos.y, radius, color, alpha);
    }

    private void circle(TextureRegion region, float x, float y, float radius, Color color, float alpha) {
        tint(color, alpha);
        batch.draw(region, x - radius, y - radius, radius * 2, radius * 2);
        batch.setColor(Color.WHITE);
    }

    @Override
    public void dispose() {
        numbers.dispose();
        shapes.dispose();
    }
}
