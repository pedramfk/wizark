package se.pedramfk.games.wizark;

import com.badlogic.gdx.utils.Json;
import org.junit.Test;
import se.pedramfk.games.wizark.RunState.Upgrade;

import static org.junit.Assert.*;
import static se.pedramfk.games.wizark.RunState.Upgrade.*;

public class CampTest {
    @Test public void eachSkinChangesOnlyItsOwnSlotAndIsPaidForOnce() {
        RunState run = new RunState();
        for (Upgrade item : RunState.Shop.CAMP.stock) {
            assertNotNull(item.skinColor());
            if (run.equipped(item)) continue;
            Upgrade previous = item.isRobe() ? run.robe : run.staff;
            Upgrade retained = item.isRobe() ? run.staff : run.robe;
            run.coins = run.price(item) - 1;
            assertFalse(run.buy(item));
            assertTrue(run.equipped(previous));
            run.coins++;
            assertTrue(run.buy(item));
            assertEquals(0, run.coins);
            assertTrue(run.equipped(item));
            assertTrue(run.equipped(retained));
            assertFalse(run.buy(item));
            assertTrue(run.buy(previous));
            assertTrue(run.buy(item));
            assertEquals(0, run.coins);
        }
    }

    @Test public void aSavedOutfitRetainsEquippedAndUnequippedItems() {
        RunState run = new RunState();
        run.coins = 2000;
        assertTrue(run.buy(CINDER));
        assertTrue(run.buy(GLACIER));
        assertTrue(run.buy(AURORA));
        Json json = new Json();
        json.setUsePrototypes(false);
        RunState loaded = json.fromJson(RunState.class, json.toJson(run));
        loaded.restoreProgress();
        assertSame(AURORA, loaded.robe);
        assertSame(GLACIER, loaded.staff);
        assertEquals(0, loaded.price(CINDER));
        assertFalse(loaded.has(NOVA));
    }

    @Test public void preExpansionRanksStillBuyAndEquipNewSkins() {
        // The original save format ends after the Void staff at index 26.
        String old = "{robe:ROSE,staff:VOID,coins:900,levels:["
                + "2,0,0,0, 0,0,0,0, 0,0,0,0, 0,0,0,0, 1,0,0,0,0, 1,0,1,1,0,1]}";
        RunState run = new Json().fromJson(RunState.class, old);
        run.restoreProgress();
        assertEquals(2, run.level(POWER));
        assertEquals(1, run.level(CHANNEL));
        assertTrue(run.buy(CINDER));
        assertTrue(run.buy(NOVA));
        assertSame(CINDER, run.robe);
        assertSame(NOVA, run.staff);
        assertEquals(0, run.price(ROSE));
        assertEquals(0, run.price(VOID));
    }
}
