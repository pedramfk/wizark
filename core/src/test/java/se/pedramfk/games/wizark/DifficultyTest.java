package se.pedramfk.games.wizark;

import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Json;
import org.junit.Test;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import static org.junit.Assert.*;
import static se.pedramfk.games.wizark.GroveArt.Icon.*;

public class DifficultyTest {
    private Battle campaign(Difficulty difficulty, boolean coop) {
        CollisionMap map = new CollisionMap(new TiledMap(), 1024, 1024);
        RunState run = new RunState();
        run.difficulty = difficulty;
        return new Battle(map, new GrovePaths(map), new GroveSound(), 512, 512,
                run, coop ? RunState.partner() : null, false);
    }

    @Test public void existingSavesDefaultToNormalAndSelectionWraps() {
        RunState old = new Json().fromJson(RunState.class, "{wave:9}");
        old.restoreProgress();
        assertSame(Difficulty.NORMAL, old.difficulty);
        assertSame(Difficulty.HARD, Difficulty.EASY.step(-1));
        assertSame(Difficulty.EASY, Difficulty.HARD.step(1));
    }

    @Test public void difficultyAppliesToPacksBossesAndSummonsAfterCoopScaling() {
        for (Difficulty difficulty : Difficulty.ALL) {
            for (boolean coop : new boolean[]{false, true}) {
                Battle battle = campaign(difficulty, coop);
                battle.startWave();
                for (Fighter fighter : battle.fighters) assertSame(difficulty, fighter.run.difficulty);
                assertEquals(difficulty.health(coop ? 42 : 29), battle.foes.get(0).health);
                // Clear the first pack as each group appears.
                for (int i = 0; i < 100 && battle.run.bossMax == 0; i++) {
                    for (Battle.Foe foe : battle.foes) {
                        foe.summon = 0;
                        battle.hit(battle.fighters[0], foe, foe.maxHealth);
                    }
                    battle.update(0.05f);
                }
                assertEquals(difficulty.health(coop ? 347 : 210), battle.run.bossMax);
                assertEquals(battle.run.bossMax, battle.foes.get(0).health);
                battle.summonMinion(battle.fighters[0], BRIAR);
                assertEquals(difficulty.health(27), battle.foes.get(1).health);
            }
        }
    }

    @Test public void hostileProjectilesScaleBeforeArmorWhileBarrelsKeepTheirDamage() {
        for (Difficulty difficulty : Difficulty.ALL) {
            Battle battle = campaign(difficulty, true);
            Fighter target = battle.fighters[1];
            target.pos.add(140, 0);
            target.run.coins = 50;
            assertTrue(target.run.buy(Upgrade.ARMOR));
            battle.shots.add(new Battle.Shot(target.pos, Vector2.X, 20, ARROW));
            battle.update(0.05f);
            int hit = difficulty == Difficulty.EASY ? 15 : difficulty == Difficulty.NORMAL ? 20 : 25;
            assertEquals(100 - hit + 1, target.run.health);
            target.run.invulnerable = 0;
            int before = target.run.health;
            assertTrue(target.hurt(16, battle.fighters[0]));
            assertEquals(before - 15, target.run.health);
        }
    }

    @Test public void ordinaryPursuitSpeedsChangeButTutorialTargetsStayTheSame() {
        float previous = 0;
        for (Difficulty difficulty : Difficulty.ALL) {
            Battle battle = campaign(difficulty, false);
            Battle.Foe foe = new Battle.Foe(BRIAR, new Vector2(640, 512), 30);
            foe.summon = 0;
            battle.foes.add(foe);
            battle.update(0.05f);
            float distance = foe.pos.dst(640, 512);
            assertTrue(distance > previous);
            previous = distance;
            Battle practice = campaign(difficulty, false);
            practice.startTutorial();
            assertEquals(27, practice.foes.get(0).maxHealth);
        }
    }
}
