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
        Battle battle = new Battle(walls, new GrovePaths(walls), new GroveSound(), 380, 512,
                RunState.mirrorBuild(hero, null), RunState.mirrorBuild(hero, null), true);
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
            for (int frame = 0; frame < 3.2f * 60; frame++) {
                copy.time = frame / 60f;
                battle.mirror.update(battle, false);
                if (battle.mirror.spell == null) continue;
                assertEquals(BOLT, battle.mirror.spell);
                assertTrue(copy.time >= 1.1f);
                assertTrue(copy.time - previous >= (difficulty == Difficulty.HARD ? 0.8f : 1.2f));
                previous = copy.time;
            }
            assertTrue(previous > 0);
        }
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
