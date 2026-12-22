package se.pedramfk.games.wizark;

import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import org.junit.Test;
import se.pedramfk.games.wizark.RunState.Mode;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.*;
import static se.pedramfk.games.wizark.GroveArt.Icon.BRIAR;
import static se.pedramfk.games.wizark.GroveArt.Icon.BRIAR_KING;
import static se.pedramfk.games.wizark.GroveArt.Icon.COIN;
import static se.pedramfk.games.wizark.GroveArt.Icon.HEALTH;
import static se.pedramfk.games.wizark.GroveArt.Icon.MANA;
import static se.pedramfk.games.wizark.Ability.*;

public class MultiplayerTest {
    private final TiledMap map = new TiledMap();
    private final CollisionMap terrain = new CollisionMap(map, 1024, 1024);
    private final GroveSound sound = new GroveSound();
    private Battle battle;
    private Fighter one, two;

    private void start(boolean duel) {
        battle = new Battle(terrain, new GrovePaths(terrain), sound, 400, 512,
                new RunState(), RunState.partner(), duel);
        one = battle.fighters[0];
        two = battle.fighters[1];
        two.pos.set(480, 512);
        battle.run.mode = Mode.PLAYING;
        battle.countdown = 0;
    }

    private void tick(int frames) {
        for (int i = 0; i < frames && battle.run.mode == Mode.PLAYING; i++) battle.update(0.05f);
    }

    @Test public void versusHasNoWavesAndSupportsSimultaneousKnockouts() {
        start(true);
        tick(60);
        assertTrue(battle.foes.isEmpty());
        assertTrue(battle.drops.isEmpty());
        one.run.health = two.run.health = 18;
        assertTrue(one.cast(BOLT, Vector2.X));
        assertTrue(two.cast(BOLT, new Vector2(-1, 0)));
        assertSame(one, battle.shots.get(0).owner);
        assertSame(two, battle.shots.get(1).owner);
        assertEquals(93, one.run.mana, 0.001f);
        assertEquals(93, two.run.mana, 0.001f);
        tick(5);
        assertEquals(Mode.WON, battle.run.mode);
        assertFalse(one.alive());
        assertFalse(two.alive());
    }

    @Test public void duelBeamSlamAndDodgeRespectRangeAndIndividualImmunity() {
        start(true);
        assertTrue(one.cast(BEAM, Vector2.X));
        two.dodging = true;
        tick(5);
        assertEquals(120, two.run.health);
        two.dodging = false;
        assertTrue(two.cast(SLAM, Vector2.Y));
        tick(5);
        assertEquals(84, one.run.health);
        assertEquals(120, two.run.health);
        tick(10);
        assertTrue(two.cast(BEAM, new Vector2(-1, 0)));
        tick(5);
        assertEquals(39, one.run.health);
        one.run.health = 1;
        tick(8);
        assertTrue(two.cast(BOLT, new Vector2(-1, 0)));
        tick(5);
        assertEquals(Mode.WON, battle.run.mode);
        assertFalse(one.alive());
        assertTrue(two.alive());
    }

    @Test public void duelCountdownBlocksCastingAndSlamOnlyClearsIncomingBolts() {
        start(true);
        battle.countdown = 0.1f;
        assertFalse(one.cast(BOLT, Vector2.X));
        tick(3);
        two.pos.set(650, 512);
        assertTrue(one.cast(SLAM, Vector2.Y));
        tick(4);
        battle.shots.add(new Battle.Shot(one.pos.cpy().add(40, 0), new Vector2(-60, 0), 18, two));
        battle.shots.add(new Battle.Shot(one.pos.cpy().add(30, 0), new Vector2(60, 0), 18, one));
        tick(1);
        assertEquals(1, battle.shots.size());
        assertSame(one, battle.shots.get(0).owner);
        assertEquals(120, two.run.health);
    }

    @Test public void alliesNeverBlockEachOthersSpellsAndKillsBelongToTheirCaster() {
        start(false);
        Battle.Foe foe = new Battle.Foe(BRIAR, new Vector2(335, 512), 18);
        foe.summon = 0;
        battle.foes.add(foe);
        int remaining = battle.run.remaining;
        assertTrue(two.cast(BOLT, new Vector2(-1, 0)));
        assertEquals(0, one.run.cooldown(BOLT), 0);
        tick(8);
        assertEquals(100, one.run.health);
        assertEquals(0, one.run.kills);
        assertEquals(1, two.run.kills);
        assertEquals(remaining - 1, battle.run.remaining);
        assertTrue(one.cast(BEAM, Vector2.X));
        assertTrue(two.cast(SLAM, Vector2.X));
        tick(6);
        assertEquals(100, one.run.health);
        assertEquals(100, two.run.health);
        assertTrue(one.beamTime > 0 && two.slamTime > 0);
    }

    @Test public void bossTargetsNearestLivingWizardAndAreaAttacksCanHitBoth() {
        start(false);
        Battle.Foe boss = new Battle.Foe(BRIAR_KING, new Vector2(590, 512), 500, true);
        boss.attack = boss.summon = 0;
        battle.foes.add(boss);
        tick(1);
        assertEquals(two.pos, battle.attacks.zones.get(0).center);
        one.pos.set(two.pos).add(0, 20);
        tick(19);
        assertEquals(85, one.run.health);
        assertEquals(85, two.run.health);
        assertFalse(battle.placeWall(new Rectangle(476, 508, 12, 12), 1));
        two.run.invulnerable = 0;
        two.hurt(999);
        boss.attack = 0;
        tick(1);
        assertEquals(one.pos, battle.attacks.zones.get(battle.attacks.zones.size() - 1).center);
    }

    @Test public void reviveRequiresAContinuousRescueAndDefeatRequiresBothToFall() {
        start(false);
        one.hurt(500);
        assertFalse(one.cast(BOLT, Vector2.X));
        assertSame(two, battle.closest(one.pos));
        two.pos.set(one.pos).add(20, 0);
        tick(20);
        assertTrue(one.rescue > 0);
        two.pos.add(90, 0);
        tick(1);
        assertEquals(0, one.rescue, 0);
        two.pos.set(one.pos);
        tick(34);
        assertTrue(one.alive());
        assertTrue(one.run.invulnerable > 0);
        assertEquals(Mode.PLAYING, battle.run.mode);
        one.run.invulnerable = 0;
        one.hurt(500);
        two.hurt(500);
        tick(1);
        assertEquals(Mode.LOST, battle.run.mode);
    }

    @Test public void teamGoldAndPersonalLootAndUpgrades() {
        start(false);
        battle.drops.add(new Battle.Drop(COIN, two.pos));
        battle.drops.add(new Battle.Drop(MANA, two.pos));
        tick(1);
        assertEquals(3, one.run.coins);
        assertEquals(3, two.run.coins);
        assertEquals(1, one.run.manaPotions);
        assertEquals(2, two.run.manaPotions);
        battle.awardGold(30);
        battle.openShop(two, Shop.SUPPLIES);
        assertEquals(Mode.SHOP, battle.run.mode);
        assertTrue(battle.fighters[battle.shopper].run.buy(Upgrade.POWER));
        battle.closeShop();
        assertEquals(Mode.PLAYING, battle.run.mode);
        assertEquals(18, one.run.damage);
        assertEquals(21, two.run.damage);
        assertEquals(33, one.run.coins);
        assertEquals(7, two.run.coins);
    }

    @Test public void sharedShopMarkersRequireEveryEligiblePlayerToFinishShopping() {
        RunState wizard = new RunState(), tempest = RunState.partner();
        tempest.hero = Hero.TEMPEST;
        Battle team = new Battle(terrain, new GrovePaths(terrain), sound, 400, 512, wizard, tempest, false);
        wizard.coins = tempest.coins = 5000;
        assertEquals(4, Shop.FOUNTAIN.stock(wizard.hero).size());
        assertEquals(4, Shop.FOUNTAIN.stock(tempest.hero).size());
        for (Upgrade item : Shop.FOUNTAIN.stock(wizard.hero)) {
            assertFalse(tempest.buy(item));
            for (int i = 0; i < item.maxLevel; i++) assertTrue(wizard.buy(item));
        }
        assertTrue(Shop.FOUNTAIN.complete(wizard));
        assertFalse(team.shopComplete(Shop.FOUNTAIN));
        assertFalse(Shop.FOUNTAIN.complete(tempest));
        assertEquals(5000, tempest.coins);
        for (Upgrade item : Shop.FOUNTAIN.stock(tempest.hero)) {
            assertFalse(wizard.buy(item));
            for (int i = 0; i < item.maxLevel; i++) assertTrue(tempest.buy(item));
        }
        assertTrue(team.shopComplete(Shop.FOUNTAIN));
        for (RunState player : new RunState[]{wizard, tempest}) {
            assertFalse(team.shopComplete(Shop.SPIRE));
            for (Upgrade item : Shop.SPIRE.stock(player.hero)) {
                for (int i = 0; i < item.maxLevel; i++) assertTrue(player.buy(item));
            }
            assertTrue(Shop.SPIRE.complete(player));
        }
        assertTrue(team.shopComplete(Shop.SPIRE));
    }

    @Test public void satchelRaisesBothPickupLimitsForItsOwnerAndSurvivesReload() {
        start(false);
        battle.treasure = new GroveTreasure(map);
        two.run.coins = 500;
        assertTrue(Shop.SPIRE.stock(two.run.hero).contains(Upgrade.SATCHEL));
        for (int i = 0; i < 3; i++) assertTrue(two.run.buy(Upgrade.SATCHEL));
        for (Fighter fighter : battle.fighters) {
            fighter.run.healthPotions = fighter.run.manaPotions = 3;
            for (int i = 0; i < 4; i++) {
                battle.drops.add(new Battle.Drop(HEALTH, fighter.pos));
                battle.drops.add(new Battle.Drop(MANA, fighter.pos));
            }
        }
        tick(1);
        assertEquals(3, one.run.healthPotions);
        assertEquals(3, one.run.manaPotions);
        assertEquals(6, two.run.healthPotions);
        assertEquals(6, two.run.manaPotions);
        GroveSave save = new GroveSave(memoryPreferences());
        save.write(battle);
        GroveSave.Checkpoint loaded = save.read(true);
        assertEquals(3, loaded.run.potionLimit());
        assertEquals(6, loaded.partner.potionLimit());
        assertEquals(6, loaded.partner.healthPotions);
        assertEquals(6, loaded.partner.manaPotions);
    }

    @Test public void bothWizardsProgressThroughCampaignAndEndlessWaves() {
        start(false);
        for (int wave = 1; wave <= RunState.WAVES + 1; wave++) {
            battle.startWave();
            assertEquals(wave, one.run.wave);
            assertEquals(wave, two.run.wave);
            assertFalse(two.run.intermission);
            boolean bossSeen = false;
            for (int step = 0; step < 650 && battle.run.mode == Mode.PLAYING; step++) {
                for (Battle.Foe foe : battle.foes) {
                    if (foe.boss) {
                        bossSeen = true;
                        assertTrue(foe.maxHealth > battle.run.stage().bossHP);
                        if (wave == 3) one.hurt(500);
                    }
                    foe.summon = 0;
                    battle.shots.add(new Battle.Shot(foe.pos, new Vector2(1, 0), foe.maxHealth, two));
                }
                battle.update(0.05f);
            }
            assertTrue(bossSeen);
            assertTrue(one.alive() && two.alive());
            assertEquals(wave >= RunState.WAVES ? Mode.WON : Mode.REST, battle.run.mode);
            assertTrue(two.run.intermission);
            assertEquals(wave / 5, one.run.sigils);
            assertEquals(one.run.sigils, two.run.sigils);
            assertEquals(one.run.coins, two.run.coins);
        }
    }

    private Preferences memoryPreferences() {
        Map<String, String> data = new HashMap<>();
        return (Preferences) Proxy.newProxyInstance(Preferences.class.getClassLoader(),
                new Class<?>[]{Preferences.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getString": return data.getOrDefault(args[0], (String) args[1]);
                        case "putString": data.put((String) args[0], (String) args[1]); return proxy;
                        case "flush": return null;
                        default: throw new AssertionError(method);
                    }
                });
    }

    @Test public void soloHeroChoicePersistsIndependentlyOfCheckpoint() {
        Preferences preferences = memoryPreferences();
        GroveSave save = new GroveSave(preferences);
        assertSame(Hero.WIZARD, save.newSoloHero());
        save.setNewSoloHero(Hero.TEMPEST);
        RunState run = new RunState();
        run.hero = new GroveSave(preferences).newSoloHero();
        Battle solo = new Battle(terrain, new GrovePaths(terrain), sound, 100, 200, run, null, false);
        solo.treasure = new GroveTreasure(map);
        assertNotNull(solo.fighters[0].tempest);
        save.write(solo);
        save.setNewSoloHero(Hero.WIZARD);
        assertSame(Hero.WIZARD, save.newSoloHero());
        assertSame(Hero.TEMPEST, save.read(false).run.hero);
        assertTrue(save.summary(false).contains("Tempest"));
        assertNull(save.read(true));
    }

    @Test public void mirrorDuelStartsFreshAndLeavesBothSavesUntouched() {
        Preferences preferences = memoryPreferences();
        GroveSave save = new GroveSave(preferences);
        start(false);
        battle.treasure = new GroveTreasure(map);
        save.write(battle);
        Battle solo = new Battle(terrain, new GrovePaths(terrain), sound, 100, 200);
        solo.treasure = new GroveTreasure(map);
        RunState run = solo.run;
        run.wave = 15;
        run.coins = 1000;
        for (Upgrade item : new Upgrade[]{Upgrade.POWER, Upgrade.HEART, Upgrade.FOCUS, Upgrade.REACH,
                Upgrade.JADE, Upgrade.SOLAR}) assertTrue(run.buy(item));
        assertTrue(run.cast(BEAM));
        run.health = 8;
        run.healthPotions = 0;
        save.write(solo);

        DuelSeries series = new DuelSeries(Hero.WIZARD, Hero.TEMPEST);
        RunState player = series.build(0);
        RunState copy = series.build(1);
        Battle duel = new Battle(terrain, new GrovePaths(terrain), sound, 400, 512, player, copy, true);
        duel.series = series;
        duel.mirror = new MirrorOpponent();
        assertFalse(duel.twoHumans());
        assertSame(Hero.WIZARD, player.hero);
        assertSame(Hero.TEMPEST, copy.hero);
        for (RunState side : new RunState[]{player, copy}) {
            assertEquals(120, side.health);
            assertEquals(100, side.mana, 0);
            assertEquals(18, side.damage);
            assertFalse(side.has(Upgrade.JADE));
            assertFalse(side.has(Upgrade.REACH));
            assertEquals(0, side.cooldown(BEAM), 0);
            assertEquals(1, side.healthPotions);
            assertEquals(1, side.wave);
        }
        assertTrue(copy.cast(BEAM));
        assertEquals(0, player.cooldown(BEAM), 0);
        assertEquals(100, player.mana, 0);
        save.write(duel);
        assertEquals(8, save.read(false).run.health);
        assertEquals(100, save.read(true).run.health);
        assertTrue(save.read(false).run.has(Upgrade.REACH));
    }

    @Test public void soloAndCoopCheckpointsAreIndependentAndDuelsDoNotSave() {
        Preferences preferences = memoryPreferences();
        GroveSave save = new GroveSave(preferences);
        assertSame(Difficulty.NORMAL, save.newGameDifficulty());
        save.setNewGameDifficulty(Difficulty.HARD);
        Battle solo = new Battle(terrain, new GrovePaths(terrain), sound, 100, 200);
        solo.run.difficulty = save.newGameDifficulty();
        solo.run.wave = 7;
        solo.treasure = new GroveTreasure(map);
        save.write(solo);
        assertNull(save.read(true));
        start(false);
        battle.run.difficulty = two.run.difficulty = Difficulty.EASY;
        battle.treasure = new GroveTreasure(map);
        two.run.coins = 47;
        assertTrue(two.run.buy(Upgrade.HEART));
        battle.run.intermission = two.run.intermission = true;
        battle.openShop(two, Shop.CAMP);
        save.write(battle);
        start(true);
        save.write(battle);
        GroveSave.Checkpoint loaded = save.read(true);
        assertSame(Difficulty.EASY, loaded.run.difficulty);
        assertSame(Difficulty.EASY, loaded.partner.difficulty);
        assertSame(Difficulty.HARD, save.read(false).run.difficulty);
        assertSame(Difficulty.HARD, new GroveSave(preferences).newGameDifficulty());
        assertEquals(Mode.REST, loaded.run.mode);
        assertEquals(two.pos, loaded.partnerPosition);
        assertEquals(125, loaded.partner.health);
        assertEquals(23, loaded.partner.coins);
        assertEquals(1, loaded.partner.level(Upgrade.HEART));
        assertEquals(100, loaded.run.health);
        assertEquals(7, save.read(false).run.wave);
    }
}
