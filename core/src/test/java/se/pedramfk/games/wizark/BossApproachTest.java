package se.pedramfk.games.wizark;

import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import org.junit.Test;
import se.pedramfk.games.wizark.Battle.Foe;
import se.pedramfk.games.wizark.GroveArt.Icon;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;
import static se.pedramfk.games.wizark.GroveArt.Icon.*;

public class BossApproachTest {
    private Battle battle;
    private Fighter player;

    private Foe boss(Icon kind) {
        CollisionMap map = new CollisionMap(new TiledMap(), 1024, 1024);
        battle = new Battle(map, new GrovePaths(map), new GroveSound(), 680, 512);
        player = battle.fighters[0];
        Foe boss = new Foe(kind, new Vector2(260, 512), 500, true);
        boss.attack = boss.summon = 0;
        battle.foes.add(boss);
        return boss;
    }

    private void ticks(int count) {
        for (int i = 0; i < count; i++) battle.update(0.02f);
    }

    @Test public void everyNonBlinkingBossWarnsThenClosesAlongItsOwnCommittedRoute() {
        Set<Icon> seen = EnumSet.noneOf(Icon.class);
        Set<Vector2> routes = new HashSet<>();
        for (Stage stage : Stage.values()) {
            if (stage.boss == HEXFOX || !seen.add(stage.boss)) continue;
            Foe foe = boss(stage.boss);
            Vector2 start = foe.pos.cpy();
            ticks(20);
            BossApproach move = foe.approach;
            assertTrue(stage.bossName, move.active && move.windup > 0);
            assertEquals(start, foe.pos);
            assertEquals(100, player.run.health);
            assertTrue(stage.bossName, routes.add(move.path[BossApproach.STEPS / 4].cpy()));
            Vector2 mark = move.path[BossApproach.STEPS].cpy();
            assertTrue(stage.bossName, mark.dst(player.pos) <= 100);
            player.pos.y += 300;
            for (int i = 0; i < 150 && move.active; i++) {
                Vector2 before = foe.pos.cpy();
                ticks(1);
                assertTrue(stage.bossName, before.dst(foe.pos) < 30);
            }
            assertFalse(stage.bossName, move.active);
            assertTrue(stage.bossName, foe.pos.epsilonEquals(mark, 0.01f));
            assertEquals(stage.bossName, 100, player.run.health);
            ticks(30);
            assertFalse(stage.bossName, move.active);
        }
        assertEquals(12, seen.size());
    }

    @Test public void aStationaryPlayerAtBeamRangeIsThreatenedByEveryBoss() {
        Set<Icon> seen = EnumSet.noneOf(Icon.class);
        for (Stage stage : Stage.values()) {
            if (stage.boss == HEXFOX || !seen.add(stage.boss)) continue;
            Foe foe = boss(stage.boss);
            player.pos.set(850, 512);
            float nearest = Float.MAX_VALUE;
            for (int i = 0; i < 350 && player.run.health == 100; i++) {
                ticks(1);
                nearest = Math.min(nearest, foe.pos.dst(player.pos));
            }
            assertTrue(stage.bossName, nearest < 216);
            assertTrue(stage.bossName, player.run.health < 100);
        }
    }

    @Test public void coOpApproachLocksOntoTheNearestLivingPlayer() {
        CollisionMap map = new CollisionMap(new TiledMap(), 1024, 1024);
        battle = new Battle(map, new GrovePaths(map), new GroveSound(), 740, 512,
                new RunState(), RunState.partner(), false);
        Fighter partner = battle.fighters[1];
        partner.pos.set(320, 820);
        Foe boss = new Foe(WARDEN, new Vector2(320, 512), 500, true);
        boss.summon = 0;
        battle.foes.add(boss);
        ticks(1);
        Vector2 mark = boss.approach.path[BossApproach.STEPS];
        assertTrue(mark.epsilonEquals(partner.pos, 0.01f));
        Vector2 original = mark.cpy();
        partner.hurt(999);
        ticks(30);
        assertEquals(original, mark);
        assertTrue(boss.approach.active);
    }

    @Test public void rageShortensTheWarningAndHailSlowsTravel() {
        Foe normal = boss(STORM_OWL);
        ticks(1);
        float warning = normal.approach.windup;
        ticks(50);
        float progress = normal.approach.progress;
        Foe slowed = boss(STORM_OWL);
        slowed.applySlow(0.25f, 2);
        ticks(51);
        assertTrue(slowed.approach.progress > 0 && slowed.approach.progress < progress);
        Foe angry = boss(STORM_OWL);
        angry.health = angry.maxHealth / 2;
        ticks(1);
        assertTrue(angry.approach.windup >= 0.5f && angry.approach.windup < warning);
    }

    @Test public void closeTargetsHexfoxAndOrdinaryEnemiesKeepTheirExistingAttacks() {
        Foe fox = boss(HEXFOX);
        assertNull(fox.approach);
        fox.pos.set(450, 512);
        ticks(1);
        assertEquals(155, fox.pos.dst(player.pos), 0.01f);
        Foe owl = boss(STORM_OWL);
        owl.pos.set(490, 512);
        ticks(1);
        assertFalse(owl.approach.active);
        assertEquals(9, battle.shots.size());
        assertNull(new Foe(RAM, new Vector2(), 10).approach);
    }

    @Test public void rootAndStunInterruptMovementAndPreventAnInstantRestart() {
        for (boolean root : new boolean[]{true, false}) {
            Foe foe = boss(WARDEN);
            ticks(60);
            assertTrue(foe.approach.height() > 0);
            Vector2 stop = foe.pos.cpy();
            if (root) foe.rootTime = 0.5f;
            else foe.stun = 0.5f;
            ticks(15);
            assertFalse(foe.approach.active);
            assertEquals(0, foe.approach.height(), 0);
            assertEquals(stop, foe.pos);
            ticks(25);
            assertFalse(foe.approach.active);
        }
    }

    @Test public void routeGoesAroundTerrainAndStopsForANewWall() {
        for (boolean newWall : new boolean[]{false, true}) {
            Foe foe = boss(SUN_SCORPION);
            Rectangle wall = new Rectangle(380, 472, 24, 80);
            if (!newWall) battle.collisions.addWall(wall);
            ticks(1);
            assertTrue(foe.approach.active);
            if (newWall) battle.collisions.addWall(wall);
            for (int i = 0; i < 150 && foe.approach.active; i++) {
                ticks(1);
                assertTrue(battle.collisions.walkable(foe.pos.x, foe.pos.y));
            }
            assertFalse(foe.approach.active);
            if (newWall) assertTrue(foe.pos.x < wall.x);
            else assertTrue(foe.pos.x > wall.x + wall.width);
        }
    }
}
