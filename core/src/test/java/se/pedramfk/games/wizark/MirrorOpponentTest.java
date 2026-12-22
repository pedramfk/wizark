package se.pedramfk.games.wizark;

import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.math.Vector2;
import org.junit.Test;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import static org.junit.Assert.*;
import static se.pedramfk.games.wizark.Ability.*;

public class MirrorOpponentTest {
    private Battle duel(Hero hero) {
        CollisionMap walls = new CollisionMap(new TiledMap(), 1024, 1024);
        DuelSeries series = new DuelSeries(hero, hero);
        Battle battle = new Battle(walls, new GrovePaths(walls), new GroveSound(), 380, 512,
                series.build(0), series.build(1), true);
        battle.series = series;
        battle.mirror = new MirrorOpponent();
        battle.fighters[1].pos.set(650, 512);
        return battle;
    }

    @Test public void bothHeroesWaitForTheCountdownAndCanWinUsingNormalCasts() {
        for (Hero hero : Hero.values()) {
            Battle battle = duel(hero);
            MirrorOpponent cpu = battle.mirror;
            Fighter copy = battle.fighters[1];
            cpu.update(battle, false);
            assertNull(cpu.spell);
            assertTrue(cpu.move.isZero());
            battle.update(2);
            boolean usedBeam = false;
            for (int i = 0; i < 400 && battle.run.mode == RunState.Mode.PLAYING; i++) {
                cpu.update(battle, false);
                copy.moveHero(copy.pos.x, copy.pos.y, false, cpu.aim, cpu.holdBeam);
                if (cpu.spell != null) {
                    assertTrue(copy.cast(cpu.spell, cpu.aim));
                    if (cpu.spell == BEAM) usedBeam = true;
                }
                battle.update(0.05f);
            }
            assertTrue(usedBeam);
            assertFalse(cpu.move.isZero());
            assertFalse(battle.fighters[0].alive());
            assertTrue(copy.alive());
            assertEquals(RunState.Mode.WON, battle.run.mode);
            assertTrue(battle.foes.isEmpty());
        }
    }

    @Test public void mirrorGivesAnOpeningBeforeAttackingAndSpacesOutItsShots() {
        for (Difficulty difficulty : Difficulty.ALL) {
            Battle battle = duel(Hero.WIZARD);
            battle.update(2);
            RunState copy = battle.fighters[1].run;
            copy.difficulty = difficulty;
            float previous = 0;
            float opening = difficulty == Difficulty.EASY ? 6.6f : difficulty == Difficulty.HARD ? 4.2f : 5.2f;
            float interval = difficulty == Difficulty.EASY ? 2.25f : difficulty == Difficulty.HARD ? 1.13f : 1.76f;
            int strikes = 0;
            for (int frame = 0; frame < opening * 60; frame++) {
                copy.time = frame / 60f;
                battle.mirror.update(battle, false);
                if (battle.mirror.spell == null) continue;
                assertEquals(BOLT, battle.mirror.spell);
                assertTrue(copy.time >= 1.65f);
                assertTrue(battle.mirror.move.len() < 0.2f);
                if (strikes++ > 0) assertTrue(copy.time - previous >= interval - 0.001f);
                previous = copy.time;
            }
            assertTrue(strikes >= 2);
        }
    }

    @Test public void onlyHardLeadsAMovingPlayer() {
        for (Difficulty difficulty : Difficulty.ALL) {
            Battle battle = duel(Hero.TEMPEST);
            battle.update(2);
            Fighter copy = battle.fighters[1], player = battle.fighters[0];
            copy.run.difficulty = difficulty;
            copy.run.time = 0.1f;
            battle.mirror.update(battle, false);
            player.pos.y += 60;
            copy.run.time = 0.8f;
            battle.mirror.update(battle, false);
            float direct = player.pos.cpy().sub(copy.pos).nor().y;
            if (difficulty == Difficulty.HARD) assertTrue(battle.mirror.aim.y > direct);
            else assertTrue(battle.mirror.aim.y < direct);
        }
    }

    @Test public void normalMirrorLeavesAnOpeningAfterDodging() {
        Battle battle = duel(Hero.WIZARD);
        battle.update(2);
        Fighter copy = battle.fighters[1];
        battle.shots.add(new Battle.Shot(new Vector2(570, 512), new Vector2(420, 0), 18, battle.fighters[0]));
        copy.run.time = 2;
        battle.mirror.update(battle, false);
        assertEquals(DASH, battle.mirror.spell);
        copy.run.time = 2.9f;
        battle.mirror.update(battle, false);
        assertNull(battle.mirror.spell);
        copy.run.time = 3.6f;
        battle.mirror.update(battle, false);
        assertEquals(BOLT, battle.mirror.spell);
        assertFalse(battle.mirror.jump);
        copy.run.time = 4.3f;
        battle.mirror.update(battle, false);
        assertEquals(DASH, battle.mirror.spell);
    }

    @Test public void incomingFirePromptsADodgeAndLowHealthPromptsAPotion() {
        Battle battle = duel(Hero.WIZARD);
        battle.update(2);
        Fighter copy = battle.fighters[1];
        copy.run.health = 40;
        battle.shots.add(new Battle.Shot(new Vector2(570, 512), new Vector2(420, 0), 18, battle.fighters[0]));
        battle.mirror.update(battle, false);
        assertTrue(battle.mirror.heal);
        assertEquals(DASH, battle.mirror.spell);
        assertTrue(Math.abs(battle.mirror.move.y) > 0.8f);
        assertTrue(copy.run.drink(true));
        assertTrue(copy.cast(DASH, battle.mirror.aim));
        battle.update(0.5f);
        battle.shots.add(new Battle.Shot(new Vector2(570, 512), new Vector2(420, 0), 18, battle.fighters[0]));
        battle.mirror.update(battle, false);
        assertNull(battle.mirror.spell);
        assertFalse(battle.mirror.jump);
        assertFalse(battle.mirror.heal);
    }
}
