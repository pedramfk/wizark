package se.pedramfk.games.wizark;

import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Json;
import org.junit.Test;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import java.util.Random;

import static org.junit.Assert.*;
import static se.pedramfk.games.wizark.Ability.*;
import static se.pedramfk.games.wizark.GroveArt.Icon.ARROW;
import static se.pedramfk.games.wizark.GroveArt.Icon.BRIAR;

public class TempestTest {
    private Battle battle;
    private Fighter caster, partner;

    private void start(boolean duel) {
        CollisionMap map = new CollisionMap(new TiledMap(), 1024, 1024);
        RunState first = new RunState();
        first.hero = Hero.TEMPEST;
        battle = new Battle(map, new GrovePaths(map), new GroveSound(), 400, 512,
                first, RunState.partner(), duel);
        caster = battle.fighters[0];
        partner = battle.fighters[1];
        partner.pos.set(550, 512);
        battle.countdown = 0;
        first.mode = RunState.Mode.PLAYING;
        first.remaining = 5;
    }

    private Battle.Foe enemy(float dx, float dy) {
        Battle.Foe foe = new Battle.Foe(BRIAR, caster.pos.cpy().add(dx, dy), 500);
        foe.summon = 0;
        battle.foes.add(foe);
        return foe;
    }

    private void ticks(int count) {
        for (int i = 0; i < count; i++) battle.update(0.02f);
    }

    @Test public void arcChainsOnlyOnceAndCannotHitATeammate() {
        start(false);
        Battle.Foe first = enemy(40, 0), second = enemy(40, 50), third = enemy(40, 90);
        enemy(40, 25).summon = 2;
        partner.pos.set(caster.pos).add(12, 0);
        assertTrue(caster.cast(BOLT, Vector2.X));
        assertEquals(93, caster.run.mana, 0.001f);
        ticks(4);
        assertEquals(483, first.health);
        assertEquals(494, second.health);
        assertEquals(500, third.health);
        assertEquals(100, partner.run.health);
        assertTrue(battle.shots.isEmpty());
    }

    private void fireArcWithRolls(int... rolls) {
        Random original = MathUtils.random;
        try {
            MathUtils.random = new Random() {
                int index;
                @Override public int nextInt(int bound) {
                    return bound == 100 ? rolls[index++] : super.nextInt(bound);
                }
            };
            assertTrue(caster.cast(BOLT, Vector2.X));
            ticks(20);
        } finally {
            MathUtils.random = original;
        }
    }

    @Test public void repulseRollsSeparatelyForArcAndChainAtEachRank() {
        int[] chances = {20, 35, 50};
        for (int rank = 1; rank <= 3; rank++) {
            start(false);
            caster.run.sigils = 3;
            for (int i = 0; i < rank; i++) assertTrue(caster.run.buy(Upgrade.REPULSE));
            Battle.Foe first = enemy(50, 0), second = enemy(100, 0);
            first.stun = second.stun = 2;
            int chance = chances[rank - 1];
            fireArcWithRolls(chance - 1, chance);
            assertEquals(466, first.pos.x, 0.001f);
            assertEquals(504, second.pos.x, 0.001f);
            fireArcWithRolls(chance, chance - 1);
            assertEquals(470, first.pos.x, 0.001f);
            assertEquals(520, second.pos.x, 0.001f);
            assertEquals(466, first.health);
            assertEquals(488, second.health);
        }
    }

    @Test public void repulseRespectsWallsRootsAndBossResistance() {
        start(false);
        caster.run.sigils = 1;
        assertTrue(caster.run.buy(Upgrade.REPULSE));
        Battle.Foe first = enemy(50, 0);
        Battle.Foe boss = new Battle.Foe(BRIAR, new Vector2(510, 512), 500, true);
        battle.foes.add(boss);
        boss.summon = 0;
        boss.stun = first.stun = 2;
        battle.collisions.addWall(new Rectangle(466, 490, 8, 40));
        fireArcWithRolls(0, 0);
        assertEquals(460, first.pos.x, 0.001f);
        assertEquals(516, boss.pos.x, 0.001f);
        boss.rootTime = 1;
        fireArcWithRolls(0);
        assertEquals(516, boss.pos.x, 0.001f);
    }

    @Test public void repulseOnlyMovesADuelOpponentOnSuccessfulHits() {
        start(true);
        caster.run.sigils = 1;
        assertTrue(caster.run.buy(Upgrade.REPULSE));
        partner.dodging = true;
        fireArcWithRolls();
        assertEquals(550, partner.pos.x, 0.001f);
        partner.dodging = false;
        fireArcWithRolls(0);
        assertEquals(556, partner.pos.x, 0.001f);
    }

    @Test public void surgeHitsOnceAlongTheTraversedPathWithALongerCooldown() {
        start(false);
        Battle.Foe along = enemy(48, 0), beyond = enemy(155, 0), aside = enemy(50, 60);
        assertTrue(caster.cast(DASH, Vector2.X));
        assertEquals(2.4f, caster.run.cooldown(DASH), 0.001f);
        assertEquals(1.8f, partner.run.duration(DASH), 0.001f);
        caster.moveHero(490, 512, true, Vector2.X, false);
        for (int i = 0; i < 20; i++) caster.advanceSpells(0.03f);
        assertEquals(489, along.health);
        assertEquals(0, along.rootTime, 0);
        assertEquals(500, beyond.health);
        assertEquals(500, aside.health);
        assertFalse(caster.cast(DASH, Vector2.X));
    }

    private void surge(int rank) {
        caster.run.coins = 500;
        for (int i = 0; i < rank; i++) assertTrue(caster.run.buy(Upgrade.BURN));
        assertTrue(caster.cast(DASH, Vector2.X));
        caster.moveHero(490, 512, true, Vector2.X, false);
        caster.advanceSpells(0.28f);
    }

    @Test public void burnWidensAlongSurgeAndFadesOnTargetsThatMoveAway() {
        for (int rank = 1; rank <= 3; rank++) {
            start(false);
            Battle.Foe core = enemy(45, 26), middle = enemy(45, 36), outer = enemy(45, 46);
            Battle.Foe behind = enemy(-36, 0), ahead = enemy(136, 0), outside = enemy(45, 48);
            surge(rank);
            assertEquals(11 + (rank - 1) * 10, caster.tempest.burnRadius);
            assertEquals(0, core.rootTime, 0);
            assertEquals(489, core.health);
            for (Battle.Foe foe : battle.foes) if (foe != core) assertEquals(500, foe.health);
            core.pos.set(850, 700);
            caster.advanceSpells(0.25f);
            assertEquals(489, core.health);
            caster.advanceSpells(0.25f);
            int damage = rank + 2;
            assertEquals(489 - damage, core.health);
            assertEquals(rank >= 2 ? 500 - damage : 500, middle.health);
            assertEquals(rank == 3 ? 500 - damage : 500, outer.health);
            assertEquals(middle.health, behind.health);
            assertEquals(outer.health, ahead.health);
            assertEquals(500, outside.health);
            int hp = core.health;
            for (int tick = damage - 1; tick > 0; tick--) {
                caster.advanceSpells(0.5f);
                hp -= tick;
                assertEquals(hp, core.health);
            }
            assertTrue(caster.tempest.burns.isEmpty());
            caster.advanceSpells(2);
            assertEquals(hp, core.health);
            assertEquals(new Vector2(850, 700), core.pos);
        }
    }

    @Test public void burnHitsBossesAndCreditsKillsButSkipsAlliesAndSummons() {
        start(false);
        Battle.Foe target = enemy(20, 0), spawning = enemy(60, 0);
        target.health = 14;
        spawning.summon = 1;
        Battle.Foe boss = new Battle.Foe(GroveArt.Icon.SUN_SCORPION, caster.pos.cpy().add(65, 0), 500, true);
        boss.summon = 0;
        battle.foes.add(boss);
        partner.pos.set(445, 512);
        surge(1);
        assertEquals(3, target.health);
        assertEquals(0, boss.rootTime, 0);
        caster.advanceSpells(1.5f);
        assertEquals(483, boss.health);
        assertEquals(483, battle.run.bossHealth);
        assertEquals(0, target.health);
        assertEquals(1, caster.run.kills);
        assertEquals(4, battle.run.remaining);
        assertEquals(500, spawning.health);
        assertEquals(partner.run.maxHealth, partner.run.health);
    }

    @Test public void repeatedSurgeRefreshesBurnWithoutStackingOrDelayingTheNextTick() {
        start(false);
        Battle.Foe target = enemy(45, 0);
        surge(1);
        caster.advanceSpells(0.75f);
        caster.tempest.startSurge();
        caster.pos.set(400, 512);
        caster.advanceSpells(0.28f);
        assertEquals(1, caster.tempest.burns.size());
        assertEquals(473, target.health);
        caster.advanceSpells(0.48f);
        assertEquals(470, target.health);
        caster.resetSpells();
        caster.advanceSpells(2);
        assertEquals(470, target.health);
        assertTrue(caster.tempest.burns.isEmpty());
    }

    @Test public void burnRespectsDodgeAndAegisInBothPartsOfTheSurgePath() {
        for (int y : new int[]{512, 542}) for (int defense = 0; defense < 3; defense++) {
            start(true);
            partner.pos.set(445, y);
            partner.dodging = defense == 1;
            if (defense == 2) partner.run.grantDuelUpgrade(Upgrade.AEGIS);
            surge(2);
            int hp = defense == 0 && y == 512 ? 109 : 120;
            assertEquals(hp, partner.run.health);
            assertEquals(0, partner.run.rootTime, 0);
            assertEquals(defense == 2, partner.run.shieldCooldown > 0);
            partner.dodging = false;
            ticks(25);
            assertEquals(defense == 0 ? hp - 4 : hp, partner.run.health);
            assertTrue(partner.cast(DASH, Vector2.X));
            assertTrue(partner.hurt(1, caster));
            ticks(100);
            assertEquals(defense == 0 ? hp - 11 : hp - 1, partner.run.health);
        }
    }

    @Test public void surgeWithoutBurnNeverStartsDamageTicks() {
        start(true);
        partner.pos.set(450, 512);
        surge(0);
        ticks(150);
        assertEquals(109, partner.run.health);
        assertTrue(caster.tempest.burns.isEmpty());
    }

    @Test public void afterglowProtectsOnlyTheSurgeCaster() {
        start(false);
        caster.run.coins = 100;
        assertTrue(caster.run.buy(Upgrade.AFTERGLOW));
        assertTrue(caster.cast(DASH, Vector2.X));
        caster.moveHero(490, 512, true, Vector2.X, false);
        caster.moveHero(500, 512, false, Vector2.X, false);
        assertFalse(caster.hurt(10));
        assertTrue(partner.hurt(10));
        ticks(8);
        assertTrue(caster.hurt(10));
    }

    @Test public void novaClearsIncomingFireAndStunsInFrontButLeavesBackExposed() {
        start(false);
        Battle.Foe ahead = enemy(132, 0), behind = enemy(-55, 0);
        battle.shots.add(new Battle.Shot(ahead.pos, Vector2.X, 10, ARROW));
        battle.shots.add(new Battle.Shot(behind.pos, Vector2.X, 10, ARROW));
        assertTrue(caster.cast(SLAM, Vector2.X));
        caster.advanceSpells(0.23f);
        assertEquals(464, ahead.health);
        assertTrue(ahead.stun > 0);
        assertEquals(500, behind.health);
        assertEquals(1, battle.shots.size());
        assertEquals(behind.pos, battle.shots.get(0).pos);
        assertTrue(caster.slamRadius() < partner.slamRadius());
    }

    @Test public void stormWaitsForReleaseAndStrikesTheSelectedGroundWithoutRetargeting() {
        start(false);
        Battle.Foe near = enemy(50, 0), far = enemy(230, 0);
        Tempest spell = caster.tempest;
        spell.steer(Vector2.X, 0.02f);
        assertEquals(near.pos, spell.center);
        spell.input.set(0.5f, 0);
        for (int i = 0; i < 40; i++) {
            spell.steer(Vector2.X, 0.02f);
            caster.advanceSpells(0.02f);
        }
        Vector2 selected = spell.center.cpy();
        assertEquals(618, selected.x, 0.01f);
        spell.input.setZero();
        spell.steer(Vector2.Y, 0.1f);
        assertEquals(selected, spell.center);
        assertTrue(spell.aiming);
        assertFalse(spell.active());
        assertEquals(100, caster.run.mana, 0);
        assertEquals(0, caster.run.cooldown(BEAM), 0);
        assertTrue(caster.cast(BEAM, Vector2.X));
        assertFalse(spell.aiming);
        assertEquals(58, caster.run.mana, 0);
        assertEquals(caster.run.duration(BEAM), caster.run.cooldown(BEAM), 0);
        caster.advanceSpells(0.3f);
        assertEquals(500, far.health);
        for (int i = 0; i < 50; i++) caster.advanceSpells(0.02f);
        assertEquals(selected, spell.center);
        assertEquals(500, near.health);
        assertEquals(428, far.health);
    }

    @Test public void stormAimStaysInRangeOnScreenAndInsideTheMap() {
        start(false);
        Tempest spell = caster.tempest;
        spell.input.set(Vector2.Y);
        spell.steer(Vector2.X, 1);
        assertEquals(Tempest.REACH, caster.pos.dst(spell.center), 0.01f);
        SharedView view = new SharedView();
        view.frame(battle.fighters, 736, 520, 1024, 1024, 0.02f);
        assertTrue(spell.center.y + spell.radius() < view.y + 520 * view.zoom * 0.32f);
        assertTrue(caster.pos.y > view.y - 520 * view.zoom * 0.30f);
        caster.pos.y = 990;
        spell.steer(Vector2.Y, 1);
        assertTrue(spell.center.y <= 1024 && spell.center.y > 990);
        battle.openShop(partner, Shop.SUPPLIES);
        assertFalse(spell.aiming);
        assertFalse(spell.active());
        assertEquals(100, caster.run.mana, 0);
        assertEquals(0, caster.run.cooldown(BEAM), 0);
    }

    @Test public void threeStormPulsesMatchBeamDamageForEqualManaAgainstAStationaryTarget() {
        start(false);
        Battle.Foe target = enemy(180, 0);
        Battle.Foe outside = enemy(180, 130);
        assertTrue(caster.cast(BEAM, Vector2.X));
        caster.advanceSpells(0.29f);
        assertEquals(500, target.health);
        assertTrue(caster.tempest.warning > 0);
        for (int i = 0; i < 60; i++) caster.advanceSpells(0.02f);
        assertEquals(428, target.health);
        assertEquals(500, outside.health);
        assertFalse(caster.tempest.active());
        assertTrue(partner.cast(BEAM, Vector2.X));
        partner.advanceSpells(0.2f);
        assertEquals(356, target.health);
        assertEquals(caster.run.mana, partner.run.mana, 0);
        assertEquals(caster.run.duration(BEAM), partner.run.duration(BEAM), 0);
        assertEquals(100, partner.run.health);
    }

    @Test public void fountainAddsStormStrikesAtTheOriginalCadenceAndBoostsEachHit() {
        for (int rank = 1; rank <= 3; rank++) {
            start(false);
            caster.run.coins = 1000;
            for (int i = 0; i < rank; i++) {
                assertTrue(caster.run.buy(Upgrade.DOWNPOUR));
                assertTrue(caster.run.buy(Upgrade.THUNDER));
            }
            Battle.Foe target = enemy(120, 0);
            assertTrue(caster.cast(BEAM, Vector2.X));
            caster.advanceSpells(Tempest.WARNING);
            int damage = Math.round(24 * (1 + 0.1f * rank));
            for (int hit = 1; hit <= 3 + rank; hit++) {
                assertEquals(500 - hit * damage, target.health);
                caster.advanceSpells(Tempest.INTERVAL);
            }
            assertEquals(500 - (3 + rank) * damage, target.health);
            assertFalse(caster.tempest.active());
        }
    }

    @Test public void horizonExtendsPlacementAndHailStillSlowsAtHalfStrengthOnBosses() {
        start(false);
        caster.run.coins = 2000;
        caster.run.sigils = 1;
        Tempest spell = caster.tempest;
        spell.input.set(Vector2.X);
        for (int bonus : new int[]{25, 40, 55}) {
            assertTrue(caster.run.buy(Upgrade.HORIZON));
            assertTrue(caster.run.buy(Upgrade.BURN));
            spell.steer(Vector2.X, 2);
            assertEquals(Tempest.REACH + bonus, caster.pos.dst(spell.center), 0.01f);
        }
        Battle.Foe target = enemy(spell.reach(), 0);
        Battle.Foe boss = new Battle.Foe(BRIAR, target.pos.cpy(), 500, true);
        boss.summon = 0;
        battle.foes.add(boss);
        assertTrue(caster.run.buy(Upgrade.FROST_BEAM));
        assertTrue(caster.run.buy(Upgrade.CHANNEL));
        assertTrue(caster.run.buy(Upgrade.THUNDER));
        assertTrue(caster.cast(BEAM, Vector2.X));
        caster.advanceSpells(Tempest.WARNING);
        assertEquals(467, target.health);
        assertEquals(0, target.rootTime, 0);
        assertEquals(0.2f, target.slowAmount, 0.001f);
        assertEquals(0.1f, boss.slowAmount, 0.001f);
        assertEquals(2, target.slowTime, 0);
    }

    @Test public void duelStormDoesNotApplySurgeBurn() {
        start(true);
        caster.run.coins = 300;
        assertTrue(caster.run.buy(Upgrade.DOWNPOUR));
        assertTrue(caster.run.buy(Upgrade.BURN));
        assertTrue(caster.run.buy(Upgrade.THUNDER));
        assertTrue(caster.cast(BEAM, Vector2.X));
        partner.dodging = true;
        ticks(17);
        assertEquals(120, partner.run.health);
        assertEquals(1, partner.run.speedMultiplier(), 0);
        partner.dodging = false;
        ticks(18);
        assertEquals(108, partner.run.health);
        assertTrue(caster.tempest.burns.isEmpty());
        assertEquals(1, partner.run.speedMultiplier(), 0);
    }

    @Test public void stormIsDodgeableAndCannotFollowTheOtherPlayer() {
        start(true);
        assertEquals(120, caster.run.health);
        assertEquals(120, partner.run.health);
        assertTrue(caster.cast(BEAM, Vector2.X));
        assertEquals(partner.pos, caster.tempest.center);
        ticks(17);
        assertEquals(95, partner.run.health);
        partner.pos.y += 125;
        ticks(45);
        assertEquals(95, partner.run.health);
        assertFalse(caster.tempest.active());
        assertEquals(120, caster.run.health);
    }

    @Test public void stormUsesSpireAndSentinelUpgradesAndClearsWhenDowned() {
        start(false);
        Battle.Foe target = enemy(110, 0);
        caster.run.coins = 500;
        caster.run.sigils = 1;
        assertTrue(caster.run.buy(Upgrade.CHANNEL));
        assertTrue(caster.run.buy(Upgrade.CONDUIT));
        assertTrue(caster.run.buy(Upgrade.FROST_BEAM));
        caster.moveHero(400, 512, false, Vector2.X, true);
        assertTrue(caster.cast(BEAM, Vector2.X));
        caster.advanceSpells(0.33f);
        assertEquals(470, target.health);
        assertEquals(0.2f, target.slowAmount, 0.001f);
        assertEquals(64, caster.run.mana, 0);
        assertEquals(0, caster.run.channelTime, 0);
        assertTrue(caster.hurt(999));
        caster.advanceSpells(0.4f);
        assertFalse(caster.tempest.active());
        assertEquals(470, target.health);
    }

    @Test public void eachPlayerKeepsTheirHeroAndLegacyRunsDefaultToWizard() {
        Json json = new Json();
        json.setTypeName(null);
        json.setUsePrototypes(false);
        assertSame(Hero.WIZARD, json.fromJson(RunState.class, "{wave:2}").hero);
        start(false);
        battle.treasure = new GroveTreasure(new TiledMap());
        String encoded = json.toJson(GroveSave.Checkpoint.capture(battle));
        GroveSave.Checkpoint loaded = json.fromJson(GroveSave.Checkpoint.class, encoded);
        assertSame(Hero.TEMPEST, loaded.run.hero);
        assertSame(Hero.WIZARD, loaded.partner.hero);
        assertEquals("Storm", BEAM.title(loaded.run));
        assertEquals("Beam", BEAM.title(loaded.partner));
    }
}
