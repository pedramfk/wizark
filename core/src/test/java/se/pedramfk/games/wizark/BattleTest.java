package se.pedramfk.games.wizark;

import com.badlogic.gdx.maps.objects.RectangleMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.maps.tiled.tiles.StaticTiledMapTile;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Vector2;
import org.junit.Test;
import se.pedramfk.games.wizark.RunState.Mode;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import static org.junit.Assert.*;
import static se.pedramfk.games.wizark.GroveArt.Icon.*;

public class BattleTest {
    private final GroveSound sound = new GroveSound();
    private final CollisionMap map = new CollisionMap(new TiledMap(), 1024, 1024);
    private final Battle battle = new Battle(map, new GrovePaths(map), sound, 512, 512);
    private final RunState run = battle.run;
    private final Fighter player = battle.fighters[0];

    private Battle.Foe enemy(float dx, float dy, int hp) {
        Battle.Foe foe = new Battle.Foe(BRIAR, player.pos.cpy().add(dx, dy), hp);
        foe.summon = 0;
        battle.foes.add(foe);
        return foe;
    }

    private Battle.Foe boss(GroveArt.Icon kind) {
        Battle.Foe foe = new Battle.Foe(kind, player.pos.cpy().sub(160, 0), 200, true);
        foe.summon = foe.attack = 0;
        battle.foes.add(foe);
        return foe;
    }

    private void buy(Upgrade... upgrades) {
        run.coins = 2000;
        for (Upgrade upgrade : upgrades) {
            for (int i = 0; i < upgrade.maxLevel; i++) assertTrue(run.buy(upgrade));
        }
    }

    private void ticks(int count) {
        for (int i = 0; i < count; i++) battle.update(0.05f);
    }

    @Test public void boltHitsOnlyFirstTargetAndCollectsGold() {
        Battle.Foe second = enemy(32, 0, 60);
        enemy(22, 0, 18);
        assertTrue(player.cast(Ability.BOLT, Vector2.X));
        assertFalse(player.cast(Ability.BOLT, Vector2.X));
        battle.update(0.05f);
        assertEquals(1, run.kills);
        assertEquals(60, second.health);
        assertTrue(battle.shake > 0);
        battle.update(0.05f);
        assertEquals(3, run.coins);
    }

    @Test public void spireRanksIncreasePotionCapacityAndSlowBossesAtHalfStrength() {
        float baseRadius = player.slamRadius();
        run.coins = 2000;
        run.sigils = 1;
        assertTrue(run.buy(Upgrade.QUAKE));
        for (int i = 0; i < 3; i++) {
            assertTrue(run.buy(Upgrade.CONDUIT));
            assertEquals(36 - i * 6, run.cost(Ability.BEAM));
            assertTrue(run.buy(Upgrade.SATCHEL));
            assertEquals(4 + i, run.potionLimit());
            assertEquals(baseRadius + 22, player.slamRadius(), 0);
        }
        buy(Upgrade.FROST_BEAM);
        Battle.Foe normal = enemy(80, 0, 1000);
        Battle.Foe boss = boss(BRIAR);
        boss.pos.set(player.pos).add(140, 0);
        assertTrue(player.cast(Ability.BEAM, Vector2.X));
        player.advanceSpells(0.2f);
        assertEquals(0.5f, normal.slowAmount, 0.001f);
        assertEquals(0.25f, boss.slowAmount, 0.001f);
        assertEquals(2, boss.slowTime, 0);
    }

    @Test public void beamPiercesInOneDirectionOnly() {
        enemy(60, 0, 70);
        enemy(122, 0, 70);
        enemy(-80, 0, 70);
        enemy(95, 70, 70);
        assertTrue(player.cast(Ability.BEAM, Vector2.X));
        assertEquals(58, run.mana, 0.001f);
        ticks(4);
        assertEquals(2, run.kills);
        assertEquals(2, battle.foes.size());
        assertTrue(player.beamTime > 0);
    }

    @Test public void beamFollowsTheLastStrikeWhenCastWhileMoving() {
        Vector2 forward = new Vector2(1, 0);
        Vector2 backward = new Vector2(-1, 0);
        Battle.Foe behind = enemy(-100, 0, 60), ahead = enemy(120, 0, 60);
        assertTrue(player.cast(Ability.BOLT, backward));
        player.moveHero(550, 512, false, forward, false);
        assertTrue(player.cast(Ability.BEAM, forward, true));

        assertEquals(backward, player.rayDirection);
        ticks(4);
        assertEquals(0, behind.health);
        assertEquals(60, ahead.health);

        run.advance(6);
        assertTrue(player.cast(Ability.BEAM, forward));
        assertEquals(forward, player.rayDirection);
    }

    @Test public void sunrayTurnsGraduallyOnlyWhileHeldAndConsumesMana() {
        run.sigils = 1;
        assertTrue(run.buy(Upgrade.CHANNEL));
        assertTrue(player.cast(Ability.BOLT, Vector2.X));
        player.moveHero(512, 512, false, Vector2.Zero, true);
        assertTrue(player.cast(Ability.BEAM, Vector2.Y, true));
        ticks(4);
        assertTrue(run.channelTime > 0);
        assertTrue(player.sunrayBeam);
        assertTrue(battle.shake > 0);
        ticks(2);
        assertEquals(0, player.rayDirection.angleDeg(), 0.1f);
        float initial = run.mana;
        player.moveHero(512, 512, false, Vector2.Y, true);
        ticks(5);
        assertEquals(10.5f, player.rayDirection.angleDeg(), 0.1f);
        assertEquals(initial - Ability.CHANNEL_DRAIN, run.mana, 0.01f);
        player.moveHero(512, 512, false, Vector2.Y, false);
        ticks(1);
        assertEquals(0, run.channelTime, 0);
        assertEquals(Fighter.BEAM_FADE, player.beamTime, 0.001f);
        assertFalse(player.cast(Ability.BEAM, Vector2.X));
        run.advance(6);
        assertTrue(player.cast(Ability.BEAM, Vector2.X));
        ticks(4);
        assertEquals(0, run.channelTime, 0);
        assertFalse(player.sunrayBeam);
        assertTrue(player.beamTime > 0);
    }

    @Test public void onlySustainAffectsSunrayFromTheFirstHitThroughSteering() {
        run.sigils = 1;
        assertTrue(run.buy(Upgrade.CHANNEL));
        buy(Upgrade.REACH, Upgrade.SUSTAIN, Upgrade.QUICK_BEAM, Upgrade.FLARE, Upgrade.CONDUIT, Upgrade.FOCUS);
        Battle.Foe near = enemy(120, 0, 200);
        Battle.Foe distant = enemy(Battle.BEAM_LENGTH + 60, 0, 100);
        player.moveHero(512, 512, false, Vector2.X, true);
        assertTrue(player.cast(Ability.BEAM, Vector2.X));
        player.advanceSpells(0.2f);
        assertEquals(128, near.health);
        assertEquals(100, distant.health);
        assertEquals(3.6f, run.channelTime, 0.001f);
        assertEquals(run.duration(Ability.BEAM), run.cooldown(Ability.BEAM), 0.001f);
        player.advanceSpells(Ability.CHANNEL_INTERVAL);
        assertEquals(105, near.health);
        assertEquals(100, distant.health);

        player.moveHero(512, 512, false, Vector2.Y, true);
        for (int i = 0; i < 50; i++) player.advanceSpells(0.05f);
        assertTrue(run.channelTime > 0);
        assertEquals(Battle.BEAM_LENGTH, player.beamEnd.dst(player.spellOrigin), 0.01f);
        assertTrue(player.beamEnd.y > player.spellOrigin.y);
        for (int i = 0; i < 23; i++) player.advanceSpells(0.05f);
        assertEquals(0, run.channelTime, 0);
        assertTrue(run.mana >= Ability.CHANNEL_DRAIN);
    }

    @Test public void reachAndFlareWorkOnBasicBeamsAndStackWithPrism() {
        run.coins = 1000;
        assertTrue(run.buy(Upgrade.PRISM));
        int[] ranges = {60, 90, 120};
        int[] damage = {104, 113, 122};
        for (int rank = 1; rank <= 3; rank++) {
            assertTrue(run.buy(Upgrade.REACH));
            assertTrue(run.buy(Upgrade.FLARE));
            float range = Battle.BEAM_LENGTH + ranges[rank - 1];
            Battle.Foe target = enemy(range - 10, 0, 200);
            assertTrue(player.cast(Ability.BEAM, Vector2.X));
            player.advanceSpells(0.2f);
            assertEquals(range, player.beamEnd.dst(player.spellOrigin), 0.001f);
            assertEquals(damage[rank - 1], 200 - target.health);
            run.advance(6);
        }
    }

    @Test public void quickBeamWorksBeforeSunrayAtEveryRank() {
        run.coins = 500;
        for (int reduction : new int[]{20, 35, 50}) {
            assertTrue(run.buy(Upgrade.QUICK_BEAM));
            player.moveHero(512, 512, false, Vector2.X, true);
            assertTrue(player.cast(Ability.BEAM, Vector2.X));
            player.advanceSpells(0.2f);
            assertFalse(player.sunrayBeam);
            assertEquals(Ability.BEAM.seconds * (1 - reduction / 100f), run.cooldown(Ability.BEAM), 0.001f);
            run.advance(6);
        }
    }

    @Test public void quickBeamFiresFromTheMovingWizardAndRefundsOnlyATap() {
        run.sigils = 1;
        assertTrue(run.buy(Upgrade.CHANNEL));
        buy(Upgrade.REACH, Upgrade.SUSTAIN, Upgrade.QUICK_BEAM, Upgrade.HASTE);
        Battle.Foe distant = enemy(Battle.BEAM_LENGTH + 60, 30, 100);
        player.moveHero(512, 512, false, Vector2.X, true);
        assertTrue(player.cast(Ability.BEAM, Vector2.X));
        player.moveHero(512, 542, false, Vector2.Y, false);
        run.advance(0.2f);
        player.advanceSpells(0.2f);
        assertFalse(player.sunrayBeam);
        assertEquals(player.pos, player.spellOrigin);
        assertEquals(Vector2.X, player.rayDirection);
        assertEquals(Battle.BEAM_LENGTH + 120, player.beamEnd.dst(player.spellOrigin), 0.001f);
        assertEquals(28, distant.health);
        float remaining = run.duration(Ability.BEAM) * 0.5f - 0.2f;
        assertEquals(remaining, run.cooldown(Ability.BEAM), 0.001f);
        assertFalse(player.cast(Ability.BEAM, Vector2.X));
        run.advance(remaining + 0.01f);
        assertTrue(player.cast(Ability.BEAM, Vector2.X));
    }

    @Test public void sunrayLeavesSparksOnlyOnTargetsItHits() {
        run.sigils = 1;
        assertTrue(run.buy(Upgrade.CHANNEL));
        Battle.Foe hit = enemy(180, 0, 100), missed = enemy(130, 65, 100);
        hit.stun = missed.stun = 2;
        Vector2 impactPoint = hit.pos.cpy();
        player.moveHero(512, 512, false, Vector2.X, true);
        assertTrue(player.cast(Ability.BEAM, Vector2.X));
        ticks(2);
        assertTrue(player.sunrayCharge() > 0);
        assertTrue(player.sunrayImpacts.isEmpty());
        ticks(2);
        assertEquals(1, player.sunrayImpacts.size());
        assertEquals(impactPoint, player.sunrayImpacts.get(0).pos);
        assertEquals(28, hit.health);
        assertEquals(100, missed.health);
        player.moveHero(512, 512, false, Vector2.X, false);
        ticks(7);
        assertTrue(player.sunrayImpacts.isEmpty());
    }

    @Test public void bloodlustScalesAndSustainedStrikesDrainEvenWithMaxFocus() {
        run.coins = 2000;
        for (float speed : new float[]{1.15f, 1.30f, 1.50f}) {
            assertTrue(run.buy(Upgrade.RUSH));
            run.kill();
            assertEquals(speed, run.speedMultiplier(), 0.001f);
        }
        assertFalse(run.buy(Upgrade.RUSH));
        buy(Upgrade.FOCUS, Upgrade.HASTE, Upgrade.POWER);
        int casts = 0;
        while (casts < 50 && run.cast(Ability.BOLT)) {
            run.advance(run.duration(Ability.BOLT));
            casts++;
        }
        assertTrue(casts > 0 && casts < 50);
        assertTrue(run.mana < run.cost(Ability.BOLT));
        run.advance(2);
        assertTrue(run.cast(Ability.BOLT));
    }

    @Test public void afterglowStartsOnceWhenDashEndsAndExpiresAtEachRank() {
        assertTrue(Shop.SPIRE.stock(run.hero).contains(Upgrade.AFTERGLOW));
        run.coins = 500;
        for (float duration : new float[]{0.15f, 0.25f, 0.35f}) {
            assertTrue(run.buy(Upgrade.AFTERGLOW));
            assertTrue(player.cast(Ability.DASH, Vector2.X));
            player.moveHero(550, 512, true, Vector2.X, false);
            player.moveHero(600, 512, true, Vector2.X, false);
            assertEquals(0, run.afterglow, 0);
            player.moveHero(610, 512, false, Vector2.X, false);
            assertEquals(duration, run.afterglow, 0.001f);
            assertFalse(player.hurt(10));
            run.advance(duration - 0.01f);
            player.moveHero(620, 512, false, Vector2.X, false);
            assertFalse(player.hurt(10));
            run.advance(0.02f);
            assertTrue(player.hurt(10));
            run.advance(2);
        }
        assertFalse(run.buy(Upgrade.AFTERGLOW));
    }

    @Test public void afterglowDoesNotTriggerOnJumpOrSpendAegisOrShortenOtherImmunity() {
        player.moveHero(550, 512, true, Vector2.X, false);
        player.moveHero(600, 512, false, Vector2.X, false);
        assertEquals(0, run.afterglow, 0);
        buy(Upgrade.AFTERGLOW, Upgrade.AEGIS);
        player.dodging = true;
        player.moveHero(601, 512, false, Vector2.X, false);
        player.dodging = false;
        player.moveHero(602, 512, false, Vector2.X, false);
        assertEquals(0, run.afterglow, 0);
        run.invulnerable = 2;
        player.moveHero(630, 512, true, Vector2.X, false);
        player.moveHero(670, 512, false, Vector2.X, false);
        run.advance(0.4f);
        assertFalse(player.hurt(20));
        assertEquals(0, run.shieldCooldown, 0);
        run.advance(2);
        player.moveHero(690, 512, true, Vector2.X, false);
        player.moveHero(710, 512, false, Vector2.X, false);
        assertFalse(player.hurt(20));
        assertEquals(0, run.shieldCooldown, 0);
        run.advance(0.36f);
        assertFalse(player.hurt(20));
        assertTrue(run.shieldCooldown > 0);
    }

    @Test public void dashUpgradeStunsOnlyFoesCrossedDuringADash() {
        run.sigils = 1;
        assertTrue(run.buy(Upgrade.RAMMING));
        Battle.Foe crossed = enemy(50, 0, 100);
        Battle.Foe missed = enemy(50, 60, 100);
        player.moveHero(612, 512, true, Vector2.Y, false);
        player.dodging = true;
        battle.update(0.05f);
        assertTrue(crossed.stun > 0);
        assertTrue(missed.stun <= 0);
    }

    @Test public void slamStunsAndCancelsNearbyHostileShots() {
        Battle.Foe foe = enemy(70, 0, 80);
        battle.shots.add(new Battle.Shot(foe.pos, new Vector2(-60, 0), 10, EMBER));
        assertTrue(player.cast(Ability.SLAM, Vector2.X));
        ticks(5);
        assertTrue(foe.stun > 0);
        assertEquals(44, foe.health);
        assertTrue(battle.shots.isEmpty());
    }

    @Test public void losingOnASpawnFrameStillEndsSoloPlay() {
        battle.startWave();
        battle.update(1.64f);
        run.health = 0;
        battle.update(0.02f);
        assertEquals(Mode.LOST, run.mode);
    }

    @Test public void dodgingAndDamageImmunityPreventStackingHits() {
        enemy(5, 0, 60);
        enemy(0, 5, 60);
        player.dodging = true;
        battle.update(0.02f);
        player.dodging = false;
        assertEquals(100, run.health);
        battle.update(0.02f);
        assertEquals(90, run.health);
        run.health = 1;
        run.invulnerable = 0;
        battle.update(0.02f);
        assertEquals(Mode.LOST, run.mode);
    }

    @Test public void potionsAndUpgradesRespectCostsAndCaps() {
        assertFalse(run.drink(true));
        assertEquals(1, run.healthPotions);
        run.health = 88;
        assertTrue(run.drink(true));
        assertEquals(100, run.health);
        assertFalse(run.drink(true));
        run.mana = 1;
        assertFalse(run.cast(Ability.BEAM));
        assertTrue(run.drink(false));
        assertTrue(run.cast(Ability.BEAM));
        assertFalse(run.buy(Upgrade.HASTE));
        run.coins = 300;
        for (int i = 0; i < Upgrade.HASTE.maxLevel; i++) assertTrue(run.buy(Upgrade.HASTE));
        assertEquals(32, run.coins);
        assertFalse(run.buy(Upgrade.HASTE));
        assertEquals(run.duration(Ability.BEAM), run.cooldown(Ability.BEAM), 0.001f);
        run.advance(4.2f);
        assertTrue(run.cast(Ability.BEAM));
    }

    @Test public void comboRefundsSomeManaAndGrantsTemporaryTripleShot() {
        run.mana = 0;
        run.kill();
        run.advance(4.1f);
        assertEquals(0, run.chain);
        run.mana = 0;
        for (int i = 0; i < 4; i++) run.kill();
        assertEquals(15, run.mana, 0.001f);
        player.cast(Ability.BOLT, Vector2.X);
        assertEquals(3, battle.shots.size());
        run.advance(5.1f);
        player.cast(Ability.BOLT, Vector2.X);
        assertEquals(4, battle.shots.size());
    }

    @Test public void shieldRechargesButPhoenixOnlyRevivesOncePerWave() {
        buy(Upgrade.AEGIS, Upgrade.ARMOR, Upgrade.PHOENIX);
        assertFalse(player.hurt(10));
        assertEquals(100, run.health);
        run.advance(1);
        assertTrue(player.hurt(10));
        assertEquals(93, run.health);
        run.advance(13);
        assertFalse(player.hurt(100));
        run.advance(1);
        assertTrue(player.hurt(100));
        assertTrue(run.revived);
        assertEquals(35, run.health);
        assertFalse(run.lowHealth());
        run.advance(2);
        player.hurt(100);
        assertEquals(0, run.health);
        assertFalse(run.lowHealth());
    }

    @Test public void killsHealAndShortenDashWithoutResettingIt() {
        run.health = 29;
        run.cast(Ability.DASH);
        buy(Upgrade.WIND, Upgrade.FLOW, Upgrade.LIFE, Upgrade.RUSH);
        assertEquals(1.368f, run.cooldown(Ability.DASH), 0.001f);
        run.mana = 0;
        run.kill();
        assertFalse(run.cast(Ability.DASH));
        assertEquals(0.868f, run.cooldown(Ability.DASH), 0.001f);
        run.advance(0.9f);
        run.mana = 9;
        assertTrue(run.cast(Ability.DASH));
        assertEquals(0, run.mana, 0.001f);
        assertEquals(33, run.health);
        assertFalse(run.lowHealth());
        assertEquals(1.5f, run.speedMultiplier(), 0.001f);
        run.advance(4);
        assertEquals(1f, run.speedMultiplier(), 0.001f);
    }

    @Test public void deadeyeAlsoDoublesForkedBoltsOnTheFourthVolley() {
        buy(Upgrade.FORK, Upgrade.FOURTH);
        assertFalse(run.buy(Upgrade.FORK));
        for (int i = 1; i <= 4; i++) {
            assertTrue(player.cast(Ability.BOLT, Vector2.X));
            assertEquals(3, battle.shots.size());
            int damage = i == 4 ? 36 : 18;
            assertEquals(damage, battle.shots.get(0).damage);
            assertEquals(Math.round(damage * 0.4f), battle.shots.get(1).damage);
            assertTrue(battle.shots.get(1).velocity.y < 0 && battle.shots.get(2).velocity.y > 0);
            battle.shots.clear();
            run.advance(0.4f);
        }
    }

    @Test public void wideBeamExecutesOnlyWeakenedTargets() {
        buy(Upgrade.PRISM, Upgrade.EXECUTE);
        Battle.Foe healthy = enemy(160, 32, 600);
        Battle.Foe weak = enemy(240, 32, 600);
        weak.health = 180;
        player.cast(Ability.BEAM, Vector2.X);
        ticks(4);
        assertEquals(474, healthy.health);
        assertEquals(0, weak.health);
    }

    @Test public void echoRepeatsAtOriginalSlamPositionAfterDelay() {
        buy(Upgrade.ECHO);
        Battle.Foe foe = enemy(70, 0, 100);
        player.cast(Ability.SLAM, Vector2.X);
        ticks(5);
        player.pos.add(300, 0);
        ticks(11);
        assertEquals(64, foe.health);
        ticks(2);
        assertEquals(39, foe.health);
    }

    @Test public void owlStaggersTwoFansOfFeathers() {
        boss(STORM_OWL);
        ticks(1);
        assertEquals(9, battle.shots.size());
        Battle.Shot fast = battle.shots.get(0);
        Battle.Shot slow = battle.shots.get(5);
        assertTrue(slow.hostile && fast.hostile);
        assertEquals(FEATHER, slow.icon);
        assertTrue(slow.velocity.len() < fast.velocity.len());
        assertEquals(7.5f, slow.velocity.angleDeg() - fast.velocity.angleDeg(), 0.1f);
    }

    @Test public void enragedWardenFiresDenserRingsAndTargetsBothPositions() {
        Battle.Foe warden = boss(WARDEN);
        ticks(1);
        assertEquals(9, battle.shots.size());
        assertEquals(1, battle.attacks.zones.size());
        battle.shots.clear();
        battle.attacks.zones.clear();
        warden.attack = 0;
        warden.health = warden.maxHealth / 2;
        ticks(1);
        assertEquals(14, battle.shots.size());
        assertEquals(2, battle.attacks.zones.size());
        assertEquals(player.pos, battle.attacks.zones.get(0).center);
        assertEquals(warden.pos, battle.attacks.zones.get(1).center);
    }

    @Test public void scorpionCommitsToItsChargeAndVenomTargets() {
        Battle.Foe scorpion = boss(SUN_SCORPION);
        Vector2 start = scorpion.pos.cpy();
        ticks(1);
        assertTrue(scorpion.windup > 0);
        assertEquals(2, battle.attacks.zones.size());
        player.pos.add(0, 130);
        ticks(15);
        assertEquals(start, scorpion.pos);
        assertTrue(scorpion.charge > 0);
        ticks(10);
        assertTrue(scorpion.pos.x > player.pos.x);
        assertEquals(start.y, scorpion.pos.y, 0.001f);
        assertEquals(100, run.health);
    }

    @Test public void iceWarnsBeforeDamageAndChillsTemporarily() {
        boss(FROST_QUEEN);
        ticks(20);
        assertEquals(5, battle.attacks.zones.size());
        assertEquals(100, run.health);
        ticks(3);
        assertEquals(87, run.health);
        assertEquals(0.6f, run.speedMultiplier(), 0.001f);
        ticks(10);
        assertTrue(battle.attacks.zones.isEmpty());
        run.advance(2);
        assertEquals(1f, run.speedMultiplier(), 0.001f);
    }

    @Test public void clearingEveryWaveAwardsLootAndEndsInVictory() {
        for (int wave = 1; wave <= RunState.WAVES; wave++) {
            battle.startWave();
            assertEquals(wave, run.wave);
            assertEquals(0, run.bossHealth);
            assertEquals(run.stage().pack.length + 1, run.remaining);
            assertFalse(run.intermission);
            int bosses = 0;
            for (int i = 0; i < 600 && run.mode == Mode.PLAYING; i++) {
                for (Battle.Foe foe : battle.foes) {
                    if (foe.boss) {
                        assertEquals(1, run.remaining);
                        assertEquals(run.stage().boss, foe.kind);
                        assertEquals(run.stage().bossHP, run.bossHealth);
                        bosses++;
                    }
                    foe.summon = 0;
                    battle.shots.add(new Battle.Shot(foe.pos, new Vector2(1, 0), foe.maxHealth, player));
                }
                battle.update(0.05f);
            }
            assertEquals(1, bosses);
            assertEquals(wave == RunState.WAVES ? Mode.WON : Mode.REST, run.mode);
            assertTrue(battle.drops.isEmpty());
            assertEquals(0, run.remaining);
            if (wave < RunState.WAVES) {
                assertEquals(RunState.BREAK_SECONDS, run.restTime, 0);
                assertTrue(battle.celebration > 0);
                battle.rest(3);
                assertEquals(0, battle.celebration, 0);
                run.openShop(Shop.COTTAGE);
                run.closeShop();
                assertEquals(Mode.REST, run.mode);
                assertEquals(RunState.BREAK_SECONDS - 3, run.restTime, 0);
                battle.rest(RunState.BREAK_SECONDS);
                assertEquals(0, run.restTime, 0);
            }
        }
        assertEquals(0, run.bossHealth);
        assertTrue(run.coins >= run.kills * 3);
        assertEquals(30, run.wave);
        assertEquals(6, run.sigils);
        battle.startWave();
        assertEquals(31, run.wave);
        assertEquals(Mode.PLAYING, run.mode);
        assertFalse(battle.foes.isEmpty());
    }

    @Test public void pathAroundWallKeepsFootBoxClear() {
        TiledMap tiled = new TiledMap();
        TiledMapTileLayer layer = new TiledMapTileLayer(10, 10, 32, 32);
        StaticTiledMapTile wall = new StaticTiledMapTile((TextureRegion) null);
        wall.getObjects().add(new RectangleMapObject(0, 0, 32, 128));
        layer.setCell(4, 2, new TiledMapTileLayer.Cell().setTile(wall));
        tiled.getLayers().add(layer);
        CollisionMap collision = new CollisionMap(tiled, 320, 320);
        GrovePaths paths = new GrovePaths(collision);
        Vector2 goal = new Vector2(226, 120), pos = new Vector2(70, 120), step = new Vector2();
        paths.target(goal);
        assertFalse(paths.reachable(140, 120));
        for (int i = 0; i < 250 && pos.dst(goal) > 3; i++) {
            paths.steer(pos, step);
            collision.move(pos, step.scl(2));
            assertFalse(pos.x > 122 && pos.x < 166 && pos.y > 60 && pos.y < 196);
        }
        assertTrue(pos.dst(goal) <= 3);
    }
}
