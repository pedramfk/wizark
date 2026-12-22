package se.pedramfk.games.wizark;

import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import org.junit.Test;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import static org.junit.Assert.*;
import static se.pedramfk.games.wizark.Ability.*;
import static se.pedramfk.games.wizark.GroveArt.Icon.ARROW;
import static se.pedramfk.games.wizark.GroveArt.Icon.BRIAR;
import static se.pedramfk.games.wizark.Upgrade.*;

public class BastionTest {
    private Battle battle;
    private Fighter caster, partner;
    private Bastion kit;
    private RunState run;

    private void start(boolean duel) {
        CollisionMap map = new CollisionMap(new TiledMap(), 1024, 1024);
        run = new RunState();
        run.hero = Hero.BASTION;
        battle = new Battle(map, new GrovePaths(map), new GroveSound(), 400, 512,
                run, RunState.partner(), duel);
        caster = battle.fighters[0];
        kit = caster.bastion;
        partner = battle.fighters[1];
        partner.pos.set(700, 512);
        battle.countdown = 0;
        run.mode = RunState.Mode.PLAYING;
        run.remaining = 6;
        run.coins = 5000;
    }

    private Battle.Foe enemy(float dx, float dy) {
        Battle.Foe foe = new Battle.Foe(BRIAR, caster.pos.cpy().add(dx, dy), 500);
        foe.summon = 0;
        battle.foes.add(foe);
        return foe;
    }

    @Test public void ramSweepsBothSidesOnceAndExplodesOnceOnRelease() {
        start(false);
        Battle.Foe left = enemy(20, 12), right = enemy(50, -12);
        Battle.Foe nearby = enemy(73, 52), distant = enemy(170, 0), spawning = enemy(50, 0);
        spawning.summon = 1;
        partner.pos.set(450, 512);
        assertTrue(caster.cast(BOLT, Vector2.X));
        assertFalse(caster.cast(DASH, Vector2.X));
        caster.advanceSpells(0.2f);
        assertEquals(473, caster.pos.x, 0.01f);
        assertTrue(left.pos.y > 550 && right.pos.y < 474);
        assertEquals(486, left.health);
        assertEquals(486, right.health);
        assertEquals(0.4f, right.slowAmount, 0.001f);
        assertTrue(left.slowTime > 0);
        assertEquals(500, nearby.health);
        kit.finishRam();
        kit.finishRam();
        caster.advanceSpells(0.1f);
        assertFalse(caster.ramming());
        assertEquals(473, caster.pos.x, 0.01f);
        assertEquals(482, nearby.health);
        assertTrue(nearby.stun > 0);
        assertEquals(500, distant.health);
        assertEquals(500, spawning.health);
        assertEquals(100, partner.run.health);
        assertEquals(450, partner.pos.x, 0);
        assertTrue(battle.shots.isEmpty());
    }

    @Test public void ramCooldownOutlastsTheChargeAndStillBenefitsFromHaste() {
        start(false);
        assertTrue(caster.cast(BOLT, Vector2.X));
        assertEquals(1.6f, run.cooldown(BOLT), 0.001f);
        caster.advanceSpells(1);
        run.advance(1.4f);
        assertFalse(caster.cast(BOLT, Vector2.X));
        run.advance(0.21f);
        assertTrue(run.buy(HASTE));
        assertTrue(caster.cast(BOLT, Vector2.X));
        assertEquals(1.6f * 0.94f, run.cooldown(BOLT), 0.001f);
        assertEquals(0.32f, partner.run.duration(BOLT), 0.001f);
    }

    @Test public void healthBonusStacksWithHeartAndAppliesOnceAcrossCheckpoints() {
        start(false);
        assertEquals(130, run.maxHealth);
        assertTrue(run.buy(HEART));
        assertEquals(155, run.health);
        run.health -= 40;
        CollisionMap map = battle.collisions;
        RunState oldSave = RunState.partner();
        oldSave.hero = Hero.BASTION;
        oldSave.health = 60;
        new Battle(map, new GrovePaths(map), new GroveSound(), 400, 512, run, oldSave, false);
        assertEquals(155, run.maxHealth);
        assertEquals(115, run.health);
        assertEquals(130, oldSave.maxHealth);
        assertEquals(90, oldSave.health);
    }

    @Test public void upgradedRamEndsAtItsLimitAndCanReachAWiderRing() {
        start(false);
        assertEquals(170, kit.distance(), 0);
        assertTrue(run.buy(MOMENTUM));
        assertTrue(run.buy(AFTERSHOCK));
        Battle.Foe edge = enemy(215, 75);
        assertTrue(caster.cast(BOLT, Vector2.X));
        caster.advanceSpells(1);
        assertFalse(caster.ramming());
        assertEquals(615, caster.pos.x, 0.01f);
        assertTrue(edge.stun > 0);
    }

    @Test public void rootsBlockRamAndWallsStopItWithAnImpact() {
        start(false);
        run.rootTime = 1;
        assertFalse(caster.cast(BOLT, Vector2.X));
        run.rootTime = 0;
        battle.collisions.addWall(new Rectangle(475, 400, 20, 220));
        Battle.Foe near = enemy(55, 48), beyond = enemy(150, 0);
        assertTrue(caster.cast(BOLT, Vector2.X));
        caster.advanceSpells(1);
        assertFalse(caster.ramming());
        assertTrue(caster.pos.x < 475 && caster.pos.x > 430);
        assertTrue(near.stun > 0);
        assertEquals(500, beyond.health);
    }

    @Test public void rivalCanBeHitByBothPassAndFinishAndRecovers() {
        start(true);
        partner.pos.set(460, 512);
        assertTrue(caster.cast(BOLT, Vector2.X));
        caster.advanceSpells(0.2f);
        assertEquals(106, partner.run.health);
        assertTrue(partner.pos.y > 512);
        assertTrue(partner.run.speedMultiplier() < 1);
        kit.finishRam();
        assertEquals(92, partner.run.health);
        assertTrue(partner.run.stunTime > 0);
        partner.run.advance(2);
        assertEquals(0, partner.run.stunTime, 0);
        assertEquals(1, partner.run.speedMultiplier(), 0);
    }

    @Test public void armorReducesDamageAndTremorTradesDamageForSlow() {
        start(false);
        assertTrue(caster.hurt(25, null));
        assertEquals(110, run.health);
        Battle.Foe near = enemy(30, 0), far = enemy(250, 0);
        assertTrue(caster.cast(SLAM, Vector2.X));
        caster.advanceSpells(0.25f);
        assertEquals(477, near.health);
        assertEquals(0.45f, near.slowAmount, 0.001f);
        assertEquals(2, near.slowTime, 0);
        assertEquals(0, near.stun, 0);
        assertEquals(500, far.health);
        assertEquals(0, far.slowTime, 0);
    }

    private Tower build(Vector2 aim) {
        assertTrue(caster.cast(BEAM, aim));
        return battle.towers.get(battle.towers.size() - 1);
    }

    @Test public void placementSpendsOnlyOnValidReleaseAndFiresAtNearestEnemy() {
        start(false);
        Battle.Foe near = enemy(130, 0), far = enemy(230, 0);
        kit.input.set(Vector2.X);
        kit.steer(Vector2.X, 0.25f);
        assertEquals(505, kit.center.x, 0.01f);
        assertEquals(400, caster.pos.x, 0);
        assertEquals(100, run.mana, 0);
        Tower tower = build(Vector2.Y);
        assertFalse(kit.aiming);
        assertEquals(505, tower.pos.x, 0.01f);
        assertEquals(58, run.mana, 0);
        assertEquals(55, tower.health);
        assertEquals(487, near.health);
        assertEquals(500, far.health);
        tower.advance(0.5f);
        assertEquals(487, near.health);
        tower.advance(0.4f);
        assertEquals(474, near.health);
        run.advance(6);
        float mana = run.mana;
        kit.input.set(Vector2.X);
        kit.steer(Vector2.X, 0.25f);
        assertFalse(caster.cast(BEAM, Vector2.X));
        assertEquals(mana, run.mana, 0);
        assertEquals(0, run.cooldown(BEAM), 0);
        assertEquals(1, battle.towers.size());
    }

    @Test public void towersUpgradeReplaceOldestAndClearWithTheirOwner() {
        start(false);
        assertTrue(run.buy(MASONRY));
        assertTrue(run.buy(ARTILLERY));
        Tower first = build(Vector2.X);
        assertEquals(75, first.health);
        assertEquals(16, first.damage());
        first.hit(10);
        assertTrue(run.buy(MASONRY));
        first.advance(0.1f);
        assertEquals(95, first.maxHealth);
        assertEquals(85, first.health);
        run.advance(6);
        Tower second = build(Vector2.Y);
        run.advance(6);
        Tower third = build(new Vector2(-1, 0));
        assertFalse(battle.towers.contains(first));
        assertTrue(battle.towers.contains(second));
        assertTrue(battle.towers.contains(third));
        caster.resetSpells();
        assertTrue(battle.towers.isEmpty());
    }

    @Test public void hostileShotsCanDestroyATowerButAlliedShotsPassThrough() {
        start(false);
        Tower tower = build(Vector2.X);
        Vector2 origin = tower.pos.cpy().add(25, 0), velocity = new Vector2(-420, 0);
        battle.shots.add(new Battle.Shot(origin, velocity, 20, partner));
        battle.shots.add(new Battle.Shot(origin, velocity, 20, ARROW));
        battle.update(0.1f);
        assertEquals(35, tower.health);
        assertEquals(1, battle.shots.size());
        assertSame(partner, battle.shots.get(0).owner);
        battle.shots.add(new Battle.Shot(origin, velocity, 35, ARROW));
        battle.update(0.1f);
        assertEquals(0, tower.health);
        battle.update(0.02f);
        assertTrue(battle.towers.isEmpty());
    }

    @Test public void nearbyMeleeEnemiesApproachAndAttackTowers() {
        start(false);
        Tower tower = build(Vector2.X);
        Battle.Foe foe = enemy(60, 0);
        float distance = tower.pos.dst(foe.pos);
        battle.update(0.05f);
        assertTrue(tower.pos.dst(foe.pos) < distance);
        for (int i = 0; i < 10; i++) battle.update(0.05f);
        assertTrue(tower.health < tower.maxHealth);
        assertEquals(130, run.health);
    }

    @Test public void towerAimIsRangeLimitedAndCannotBuildInsideAWall() {
        start(false);
        kit.input.set(Vector2.X);
        kit.steer(Vector2.X, 2);
        assertEquals(kit.reach(), kit.center.dst(caster.pos), 0.01f);
        battle.collisions.addWall(new Rectangle(670, 505, 20, 20));
        assertFalse(kit.buildable());
        assertFalse(caster.cast(BEAM, Vector2.X));
        assertFalse(kit.aiming);
        assertEquals(100, run.mana, 0);
        assertEquals(0, run.cooldown(BEAM), 0);
        assertTrue(battle.towers.isEmpty());
    }

    @Test public void duelingTowerAttacksRivalAndBlocksTheirShots() {
        start(true);
        partner.pos.set(550, 512);
        Tower tower = build(Vector2.X);
        assertEquals(120 - tower.damage(), partner.run.health);
        battle.shots.add(new Battle.Shot(partner.pos, new Vector2(-420, 0), 18, partner));
        battle.update(0.4f);
        assertEquals(tower.maxHealth - 18, tower.health);
        assertEquals(130, run.health);
    }
}
