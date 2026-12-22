package se.pedramfk.games.wizark;

import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.math.Vector2;
import org.junit.Test;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;

import java.util.HashSet;

import static org.junit.Assert.*;
import static se.pedramfk.games.wizark.Ability.*;
import static se.pedramfk.games.wizark.GroveArt.Icon.HEALTH;
import static se.pedramfk.games.wizark.GroveArt.Icon.MANA;
import static se.pedramfk.games.wizark.Upgrade.*;

public class DuelSeriesTest {
    private Battle start(DuelSeries series) {
        return start(series, series.build(0), series.build(1));
    }

    private Battle start(DuelSeries series, RunState first, RunState second) {
        CollisionMap walls = new CollisionMap(new TiledMap(), 1024, 1024);
        Battle battle = new Battle(walls, new GrovePaths(walls), new GroveSound(), 380, 512,
                first, second, true);
        battle.series = series;
        battle.mirror = new MirrorOpponent();
        battle.fighters[1].pos.set(620, 512);
        battle.countdown = 0;
        return battle;
    }

    @Test public void bothSidesCanTakeTheSameCardAndCombatStateResets() {
        DuelSeries series = new DuelSeries(Hero.TEMPEST, Hero.TEMPEST);
        Battle battle = start(series);
        assertTrue(battle.run.cast(Ability.BEAM));
        battle.run.healthPotions = 0;
        battle.run.health = 7;
        battle.fighters[1].run.health = 0;
        battle.update(0.01f);
        battle.update(0.01f);
        assertEquals(1, series.wins);
        assertEquals(4, series.choices.size());
        Upgrade pick = series.cpuPick;
        assertFalse(series.choose(-1));
        assertFalse(series.choose(4));
        assertTrue(series.choose(series.choices.indexOf(pick)));
        assertFalse(series.choose(0));

        Battle next = start(series);
        assertEquals(2, series.round());
        for (Fighter fighter : next.fighters) {
            RunState run = fighter.run;
            assertEquals(1, run.level(pick));
            assertEquals(120 + run.effect(Upgrade.HEART), run.health);
            assertEquals(100 + run.effect(Upgrade.FOCUS), run.mana, 0);
            assertEquals(18 + run.effect(Upgrade.POWER), run.damage);
            assertEquals(1 + run.effect(SATCHEL), run.healthPotions);
            assertEquals(1 + run.effect(SATCHEL), run.manaPotions);
            assertEquals(0, run.cooldown(Ability.BEAM), 0);
            assertEquals(0, run.coins);
            assertEquals(0, run.sigils);
        }
        next.run.health = next.fighters[1].run.health = 0;
        next.update(0.01f);
        assertEquals(1, series.wins);
        assertEquals(0, series.losses);
        assertEquals(4, series.choices.size());
    }

    @Test public void everyCompatibleAbilityExceptPhoenixAndLeapCanBeDrafted() {
        for (Hero hero : Hero.values()) {
            RunState run = new DuelSeries(hero, hero).build(0);
            assertFalse(DuelSeries.canPick(run, SUSTAIN));
            assertTrue(DuelSeries.canPick(run, CHANNEL));
            run.grantDuelUpgrade(CHANNEL);
            for (Upgrade item : Upgrade.values()) {
                boolean eligible = !item.isSkin() && item.availableTo(hero) && item != PHOENIX && item != LEAP;
                assertEquals(hero + " " + item, eligible, DuelSeries.canPick(run, item));
                if (!eligible) continue;
                while (run.level(item) < item.maxLevel) run.grantDuelUpgrade(item);
                assertFalse(DuelSeries.canPick(run, item));
            }
        }
    }

    @Test public void duelCardsShowTheDuelStatsAndLeaveCampaignRanksAlone() {
        RunState run = new DuelSeries(Hero.WIZARD, Hero.PYRE).build(0);
        run.grantDuelUpgrade(POWER);
        run.grantDuelUpgrade(HEART);
        assertEquals(20, run.damage);
        assertEquals(18, run.effect(HEART));
        assertEquals("+2 spell damage", POWER.describe(run.hero, 1, "R", true));
        assertEquals("+3 spell damage", POWER.describe(run.hero, 1, "R"));
        assertEquals(25, HEART.effect(1));
        assertEquals(75, PRISM.effect(3));
        assertEquals("Wider Storm, +36% damage", PRISM.describe(Hero.TEMPEST, 2, "R", true));
    }

    @Test public void fullyUpgradedOpeningHitsLeaveRoomToRespond() {
        for (Hero hero : Hero.ALL) {
            Battle battle = start(new DuelSeries(hero, Hero.WIZARD));
            Fighter caster = battle.fighters[0], rival = battle.fighters[1];
            for (Upgrade item : new Upgrade[]{POWER, PRISM, CHANNEL, THUNDER, FLARE, FUEL}) {
                while (DuelSeries.canPick(caster.run, item)) caster.run.grantDuelUpgrade(item);
            }
            assertEquals(30, caster.run.damage);
            assertEquals(120, rival.run.health);
            if (caster.pyre != null) {
                for (int i = 0; i < caster.pyre.capacity(); i++) caster.pyre.stoke();
            }
            assertTrue(caster.cast(BEAM, Vector2.X));
            caster.advanceSpells(0.33f);
            assertTrue(hero.name(), rival.alive() && rival.run.health < rival.run.maxHealth);
            if (hero == Hero.PYRE) assertEquals(7, rival.run.health);
        }
    }

    @Test public void openingHeatHealthAndShieldApplyOnEitherSide() {
        DuelSeries series = new DuelSeries(Hero.PYRE, Hero.PYRE);
        RunState first = series.build(0), second = series.build(1);
        for (RunState run : new RunState[]{first, second}) {
            run.grantDuelUpgrade(FUEL);
            run.grantDuelUpgrade(FUEL);
            run.grantDuelUpgrade(AEGIS);
            for (int i = 0; i < HEART.maxLevel; i++) run.grantDuelUpgrade(HEART);
        }
        Battle battle = start(series, first, second);
        for (Fighter fighter : battle.fighters) {
            assertEquals(192, fighter.run.health);
            assertEquals(2, fighter.pyre.heat);
            assertEquals(5, fighter.pyre.capacity());
            assertTrue(fighter.hurt(10));
            fighter.run.advance(1.5f);
            assertFalse(fighter.hurt(10));
            fighter.run.advance(0.31f);
            assertTrue(fighter.hurt(10));
        }
    }

    @Test public void sunrayUsesDuelTickDamageAndRespectsHitImmunity() {
        Battle battle = start(new DuelSeries(Hero.WIZARD, Hero.DRUID));
        Fighter caster = battle.fighters[0], rival = battle.fighters[1];
        caster.run.grantDuelUpgrade(CHANNEL);
        caster.moveHero(caster.pos.x, caster.pos.y, false, Vector2.X, true);
        assertTrue(caster.cast(BEAM, Vector2.X));
        battle.update(0.17f);
        assertEquals(75, rival.run.health);
        battle.update(Ability.CHANNEL_INTERVAL);
        assertEquals(75, rival.run.health);
        battle.update(Ability.CHANNEL_INTERVAL);
        assertEquals(61, rival.run.health);
    }

    @Test public void forkCannotReplaceASimultaneousDirectHitWithSideDamage() {
        Battle battle = start(new DuelSeries(Hero.WIZARD, Hero.PYRE));
        Fighter caster = battle.fighters[0], rival = battle.fighters[1];
        caster.run.grantDuelUpgrade(FORK);
        rival.pos.set(caster.pos).add(30, 0);
        assertTrue(caster.cast(BOLT, Vector2.X));
        assertEquals(3, battle.shots.size());
        battle.update(0.08f);
        assertTrue(battle.shots.isEmpty());
        assertEquals(120 - caster.run.damage, rival.run.health);
    }

    @Test public void onlyDamagingRivalHitsTriggerKillBonusesAndReaperForEitherSide() {
        for (int i = 0; i < 2; i++) {
            Battle battle = start(new DuelSeries(Hero.WIZARD, Hero.TEMPEST));
            Fighter attacker = battle.fighters[i], victim = battle.other(attacker);
            RunState run = attacker.run;
            for (Upgrade item : new Upgrade[]{LIFE, FLOW, RUSH, EXECUTE}) run.grantDuelUpgrade(item);
            run.health = 60;
            victim.run.health = 36;
            assertTrue(run.cast(BEAM));
            float initial = run.cooldown(BEAM);
            victim.dodging = true;
            assertFalse(victim.hurt(20, attacker));
            assertEquals(60, run.health);
            assertEquals(0, run.bloodRush, 0);
            assertEquals(initial, run.cooldown(BEAM), 0);
            victim.dodging = false;
            assertTrue(victim.hurt(20, attacker));
            assertEquals(13, victim.run.health);
            assertEquals(61, run.health);
            assertEquals(1.15f, run.speedMultiplier(), 0.001f);
            assertEquals(initial - 0.2f, run.cooldown(BEAM), 0.001f);
            victim.run.advance(0.35f);
            assertTrue(victim.hurt(1, attacker));
            assertEquals(61, run.health);
            assertEquals(initial - 0.2f, run.cooldown(BEAM), 0.001f);
            assertEquals(0, run.kills);
            assertEquals(0, run.chain);
        }
    }

    @Test public void everyAimedSpellCanChillAnOpponentAndStormScalesWithPrismAndDeluge() {
        for (Hero hero : Hero.values()) {
            Battle battle = start(new DuelSeries(hero, Hero.WIZARD));
            Fighter caster = battle.fighters[0], rival = battle.fighters[1];
            for (Upgrade item : new Upgrade[]{FROST_BEAM, PRISM, CHANNEL}) caster.run.grantDuelUpgrade(item);
            assertTrue(caster.cast(BEAM, Vector2.X));
            caster.advanceSpells(0.33f);
            if (hero == Hero.TEMPEST) assertEquals(89, rival.run.health);
            assertEquals(2, rival.run.chilled, 0);
            rival.run.advance(0.7f);
            assertEquals(0.8f, rival.run.speedMultiplier(), 0.001f);
            rival.run.advance(1.31f);
            assertEquals(1, rival.run.speedMultiplier(), 0);
            assertEquals(1, caster.run.speedMultiplier(), 0);
        }
    }

    @Test public void quakeAndImpactInterruptTheRivalAndRespectBlocks() {
        Battle battle = start(new DuelSeries(Hero.WIZARD, Hero.TEMPEST));
        Fighter caster = battle.fighters[0], rival = battle.fighters[1];
        rival.pos.set(caster.pos).add(125, 0);
        caster.run.grantDuelUpgrade(QUAKE);
        assertTrue(rival.cast(BEAM, new Vector2(-1, 0)));
        assertTrue(caster.cast(SLAM, Vector2.X));
        caster.advanceSpells(0.23f);
        assertEquals(79, rival.run.health);
        assertEquals(0, rival.run.speedMultiplier(), 0);
        assertFalse(rival.cast(BOLT, Vector2.X));
        rival.advanceSpells(0.4f);
        assertFalse(rival.tempest.active());
        rival.run.advance(0.5f);
        assertTrue(rival.cast(BOLT, Vector2.X));
        caster.run.grantDuelUpgrade(RAMMING);
        assertTrue(caster.cast(DASH, Vector2.X));
        caster.moveHero(540, 512, true, Vector2.X, false);
        caster.advanceSpells(0.05f);
        assertEquals(0.3f, rival.run.stunTime, 0.001f);
        rival.run.advance(2);
        caster.run.advance(2);
        rival.run.grantDuelUpgrade(AEGIS);
        assertTrue(caster.cast(DASH, Vector2.X));
        caster.moveHero(380, 512, true, Vector2.X, false);
        caster.advanceSpells(0.05f);
        assertEquals(0, rival.run.stunTime, 0);
        assertTrue(rival.run.shieldCooldown > 0);
    }

    @Test public void dropsAreReachableLimitedAndRestoreBothFightersWithoutOverfilling() {
        Battle battle = start(new DuelSeries(Hero.WIZARD, Hero.WIZARD));
        battle.countdown = 2;
        battle.update(2);
        assertTrue(battle.drops.isEmpty());
        for (int i = 0; i < 350; i++) battle.update(0.05f);
        assertEquals(2, battle.drops.size());
        assertNotEquals(battle.drops.get(0).kind, battle.drops.get(1).kind);
        for (Battle.Drop drop : battle.drops) {
            assertTrue(drop.kind == MANA || drop.kind == HEALTH);
            assertTrue(battle.collisions.walkable(drop.pos.x, drop.pos.y));
            for (Fighter fighter : battle.fighters) {
                assertTrue(fighter.paths.reachable(drop.pos.x, drop.pos.y));
                assertTrue(fighter.pos.dst(drop.pos) >= 90);
            }
        }
        Fighter player = battle.fighters[0], cpu = battle.fighters[1];
        player.run.health = 50;
        cpu.run.mana = 10;
        for (Battle.Drop drop : battle.drops) drop.pos.set(drop.kind == HEALTH ? player.pos : cpu.pos);
        battle.update(0);
        assertEquals(80, player.run.health);
        assertEquals(70, cpu.run.mana, 0);
        assertTrue(battle.drops.isEmpty());
        battle.drops.add(new Battle.Drop(HEALTH, cpu.pos));
        battle.drops.add(new Battle.Drop(MANA, player.pos));
        battle.update(0);
        assertEquals(2, cpu.run.healthPotions);
        assertEquals(2, player.run.manaPotions);
        assertTrue(battle.drops.isEmpty());
        cpu.run.healthPotions = cpu.run.potionLimit();
        battle.drops.add(new Battle.Drop(HEALTH, cpu.pos));
        battle.update(0);
        assertEquals(1, battle.drops.size());
        cpu.run.health--;
        battle.update(0);
        assertEquals(cpu.run.maxHealth, cpu.run.health);
        assertTrue(battle.drops.isEmpty());
    }

    @Test public void cpuSeeksNearbyRestorationAndCanChargeWithImpact() {
        Battle battle = start(new DuelSeries(Hero.DRUID, Hero.WIZARD));
        Fighter cpu = battle.fighters[1];
        cpu.run.health = 60;
        battle.drops.add(new Battle.Drop(HEALTH, cpu.pos.cpy().add(130, 0)));
        battle.mirror.update(battle, false);
        assertTrue(battle.mirror.move.x > 0);
        assertEquals(0, battle.mirror.move.y, 0.001f);
        cpu.run.grantDuelUpgrade(RAMMING);
        cpu.run.time = 8;
        assertTrue(cpu.run.cast(SLAM));
        battle.fighters[0].pos.set(cpu.pos).sub(90, 0);
        battle.mirror.update(battle, false);
        assertSame(DASH, battle.mirror.spell);
        assertTrue(battle.mirror.move.x < 0);
    }

    @Test public void mixedMatchupsCanGrantExclusiveUpgradesToBothFighters() {
        for (Hero hero : Hero.values()) {
            DuelSeries series = new DuelSeries(hero, hero.next());
            RunState player = series.build(0), cpu = series.build(1);
            // Exhaust the CPU's general cards so its random pick must be exclusive.
            cpu.grantDuelUpgrade(CHANNEL);
            for (Upgrade item : Upgrade.values()) {
                if (DuelSeries.canPick(cpu, item) && !DuelSeries.heroSpecific(cpu.hero, item)) {
                    while (cpu.level(item) < item.maxLevel) cpu.grantDuelUpgrade(item);
                }
            }
            if (hero == Hero.WIZARD) player.grantDuelUpgrade(CHANNEL);
            cpu.health = 0;
            series.finishRound(player, cpu);
            assertEquals(4, series.choices.size());
            Upgrade mine = series.choices.get(0), theirs = series.cpuPick;
            assertTrue(DuelSeries.heroSpecific(player.hero, mine));
            assertTrue(DuelSeries.heroSpecific(cpu.hero, theirs));
            assertFalse(DuelSeries.canPick(player, theirs));
            assertTrue(series.choose(0));
            assertTrue(series.build(0).has(mine));
            assertFalse(series.build(0).has(theirs));
            assertTrue(series.build(1).has(theirs));
            assertFalse(series.build(1).has(mine));
        }
    }

    @Test public void maxedHeroCardsLeaveAllFourSlotsForOtherUpgrades() {
        DuelSeries series = new DuelSeries(Hero.WIZARD, Hero.TEMPEST);
        RunState player = series.build(0), cpu = series.build(1);
        for (Upgrade item : new Upgrade[]{REACH, QUICK_BEAM, FLARE, CHANNEL, SUSTAIN}) {
            for (int i = 0; i < item.maxLevel; i++) player.grantDuelUpgrade(item);
        }
        cpu.health = 0;
        series.finishRound(player, cpu);
        assertEquals(4, series.choices.size());
        for (Upgrade item : series.choices) assertFalse(DuelSeries.heroSpecific(player.hero, item));
    }

    @Test public void everyMatchupOffersFourDistinctUsableCardsUntilThePoolRunsOut() {
        for (Hero player : Hero.values()) {
            for (Hero cpu : Hero.values()) {
                DuelSeries series = new DuelSeries(player, cpu);
                for (int round = 1; round <= 100; round++) {
                    RunState first = series.build(0), second = series.build(1);
                    first.health = 0;
                    series.finishRound(first, second);
                    assertEquals(round, series.losses);
                    if (series.choices.isEmpty()) {
                        assertTrue(round > 10);
                        assertNull(series.cpuPick);
                        break;
                    }
                    assertTrue(round < 100);
                    assertEquals(4, series.choices.size());
                    assertEquals(4, new HashSet<>(series.choices).size());
                    for (Upgrade item : series.choices) {
                        assertTrue(DuelSeries.canPick(first, item));
                        assertTrue(item.availableTo(player));
                        assertTrue(first.level(item) < item.maxLevel);
                        assertFalse(item.isSkin());
                    }
                    Upgrade rival = series.cpuPick;
                    assertTrue(DuelSeries.canPick(second, rival));
                    assertTrue(rival.availableTo(cpu));
                    assertTrue(second.level(rival) < rival.maxLevel);
                    int index = (series.choices.indexOf(rival) + 1) % 4;
                    Upgrade mine = series.choices.get(index);
                    assertTrue(series.choose(index));
                    RunState me = series.build(0), opponent = series.build(1);
                    assertEquals(first.level(mine) + 1, me.level(mine));
                    assertEquals(first.level(rival), me.level(rival));
                    assertEquals(second.level(rival) + 1, opponent.level(rival));
                    assertEquals(second.level(mine), opponent.level(mine));
                }
            }
        }
    }
}
