package se.pedramfk.games.wizark;

import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonValue;

/** Per-wizard ranks and cooldowns. Only enum names cross the save boundary. */
final class Loadout implements Json.Serializable {
    private final int[] ranks = new int[Upgrade.values().length];
    private final float[] timers = new float[Ability.ALL.length];

    int rank(Upgrade item) { return ranks[item.ordinal()]; }
    void own(Upgrade item) { ranks[item.ordinal()] = 1; }
    void migrateTempestImpact() {
        ranks[Upgrade.REPULSE.ordinal()] = Math.max(rank(Upgrade.REPULSE), rank(Upgrade.RAMMING));
        ranks[Upgrade.RAMMING.ordinal()] = 0;
    }
    float remaining(Ability spell) { return timers[spell.ordinal()]; }
    void start(Ability spell, float seconds) { timers[spell.ordinal()] = seconds; }

    void advance(float dt) {
        for (int i = 0; i < timers.length; i++) timers[i] = Math.max(0, timers[i] - dt);
    }

    boolean buy(RunState run, Upgrade item) {
        if (!item.availableTo(run.hero)) return false;
        int owned = rank(item);
        if (run.equipped(item) || (!item.isSkin() && owned >= item.maxLevel)) return false;
        if (!item.shop.pay(run, item.price(owned))) return false;
        grantRank(run, item);
        return true;
    }

    void grantRank(RunState run, Upgrade item) {
        // Preserve the fraction remaining even when several upgrades modify the same timer.
        for (Ability spell : Ability.ALL) timers[spell.ordinal()] /= spell.duration(run);
        ranks[item.ordinal()] = Math.min(rank(item) + 1, item.maxLevel);
        item.purchased(run);
        for (Ability spell : Ability.ALL) timers[spell.ordinal()] *= spell.duration(run);
    }

    @Override public void write(Json json) {
        json.writeObjectStart("ranks");
        for (Upgrade item : Upgrade.values()) if (rank(item) > 0) json.writeValue(item.name(), rank(item));
        json.writeObjectEnd();
        json.writeObjectStart("timers");
        for (Ability spell : Ability.ALL) if (remaining(spell) > 0) json.writeValue(spell.name(), remaining(spell));
        json.writeObjectEnd();
    }

    @Override public void read(Json json, JsonValue data) {
        JsonValue savedRanks = data.get("ranks"), savedTimers = data.get("timers");
        for (Upgrade item : Upgrade.values()) {
            int previous = item == Upgrade.BURN ? savedRanks.getInt("BIND", savedRanks.getInt("SLEET", 0)) : 0;
            int rank = savedRanks.getInt(item.name(), previous);
            ranks[item.ordinal()] = Math.max(0, Math.min(item.maxLevel, rank));
        }
        for (Ability spell : Ability.ALL) start(spell, savedTimers.getFloat(spell.name(), 0));
    }

    // Frozen order used by pre-catalog checkpoints, including saves predating Spire.
    void importLegacy(int[] levels, float[] cooldowns) {
        String[] oldItems = ("POWER HEART FOCUS HASTE AEGIS LIFE ARMOR PHOENIX PRISM FORK FOURTH EXECUTE "
                + "RUSH ECHO FLOW WIND CHANNEL QUAKE RAMMING WIDE LEAP CLOAK JADE ROSE STAFF SOLAR VOID "
                + "AURORA GLACIER CINDER NOVA CONDUIT SHOCKWAVE FROST_BEAM").split(" ");
        String[] oldSpells = {"BOLT", "DASH", "SLAM", "BEAM"};
        for (Upgrade item : Upgrade.values()) {
            for (int i = 0; i < Math.min(levels.length, oldItems.length); i++) {
                if (oldItems[i].equals(item.name())) ranks[item.ordinal()] = Math.min(item.maxLevel, levels[i]);
            }
        }
        if (cooldowns == null) return;
        for (Ability spell : Ability.ALL) {
            for (int i = 0; i < Math.min(cooldowns.length, oldSpells.length); i++) {
                if (oldSpells[i].equals(spell.name())) start(spell, cooldowns[i]);
            }
        }
    }
}
