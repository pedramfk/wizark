package se.pedramfk.games.wizark;

import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Json;
import org.junit.Test;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import static org.junit.Assert.*;
import static se.pedramfk.games.wizark.Ability.*;
import static se.pedramfk.games.wizark.GroveArt.Icon.ARROW;
import static se.pedramfk.games.wizark.GroveArt.Icon.BRIAR;

public class TempestTest {
    private Battle battle;
    private Fighter caster, partner;

    private void start(boolean duel) {
        CollisionMap map = new CollisionMap(new TiledMap(), 1024, 1024);
        RunState first = new RunState();
        first.hero = Hero.TEMPEST;
        battle = new Battle(map, new GrovePaths(map), new GroveSound(), 400, 512,
                first, RunState.partner(), duel);
        caster = battle.fighters[0];
        partner = battle.fighters[1];
        partner.pos.set(550, 512);
        battle.countdown = 0;
        first.mode = RunState.Mode.PLAYING;
        first.remaining = 5;
    }

    private Battle.Foe enemy(float dx, float dy) {
        Battle.Foe foe = new Battle.Foe(BRIAR, caster.pos.cpy().add(dx, dy), 500);
        foe.summon = 0;
        battle.foes.add(foe);
        return foe;
    }

    private void ticks(int count) {
        for (int i = 0; i < count; i++) battle.update(0.02f);
    }

    @Test public void arcChainsOnlyOnceAndCannotHitATeammate() {
        start(false);
        Battle.Foe first = enemy(40, 0), second = enemy(40, 50), third = enemy(40, 90);
        enemy(40, 25).summon = 2;
        partner.pos.set(caster.pos).add(12, 0);
        assertTrue(caster.cast(BOLT, Vector2.X));
        assertEquals(93, caster.run.mana, 0.001f);
        ticks(4);
        assertEquals(483, first.health);
        assertEquals(494, second.health);
        assertEquals(500, third.health);
        assertEquals(100, partner.run.health);
        assertTrue(battle.shots.isEmpty());
    }

    @Test public void surgeHitsOnceAlongTheTraversedPathWithALongerCooldown() {
        start(false);
        Battle.Foe along = enemy(48, 0), beyond = enemy(155, 0), aside = enemy(50, 60);
        assertTrue(caster.cast(DASH, Vector2.X));
        assertEquals(2.4f, caster.run.cooldown(DASH), 0.001f);
        assertEquals(1.8f, partner.run.duration(DASH), 0.001f);
        caster.moveHero(490, 512, true, Vector2.X, false);
        for (int i = 0; i < 20; i++) caster.advanceSpells(0.03f);
        assertEquals(489, along.health);
        assertEquals(500, beyond.health);
        assertEquals(500, aside.health);
        assertFalse(caster.cast(DASH, Vector2.X));
    }

    @Test public void afterglowProtectsOnlyTheSurgeCaster() {
        start(false);
        caster.run.coins = 100;
        assertTrue(caster.run.buy(Upgrade.AFTERGLOW));
        assertTrue(caster.cast(DASH, Vector2.X));
        caster.moveHero(490, 512, true, Vector2.X, false);
        caster.moveHero(500, 512, false, Vector2.X, false);
        assertFalse(caster.hurt(10));
        assertTrue(partner.hurt(10));
        ticks(8);
        assertTrue(caster.hurt(10));
    }

    @Test public void novaClearsIncomingFireAndStunsInFrontButLeavesBackExposed() {
        start(false);
        Battle.Foe ahead = enemy(132, 0), behind = enemy(-55, 0);
        battle.shots.add(new Battle.Shot(ahead.pos, Vector2.X, 10, ARROW));
        battle.shots.add(new Battle.Shot(behind.pos, Vector2.X, 10, ARROW));
        assertTrue(caster.cast(SLAM, Vector2.X));
        caster.advanceSpells(0.23f);
        assertEquals(464, ahead.health);
        assertTrue(ahead.stun > 0);
        assertEquals(500, behind.health);
        assertEquals(1, battle.shots.size());
        assertEquals(behind.pos, battle.shots.get(0).pos);
        assertTrue(caster.slamRadius() < partner.slamRadius());
    }

    @Test public void threeStormPulsesMatchBeamDamageForEqualManaAgainstAStationaryTarget() {
        start(false);
        Battle.Foe target = enemy(180, 0);
        Battle.Foe outside = enemy(180, 130);
        assertTrue(caster.cast(BEAM, Vector2.X));
        caster.advanceSpells(0.29f);
        assertEquals(500, target.health);
        assertTrue(caster.tempest.warning > 0);
        for (int i = 0; i < 60; i++) caster.advanceSpells(0.02f);
        assertEquals(428, target.health);
        assertEquals(500, outside.health);
        assertFalse(caster.tempest.active());
        assertTrue(partner.cast(BEAM, Vector2.X));
        partner.advanceSpells(0.2f);
        assertEquals(356, target.health);
        assertEquals(caster.run.mana, partner.run.mana, 0);
        assertEquals(caster.run.duration(BEAM), partner.run.duration(BEAM), 0);
        assertEquals(100, partner.run.health);
    }

    @Test public void stormIsDodgeableAndCannotFollowTheOtherPlayer() {
        start(true);
        assertEquals(120, caster.run.health);
        assertEquals(120, partner.run.health);
        assertTrue(caster.cast(BEAM, Vector2.X));
        assertEquals(partner.pos, caster.tempest.center);
        ticks(17);
        assertEquals(90, partner.run.health);
        partner.pos.y += 125;
        ticks(45);
        assertEquals(90, partner.run.health);
        assertFalse(caster.tempest.active());
        assertEquals(120, caster.run.health);
    }

    @Test public void stormUsesSpireAndSentinelUpgradesAndClearsWhenDowned() {
        start(false);
        Battle.Foe target = enemy(110, 0);
        caster.run.coins = 500;
        caster.run.sigils = 1;
        assertTrue(caster.run.buy(Upgrade.CHANNEL));
        assertTrue(caster.run.buy(Upgrade.CONDUIT));
        assertTrue(caster.run.buy(Upgrade.FROST_BEAM));
        caster.moveHero(400, 512, false, Vector2.X, true);
        assertTrue(caster.cast(BEAM, Vector2.X));
        caster.advanceSpells(0.33f);
        assertEquals(470, target.health);
        assertEquals(0.2f, target.slowAmount, 0.001f);
        assertEquals(64, caster.run.mana, 0);
        assertEquals(0, caster.run.channelTime, 0);
        assertTrue(caster.hurt(999));
        caster.advanceSpells(0.4f);
        assertFalse(caster.tempest.active());
        assertEquals(470, target.health);
    }

    @Test public void eachPlayerKeepsTheirHeroAndLegacyRunsDefaultToWizard() {
        Json json = new Json();
        json.setTypeName(null);
        json.setUsePrototypes(false);
        assertSame(Hero.WIZARD, json.fromJson(RunState.class, "{wave:2}").hero);
        start(false);
        battle.treasure = new GroveTreasure(new TiledMap());
        String encoded = json.toJson(GroveSave.Checkpoint.capture(battle));
        GroveSave.Checkpoint loaded = json.fromJson(GroveSave.Checkpoint.class, encoded);
        assertSame(Hero.TEMPEST, loaded.run.hero);
        assertSame(Hero.WIZARD, loaded.partner.hero);
        assertEquals("Storm", BEAM.title(loaded.run));
        assertEquals("Beam", BEAM.title(loaded.partner));
    }
}
