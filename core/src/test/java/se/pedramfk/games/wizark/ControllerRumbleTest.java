package se.pedramfk.games.wizark;

import com.badlogic.gdx.controllers.Controller;
import com.badlogic.gdx.controllers.ControllerMapping;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import org.junit.Test;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import java.lang.reflect.Proxy;

import static org.junit.Assert.*;
import static se.pedramfk.games.wizark.RunState.Ability.BEAM;
import static se.pedramfk.games.wizark.RunState.Ability.SLAM;

public class ControllerRumbleTest {
    private static final ControllerMapping MAPPING = new ControllerMapping(
            0, 1, 2, 3, 0, 1, 2, 3, 4, 6, 9, -1, 10, -1, 7, 8, 11, 12, 13, 14) {};

    private static final class Motor {
        int starts, cancels, duration;
        float intensity;
        final Controller controller;

        Motor(boolean supported) {
            controller = (Controller) Proxy.newProxyInstance(Controller.class.getClassLoader(),
                    new Class<?>[]{Controller.class}, (proxy, method, args) -> {
                switch (method.getName()) {
                    case "getName": return "Nintendo Switch Pro Controller";
                    case "getMapping": return MAPPING;
                    case "getAxisCount": return 6;
                    case "getAxis": return 0f;
                    case "getButton": return false;
                    case "canVibrate": return supported;
                    case "startVibration":
                        assertTrue(supported);
                        starts++;
                        duration = (Integer) args[0];
                        intensity = (Float) args[1];
                        return null;
                    case "cancelVibration":
                        assertTrue(supported);
                        cancels++;
                        intensity = 0;
                        return null;
                    default: throw new AssertionError(method);
                }
            });
        }
    }

    private final Motor p1 = new Motor(true), p2 = new Motor(true);
    private final LocalControls controls = new LocalControls();
    private final CollisionMap map = new CollisionMap(new TiledMap(), 1024, 1024);

    private Battle start(boolean versus) {
        controls.read(Array.with(p1.controller, p2.controller), true, false, 0);
        Battle battle = new Battle(map, new GrovePaths(map), new GroveSound(), 300, 300,
                new RunState(), RunState.partner(), versus);
        battle.run.mode = RunState.Mode.PLAYING;
        battle.countdown = 0;
        battle.fighters[1].pos.set(500, 300);
        return battle;
    }

    @Test public void heavyDamageIncreasesRumbleForTheVictimAndGivesTheAttackerLighterFeedback() {
        Battle battle = start(true);
        Fighter one = battle.fighters[0], two = battle.fighters[1];
        assertTrue(one.hurt(6));
        controls.updateRumble(battle, 0);
        float light = p1.intensity;
        int lightDuration = p1.duration;
        assertTrue(light > 0);
        assertEquals(0, p2.starts);

        one.run.invulnerable = 0;
        battle.shots.add(new Battle.Shot(two.pos, Vector2.X.cpy(), 29, one));
        battle.update(0.01f);
        controls.updateRumble(battle, 0.01f);
        assertEquals(91, two.run.health);
        assertTrue(p2.intensity > light);
        assertTrue(p2.duration > lightDuration);
        assertTrue(p1.intensity < p2.intensity);
    }

    @Test public void evadedAndShieldedHitsDoNotTriggerDamageFeedback() {
        Battle battle = start(false);
        Fighter two = battle.fighters[1];
        two.dodging = true;
        assertFalse(two.hurt(30));
        controls.updateRumble(battle, 0);
        two.dodging = false;
        two.run.coins = 100;
        assertTrue(two.run.buy(RunState.Upgrade.AEGIS));
        assertFalse(two.hurt(30));
        controls.updateRumble(battle, 0.01f);
        assertEquals(0, p2.starts);
    }

    @Test public void slamAndSunrayRumbleOnTheCastingController() {
        Battle battle = start(false);
        Fighter one = battle.fighters[0], two = battle.fighters[1];
        assertTrue(two.cast(SLAM, Vector2.X));
        for (int i = 0; i < 5; i++) two.advanceSpells(0.05f);
        controls.updateRumble(battle, 0.05f);
        assertEquals(0.50f, p2.intensity, 0.001f);
        assertEquals(0, p1.starts);
        controls.updateRumble(battle, 0.3f);

        one.run.sigils = 1;
        assertTrue(one.run.buy(RunState.Upgrade.CHANNEL));
        one.moveHero(300, 300, false, Vector2.X, true);
        assertTrue(one.cast(BEAM, Vector2.X));
        for (int i = 0; i < 4; i++) one.advanceSpells(0.05f);
        controls.updateRumble(battle, 0.05f);
        assertEquals(0.36f, p1.intensity, 0.001f);
        for (int i = 0; i < 12; i++) {
            one.advanceSpells(0.05f);
            controls.updateRumble(battle, 0.05f);
        }
        assertEquals(0.26f, p1.intensity, 0.001f);
        assertEquals(0, p2.intensity, 0);
        one.moveHero(300, 300, false, Vector2.X, false);
        one.advanceSpells(0.05f);
        controls.updateRumble(battle, 0.05f);
        assertEquals(0, p1.intensity, 0);
    }

    @Test public void downedRumbleRenewsUntilRevivalAndStopsDuringPause() {
        Battle battle = start(false);
        Fighter one = battle.fighters[0], two = battle.fighters[1];
        assertTrue(two.hurt(100));
        for (int i = 0; i < 24; i++) controls.updateRumble(battle, 0.05f);
        assertTrue(p2.starts >= 3);
        assertEquals(0.72f, p2.intensity, 0.001f);
        assertEquals(0, p1.starts);

        battle.run.mode = RunState.Mode.PAUSED;
        controls.updateRumble(battle, 0);
        assertEquals(0, p2.intensity, 0);
        battle.run.mode = RunState.Mode.PLAYING;
        controls.updateRumble(battle, 0);
        assertEquals(0.72f, p2.intensity, 0.001f);
        two.pos.set(one.pos).add(20, 0);
        for (int i = 0; i < 34; i++) {
            battle.update(0.05f);
            controls.updateRumble(battle, 0.05f);
        }
        assertTrue(two.alive());
        assertEquals(0, p2.intensity, 0);
    }

    @Test public void unpluggingAndUnsupportedControllersDoNotRerouteRumble() {
        Battle battle = start(false);
        Fighter two = battle.fighters[1];
        assertTrue(two.hurt(100));
        controls.updateRumble(battle, 0);
        assertTrue(p2.intensity > 0);

        Motor unsupported = new Motor(false);
        controls.read(Array.with(p1.controller, unsupported.controller), true, false, 0);
        controls.updateRumble(battle, 0.05f);
        assertEquals(1, p2.cancels);
        assertEquals(0, unsupported.starts);
        assertEquals(0, p1.starts);
    }
}
