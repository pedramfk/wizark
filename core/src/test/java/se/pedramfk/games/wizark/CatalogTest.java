package se.pedramfk.games.wizark;

import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import org.junit.Test;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;
import static se.pedramfk.games.wizark.Upgrade.*;

public class CatalogTest {
    @Test public void allItemsAreReachableInTheRightShopAndHaveValidCards() {
        Set<Upgrade> seen = EnumSet.noneOf(Upgrade.class);
        for (Shop shop : Shop.values()) {
            if (shop != Shop.SUPPLIES) assertSame(shop, Shop.forLandmark(shop.landmark));
            assertFalse(shop.name(), shop.stock().isEmpty());
            for (int i = 0; i < shop.stock().size(); i++) {
                Upgrade item = shop.stock().get(i);
                assertTrue(item.name(), seen.add(item));
                assertSame(shop, item.shop);
                assertTrue(i >= shop.pageStart(i) && i < shop.pageStart(i) + shop.visibleCount(i));
                assertEquals(shop.format == Shop.Format.OUTFITS, item.isSkin());
                if (!item.isSkin()) assertNotNull(item.icon);
                assertEquals(0, item.effect(0));
                for (int rank = 0; rank <= item.maxLevel; rank++) {
                    assertTrue(item.price(rank) >= 0);
                    String text = item.describe(rank, "R");
                    assertFalse(text, text.contains("#") || text.contains("{"));
                }
            }
        }
        assertEquals(EnumSet.allOf(Upgrade.class), seen);
        assertNull(Shop.forLandmark("waygate"));
    }

    @Test public void completionRequiresEveryRankAndOwnedOutfitAndSurvivesReload() {
        RunState run = new RunState();
        run.coins = run.sigils = 100000;
        for (Shop shop : Shop.values()) {
            assertFalse(shop.complete(run));
            for (Upgrade item : shop.stock()) {
                while (run.level(item) < item.maxLevel) {
                    assertFalse(shop.complete(run));
                    assertTrue(run.buy(item));
                }
            }
            assertTrue(shop.complete(run));
        }
        assertTrue(run.buy(CLOAK));
        assertTrue(Shop.CAMP.complete(run));

        Json json = new Json();
        json.setUsePrototypes(false);
        RunState loaded = json.fromJson(RunState.class, json.toJson(run));
        loaded.restoreProgress();
        for (Shop shop : Shop.values()) assertTrue(shop.complete(loaded));
    }

    @Test public void spellsHaveIndependentInputsAndValidCooldownsAtEveryRank() {
        Set<Gamepad.Action> actions = EnumSet.noneOf(Gamepad.Action.class);
        Set<Gamepad.Button> buttons = EnumSet.noneOf(Gamepad.Button.class);
        Set<Integer> keys = new HashSet<>();
        for (Gamepad.Action action : Gamepad.ACTIONS) assertTrue(action.name(), buttons.add(action.defaultButton));
        for (Ability spell : Ability.ALL) {
            assertTrue(actions.add(spell.action));
            if (spell.alternate != null) assertTrue(actions.add(spell.alternate));
            assertTrue(keys.add(spell.primaryKey));
            assertTrue(keys.add(spell.partnerKey));
        }
        RunState run = new RunState();
        run.coins = run.sigils = 100000;
        for (Upgrade item : values()) {
            if (item.isSkin()) continue;
            for (int rank = 1; rank <= item.maxLevel; rank++) {
                assertTrue(item.name(), run.buy(item));
                assertEquals(item.effect(rank), run.effect(item));
                for (Ability spell : Ability.ALL) {
                    assertTrue(spell.name(), run.duration(spell) > 0);
                    assertTrue(spell.name(), run.cost(spell) >= 0);
                }
            }
            assertFalse(run.buy(item));
        }
    }

    @Test public void legacySpireSaveMigratesToNamedRanksAndTimers() {
        Json json = new Json();
        json.setTypeName(null);
        json.setUsePrototypes(false);
        int[] levels = new int[34];
        levels[17] = 2;  // Quake predates the Spire in the original save order.
        levels[21] = levels[24] = levels[30] = 1;
        levels[31] = 2;
        levels[32] = 1;
        levels[33] = 3;
        String old = "{levels:" + json.toJson(levels) + ",cooldowns:[0,0.5,0,3.5]}";
        RunState run = json.fromJson(RunState.class, old);
        run.restoreProgress();
        assertEquals(2, run.level(QUAKE));
        assertTrue(run.has(NOVA));
        assertEquals(30, run.cost(Ability.BEAM));
        //assertEquals(15, run.effect(SHOCKWAVE));
        String saved = json.toJson(run);
        JsonValue data = new JsonReader().parse(saved).get("loadout");
        assertEquals(3, data.get("ranks").getInt("FROST_BEAM"));
        assertEquals(3.5f, data.get("timers").getFloat("BEAM"), 0);
        RunState loaded = json.fromJson(RunState.class, saved);
        loaded.restoreProgress();
        assertEquals(2, loaded.level(CONDUIT));
        assertEquals(0.5f, loaded.cooldown(Ability.DASH), 0);
        assertFalse(loaded.has(CHANNEL));
    }

    @Test public void buyingCooldownUpgradesPreservesRechargeProgress() {
        RunState run = new RunState();
        run.coins = 500;
        assertTrue(run.cast(Ability.DASH));
        run.advance(run.duration(Ability.DASH) / 2);
        assertTrue(run.buy(HASTE));
        assertTrue(run.buy(WIND));
        assertEquals(run.duration(Ability.DASH) / 2, run.cooldown(Ability.DASH), 0.0001f);
    }
}
