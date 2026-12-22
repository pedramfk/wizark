package se.pedramfk.games.wizark;

import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.math.Vector2;
import org.junit.Test;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import static org.junit.Assert.*;
import static se.pedramfk.games.wizark.Ability.*;
import static se.pedramfk.games.wizark.Upgrade.*;

public class HeroCombatTest {
    private Battle battle;
    private Fighter caster, partner;

    private void start(Hero hero, boolean versus) {
        CollisionMap walls = new CollisionMap(new TiledMap(), 1024, 1024);
        RunState first = new RunState(), second = RunState.partner();
        first.hero = second.hero = hero;
        first.coins = 4000;
        first.sigils = 5;
        battle = new Battle(walls, new GrovePaths(walls), new GroveSound(), 380, 512, first, second, versus);
        caster = battle.fighters[0];
        partner = battle.fighters[1];
        partner.pos.set(620, 512);
        battle.countdown = 0;
        first.remaining = 5;
        first.mode = RunState.Mode.PLAYING;
    }

    private Battle.Foe target(float dx, float dy) {
        Battle.Foe foe = new Battle.Foe(GroveArt.Icon.BRIAR, caster.pos.cpy().add(dx, dy), 500);
        foe.summon = 0;
        battle.foes.add(foe);
        return foe;
    }

    @Test public void sparkHitsAndStokeChargeOnlyTheirOwnerAndBlazeSpendsHeatInAnAimedCone() {
        start(Hero.PYRE, true);
        assertTrue(caster.cast(BOLT, Vector2.X));
        assertEquals(0, caster.pyre.heat);
        battle.update(0.6f);
        assertEquals(1, caster.pyre.heat);
        assertEquals(0, partner.pyre.heat);
        assertTrue(caster.cast(DASH, Vector2.X));
        assertEquals(2, caster.pyre.heat);
        battle.update(0.4f);
        partner.pos.set(caster.pos).add(230, 92);
        int hp = partner.run.health;
        assertTrue(caster.cast(BEAM, Vector2.X));
        caster.advanceSpells(0.2f);
        assertEquals(0, caster.pyre.heat);
        assertEquals(24, caster.pyre.halfAngle, 0);
        assertTrue(partner.run.health < hp);
        assertFalse(caster.pyre.inCone(caster.pos.cpy().add(-100, 0), 11));
        assertFalse(caster.pyre.inCone(caster.pos.cpy().add(200, 150), 11));
        assertFalse(caster.pyre.inCone(caster.pos.cpy().add(350, 0), 11));
    }

    @Test public void forgeBurnsOnlyInsideTheCircleAndCoalsAddsAPulse() {
        start(Hero.PYRE, false);
        assertTrue(caster.run.buy(COALS));
        assertTrue(caster.run.buy(FUEL));
        for (int i = 0; i < 10; i++) caster.pyre.stoke();
        assertEquals(4, caster.pyre.heat);
        Battle.Foe foe = target(30, 0), outside = target(200, 0);
        partner.pos.set(foe.pos);
        assertTrue(caster.cast(SLAM, Vector2.X));
        caster.advanceSpells(0.22f);
        assertEquals(3, caster.pyre.burns);
        int hp = foe.health;
        caster.advanceSpells(1.7f);
        assertEquals(hp - 30, foe.health);
        assertEquals(0, caster.pyre.burns);
        assertEquals(500, outside.health);
        assertEquals(100, partner.run.health);
        caster.resetSpells();
        assertEquals(0, caster.pyre.heat);
    }

    @Test public void vineRootsOnlyHitsAndRemoteBloomHealsOnce() {
        start(Hero.DRUID, true);
        caster.run.health = 60;
        assertTrue(caster.run.buy(HARVEST));
        assertTrue(caster.run.buy(TANGLE));
        assertTrue(caster.cast(BEAM, Vector2.X));
        caster.advanceSpells(0.2f);
        assertEquals(0.7f, partner.run.rootTime, 0.001f);
        assertFalse(partner.cast(DASH, Vector2.X));
        assertEquals(1, caster.druid.seeds.size());
        assertTrue(partner.druid.seeds.isEmpty());
        battle.update(0.35f);
        int hp = partner.run.health;
        caster.druid.plant(partner.pos.cpy().add(50, 0));
        assertTrue(caster.cast(SLAM, Vector2.X));
        caster.advanceSpells(0.23f);
        assertEquals(hp - 25, partner.run.health);
        assertEquals(66, caster.run.health);
        assertTrue(caster.druid.seeds.isEmpty());
        assertEquals(2, caster.druid.bursts.size());
        caster.advanceSpells(0.5f);
        assertTrue(caster.druid.bursts.isEmpty());

        start(Hero.DRUID, true);
        partner.dodging = true;
        assertTrue(caster.cast(BEAM, Vector2.X));
        caster.advanceSpells(0.2f);
        assertEquals(0, partner.run.rootTime, 0);
        assertTrue(caster.druid.seeds.isEmpty());
    }

    @Test public void thornAndSowPlantCappedTemporarySeedsAndOnlyLiveEnemiesCanTriggerHealing() {
        start(Hero.DRUID, false);
        Battle.Foe foe = target(100, 0);
        assertTrue(caster.cast(BOLT, Vector2.X));
        battle.update(0.25f);
        assertEquals(1, caster.druid.seeds.size());
        assertTrue(caster.cast(DASH, Vector2.X));
        assertEquals(2, caster.druid.seeds.size());
        caster.druid.plant(caster.pos.cpy().add(200, 0));
        caster.druid.plant(caster.pos.cpy().add(300, 0));
        assertEquals(3, caster.druid.seeds.size());
        caster.run.health = 50;
        foe.health = 0;
        assertTrue(caster.cast(SLAM, Vector2.X));
        caster.advanceSpells(0.25f);
        assertEquals(50, caster.run.health);
        assertEquals(100, partner.run.health);
        caster.druid.plant(caster.pos);
        caster.advanceSpells(7.1f);
        assertTrue(caster.druid.seeds.isEmpty());
    }

    @Test public void newMasteriesDoNotActivateSunrayAndVineRespectsBossResistance() {
        for (Hero hero : new Hero[]{Hero.PYRE, Hero.DRUID}) {
            start(hero, false);
            assertTrue(caster.run.buy(CHANNEL));
            assertTrue(caster.run.buy(PRISM));
            Battle.Foe normal = target(140, 0);
            Battle.Foe boss = new Battle.Foe(GroveArt.Icon.BRIAR, caster.pos.cpy().add(190, 0), 500, true);
            boss.summon = 0;
            battle.foes.add(boss);
            caster.moveHero(caster.pos.x, caster.pos.y, false, Vector2.X, true);
            assertTrue(caster.cast(BEAM, Vector2.X));
            caster.advanceSpells(0.2f);
            assertFalse(caster.sunrayBeam);
            assertEquals(0, caster.run.channelTime, 0);
            assertEquals(hero == Hero.PYRE ? 432 : 416, normal.health);
            if (hero == Hero.DRUID) {
                assertEquals(1.2f, normal.rootTime, 0);
                assertEquals(0.6f, boss.rootTime, 0);
            }
        }
    }
}
