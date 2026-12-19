package se.pedramfk.games.wizark;

import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.math.Vector2;
import org.junit.Test;
import se.pedramfk.games.wizark.Battle.Foe;
import se.pedramfk.games.wizark.GroveArt.Icon;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import java.util.Arrays;

import static org.junit.Assert.*;
import static se.pedramfk.games.wizark.GroveArt.Icon.*;

public class EnemyAttacksTest {
    private final CollisionMap map = new CollisionMap(new TiledMap(), 1024, 1024);
    private final Battle battle = new Battle(map, new GrovePaths(map), new GroveSound(), 512, 512);
    private final Fighter hero = battle.fighters[0];

    private Foe foe(Icon kind, int distance) {
        Foe enemy = new Foe(kind, hero.pos.cpy().add(distance, 0), 100);
        enemy.attack = enemy.summon = 0;
        battle.foes.add(enemy);
        return enemy;
    }

    private void ticks(int frames) {
        for (int i = 0; i < frames; i++) battle.update(0.05f);
    }

    @Test public void staggeredIntroductionsAndTougherVaultWaves() {
        Icon[] introduced = {CINDERBUG, HAWKEYE, MENDER, RIMEHORN};
        int[] waves = {6, 9, 12, 16};
        for (int i = 0; i < waves.length; i++) {
            for (battle.run.wave = 1; battle.run.wave < waves[i]; battle.run.wave++) {
                assertFalse(Arrays.asList(battle.run.pack()).contains(introduced[i]));
            }
            assertNotNull(battle.run.stage().packHint());
            assertTrue(Arrays.asList(battle.run.pack()).contains(introduced[i]));
        }
        for (int wave = 31; wave <= 40; wave++) {
            battle.run.wave = wave;
            battle.run.level = 1;
            Icon[] grove = battle.run.pack();
            battle.run.level = 2;
            Icon[] vault = battle.run.pack();
            assertEquals(grove.length, vault.length);
            assertFalse(Arrays.equals(grove, vault));
        }
    }

    @Test public void cinderbugLeavesOneDelayedBlastWhereItFalls() {
        Foe bug = foe(CINDERBUG, 44);
        foe(BRIAR, 240);
        battle.hit(hero, bug, 100);
        battle.hit(hero, bug, 100);
        assertEquals(1, battle.attacks.zones.size());
        assertEquals(bug.pos, battle.attacks.zones.get(0).center);
        ticks(18);
        assertEquals(100, hero.run.health);
        ticks(3);
        assertEquals(76, hero.run.health);
        ticks(7);
        assertTrue(battle.attacks.zones.isEmpty());
    }

    @Test public void hawkeyeArrowFollowsTheWarningEvenWhenHitAndSidestepped() {
        Foe archer = foe(HAWKEYE, 200);
        Vector2 start = archer.pos.cpy();
        ticks(1);
        assertTrue(archer.castTime > 0);
        hero.pos.add(0, 60);
        battle.hit(hero, archer, 20);
        ticks(14);
        assertEquals(start, archer.pos);
        assertTrue(battle.shots.isEmpty());
        ticks(2);
        assertEquals(1, battle.shots.size());
        Battle.Shot shot = battle.shots.get(0);
        assertEquals(ARROW, shot.icon);
        assertTrue(shot.velocity.x < 0);
        assertEquals(0, shot.velocity.y, 0.001f);
        ticks(22);
        assertTrue(battle.shots.isEmpty());
        assertEquals(100, hero.run.health);
    }

    @Test public void hawkeyeArrowCannotTravelPastTheMarkedRangeOnItsLastFrame() {
        Foe archer = foe(HAWKEYE, 200);
        ticks(1);
        hero.pos.x = archer.pos.x - EnemyAttacks.ARROW_RANGE - 14;
        ticks(37);
        assertTrue(battle.shots.isEmpty());
        assertEquals(100, hero.run.health);
    }

    @Test public void menderTethersTheMostWoundedAllyInRangeAndCapsHealing() {
        Foe mender = foe(MENDER, 160);
        Foe near = foe(BRIAR, 110);
        Foe far = foe(BRIAR, 360);
        near.stun = far.stun = 5;
        near.health = 90;
        far.health = mender.health = 10;
        ticks(1);
        assertSame(near, mender.patient);
        ticks(15);
        assertEquals(90, near.health);
        ticks(4);
        assertEquals(100, near.health);
        assertEquals(10, far.health);
        assertNull(mender.patient);
    }

    @Test public void menderCannotRestoreTheDeadAndStunsBreakTheLink() {
        Foe mender = foe(MENDER, 160);
        Foe ally = foe(BRIAR, 110);
        ally.stun = 5;
        ally.health = 30;
        ticks(1);
        assertSame(ally, mender.patient);
        mender.stun = 0.5f;
        ticks(21);
        assertEquals(30, ally.health);
        assertNull(mender.patient);
        mender.attack = 0;
        ticks(1);
        assertSame(ally, mender.patient);
        battle.hit(hero, ally, 60);
        ticks(21);
        assertEquals(0, ally.health);
        assertNull(mender.patient);
    }

    @Test public void slamBreaksRimehornGuardAndCancelsPulse() {
        Foe shell = foe(RIMEHORN, 85);
        ticks(1);
        assertTrue(shell.braced());
        battle.hit(hero, shell, 20);
        assertEquals(93, shell.health);
        assertTrue(hero.cast(RunState.Ability.SLAM, Vector2.X));
        ticks(6);
        assertFalse(shell.braced());
        assertEquals(57, shell.health);
        ticks(19);
        assertTrue(battle.attacks.pulses.isEmpty());
    }

    @Test public void intactGuardEmitsOneShortRangePulse() {
        Foe shell = foe(RIMEHORN, 125);
        ticks(20);
        assertTrue(shell.braced());
        assertTrue(battle.attacks.pulses.isEmpty());
        ticks(3);
        assertFalse(shell.braced());
        assertEquals(1, battle.attacks.pulses.size());
        assertEquals(100, hero.run.health);
        ticks(14);
        assertEquals(83, hero.run.health);
        ticks(12);
        assertTrue(battle.attacks.pulses.isEmpty());
    }
}
