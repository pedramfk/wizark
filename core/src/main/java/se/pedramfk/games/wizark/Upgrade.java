package se.pedramfk.games.wizark;

import com.badlogic.gdx.graphics.Color;
import se.pedramfk.games.wizark.GroveArt.Icon;

import static se.pedramfk.games.wizark.Shop.*;

/**
 * Stock appears in declaration order within each shop.
 * Values are totals at each rank.
*/
public enum Upgrade {

    POWER(SUPPLIES, Icon.BOLT, "Power", "+{gain} spell damage", 26, 3, 6, 9, 12, 15, 18) {
        @Override void purchased(RunState run) { run.damage += gain(run); }
    },
    HEART(SUPPLIES, Icon.HEALTH, "Heart", "+{gain} max HP & heal", 24, 25, 50, 75, 100) {
        @Override void purchased(RunState run) {
            run.maxHealth += gain(run);
            run.health = Math.min(run.maxHealth, run.health + RunState.HEAL);
        }
    },
    FOCUS(SUPPLIES, Icon.MANA, "Focus", "+{gain} MP, +1/s at rest", 25, 15, 30, 45, 60) {
        @Override void purchased(RunState run) {
            run.maxMana += gain(run);
            run.mana += gain(run);
        }
    },
    HASTE(SUPPLIES, Icon.SPARK, "Haste", "{gain}% shorter cooldowns", 32, 6, 12, 18, 24),

    AEGIS(COTTAGE, Icon.SPARK, "Aegis", "Block one hit every #s", 45, 22, 17, 12) {
        @Override void purchased(RunState run) {
            run.shieldCooldown = Math.min(run.shieldCooldown, run.effect(this));
        }
    },
    LIFE(COTTAGE, Icon.HEALTH, "Lifebloom", "+# HP on kill, once per 2s", 40, 1, 2, 4),
    ARMOR(COTTAGE, Icon.SPARK, "Oakskin", "Take # less damage per hit", 38, 1, 2, 3),
    PHOENIX(COTTAGE, Icon.EMBER, "Phoenix", "Revive once a wave at #% HP", 78, 15, 25, 35),

    PRISM(BAZAAR, Icon.BOLT, "Prism", "Wider beam, +#% damage", 44, 25, 50, 75),  // Beam
    FORK(BAZAAR, Icon.BOLT, "Fork", "Two extra bolts at #% power", 52, 15, 25, 40),  // Strike
    FOURTH(BAZAAR, Icon.SPARK, "Deadeye", "Fourth volley deals +#%", 42, 40, 70, 100),  // Fourth Strike
    EXECUTE(BAZAAR, Icon.EMBER, "Reaper", "+#% vs targets below 30%", 36, 15, 30, 50),

    RUSH(WELL, Icon.HEALTH, "Bloodlust", "+#% speed for 4s on kill", 32, 15, 30, 50),
    ECHO(WELL, Icon.BOLT, "Echo", "Repeat slam at #% power", 46, 30, 50, 70),  // Slam/Nova
    FLOW(WELL, Icon.MANA, "Flow", "Kill -#ms CD, once per 2s", 40, 200, 350, 500),
    WIND(WELL, Icon.SPARK, "Windstep", "# MP dash, faster recharge", 36, 13, 11, 9),

    CONDUIT(SPIRE, Icon.MANA, "Conduit", "Beam costs # MP", 60, 36, 30, 24),
    //SHOCKWAVE(SPIRE, Icon.EMBER, "Shockwave", "+# slam radius", 100, 15, 30, 50),
    FROST_BEAM(SPIRE, Icon.SHARD, "Frost Beam", "Slow enemies by #% for 2s", 60, 20, 35, 50),
    AFTERGLOW(SPIRE, Icon.SPARK, "Afterglow", "Immune for #ms after Dash", 60, 150, 250, 350),
    SATCHEL(SPIRE, Icon.HEALTH, "Satchel", "Carry +# of each potion", 60, 1, 2, 3),

    REACH(FOUNTAIN, Hero.WIZARD, Icon.BOLT, "Reach", "+# quick beam range", 75, 60, 90, 120),
    SUSTAIN(FOUNTAIN, Hero.WIZARD, Icon.MANA, "Sustain", "+# ms Sunray duration", 75, 400, 800, 1200),
    QUICK_BEAM(FOUNTAIN, Hero.WIZARD, Icon.SPARK, "Quick Beam", "Move on tap, -#% Beam CD", 75, 20, 35, 50),
    FLARE(FOUNTAIN, Hero.WIZARD, Icon.EMBER, "Flare", "+#% quick beam damage", 75, 15, 25, 35),

    DOWNPOUR(FOUNTAIN, Hero.TEMPEST, Icon.MANA, "Downpour", "Storm strikes # times", 75, 4, 5, 6),
    THUNDER(FOUNTAIN, Hero.TEMPEST, Icon.BOLT, "Thunder", "+#% Storm damage", 75, 10, 20, 30),
    BURN(FOUNTAIN, Hero.TEMPEST, Icon.EMBER, "Burn", "Surge burns # times, {radius}px radius", 75, 3, 4, 5),
    HORIZON(FOUNTAIN, Hero.TEMPEST, Icon.SPARK, "Horizon", "+# Storm cast range", 75, 25, 40, 55),

    FUEL(FOUNTAIN, Hero.PYRE, Icon.EMBER, "Fuel", "+# maximum heat", 75, 1, 2, 3),
    WILDFIRE(FOUNTAIN, Hero.PYRE, Icon.EMBER, "Wildfire", "+# Blaze range", 75, 30, 60, 90),
    COALS(FOUNTAIN, Hero.PYRE, Icon.EMBER, "Coals", "Forge burns # times", 75, 3, 4, 5),
    KINDLE(FOUNTAIN, Hero.PYRE, Icon.SPARK, "Kindle", "+# Spark damage", 75, 2, 4, 6),

    POLLEN(FOUNTAIN, Hero.DRUID, Icon.BRIAR, "Pollen", "+# seed burst radius", 75, 12, 24, 36),
    HARVEST(FOUNTAIN, Hero.DRUID, Icon.HEALTH, "Harvest", "+# HP on seed burst hit", 75, 2, 4, 6),
    TANGLE(FOUNTAIN, Hero.DRUID, Icon.BRIAR, "Tangle", "+# ms Vine root", 75, 200, 400, 600),
    BARBS(FOUNTAIN, Hero.DRUID, Icon.BRIAR, "Barbs", "+# Thorn damage", 75, 2, 4, 6),

    MOMENTUM(FOUNTAIN, Hero.BASTION, Icon.SPARK, "Momentum", "+# Ram distance", 75, 45, 90, 135),
    AFTERSHOCK(FOUNTAIN, Hero.BASTION, Icon.EMBER, "Aftershock", "+# Ram finish radius", 75, 8, 16, 24),
    MASONRY(FOUNTAIN, Hero.BASTION, Icon.SENTRY, "Masonry", "+# tower HP", 75, 20, 40, 60),
    ARTILLERY(FOUNTAIN, Hero.BASTION, Icon.BOLT, "Artillery", "+# tower damage", 75, 3, 6, 9),

    CHANNEL(SENTINEL, Icon.BOLT, "Sunray", "Hold {beam} to steer, " + Ability.CHANNEL_RATE + " MP/s", 1, 25, 50, 75),
    QUAKE(SENTINEL, Icon.EMBER, "Quake", "Wider, stronger slam + stun", 1, 22, 44, 66),
    RAMMING(SENTINEL, Icon.EMBER, "Impact", "Dash through foes to stun", 1, 1, 2, 3),
    REPULSE(SENTINEL, Hero.TEMPEST, Icon.SPARK, "Repulse", "#% Arc knockback chance", 1, 20, 35, 50),
    WIDE(SENTINEL, Icon.BOLT, "Comet", "Larger strikes, +1 MP/rank", 1, 6, 12, 18),
    LEAP(SENTINEL, Icon.SPARK, "Vault", "Jump down banks safely", 1),

    CLOAK("Dusk robe", Slot.ROBE, 0, "5dbaf3"),
    STAFF("Mist staff", Slot.STAFF, 0, "83f7d1"),
    JADE("Jade robe", Slot.ROBE, 135, "83f7d1"),
    SOLAR("Sun staff", Slot.STAFF, 165, "ffdb67"),
    ROSE("Rose robe", Slot.ROBE, 210, "f06970"),
    VOID("Void staff", Slot.STAFF, 255, "e4b4ff"),
    AURORA("Aurora robe", Slot.ROBE, 270, "ac89ff"),
    GLACIER("Glacier staff", Slot.STAFF, 285, "62baff"),
    CINDER("Cinder robe", Slot.ROBE, 320, "ff9e38"),
    NOVA("Nova staff", Slot.STAFF, 335, "ff72bc");

    private enum Slot { ROBE, STAFF }

    final Shop shop;
    private final Hero hero;
    final Icon icon;
    final String label;
    final int maxLevel, baseCost;
    private final String description;
    private final int[] effects;
    private final Slot slot;
    private final Color skinColor;

    Upgrade(Shop shop, Icon icon, String label, String description, int cost, int... effects) {
        this(shop, null, icon, label, description, cost, effects);
    }

    Upgrade(Shop shop, Hero hero, Icon icon, String label, String description, int cost, int... effects) {
        this(shop, hero, icon, label, description, cost, effects, null, null);
    }

    Upgrade(String label, Slot slot, int cost, String color) {
        this(CAMP, null, null, label, "", cost, new int[0], slot, Color.valueOf(color));
    }

    Upgrade(Shop shop, Hero hero, Icon icon, String label, String description, int cost, int[] effects, Slot slot, Color color) {
        this.shop = shop;
        this.hero = hero;
        this.icon = icon;
        this.label = label;
        this.description = description;
        this.baseCost = cost;
        this.effects = effects;
        this.maxLevel = Math.max(1, effects.length);
        this.slot = slot;
        this.skinColor = color;
    }

    boolean availableTo(Hero buyer) {
        if (this == RAMMING) return buyer != Hero.TEMPEST;
        return hero == null || hero == buyer;
    }
    boolean isRobe() { return slot == Slot.ROBE; }
    boolean isSkin() { return slot != null; }
    Color skinColor() { return skinColor; }

    int effect(int rank) {
        if (rank == 0) return 0;
        return effects.length == 0 ? 1 : effects[rank - 1];
    }

    // Duel ranks have to fit a single rival's health pool, even when several bonuses stack.
    int effect(int rank, boolean duel) {
        if (!duel || rank == 0) return effect(rank);
        switch (this) {
            case POWER: return 2 * rank;
            case ARTILLERY: return rank;
            case HEART: return 18 * rank;
            case PRISM: case CHANNEL: return 12 * rank;
            case FLARE: return 14 * rank;
            case QUAKE: return 14 * rank;
            default: return effect(rank);
        }
    }

    int gain(RunState run) {
        return run.effect(this) - effect(run.level(this) - 1, run.duel);
    }

    String label(Hero hero) {
        if (hero == Hero.BASTION) {
            if (this == FORK) return "Shrapnel";
            if (this == CHANNEL) return "Watchtower";
            if (this == FROST_BEAM) return "Frost bolt";
            if (this == WIDE) return "Plow";
        }
        if (this == CHANNEL && hero == Hero.PYRE) return "Inferno";
        if (this == CHANNEL && hero == Hero.DRUID) return "Bramble";
        if (this == FROST_BEAM && (hero == Hero.PYRE || hero == Hero.DRUID)) return "Chill";
        if (hero == Hero.TEMPEST && this == CHANNEL) return "Deluge";
        if (hero == Hero.TEMPEST && this == FROST_BEAM) return "Hail";
        return label;
    }

    String describe(int owned, String beamKey) {
        return describe(Hero.WIZARD, owned, beamKey);
    }

    String describe(Hero hero, int owned, String beamKey) {
        return describe(hero, owned, beamKey, false);
    }

    String describe(Hero hero, int owned, String beamKey, boolean duel) {
        int rank = Math.min(maxLevel, owned + 1);
        String text = description;
        if (hero == Hero.BASTION) {
            switch (this) {
                case PRISM: text = "Longer tower range, +#% damage"; break;
                case CHANNEL: text = "+#% tower damage"; break;
                case CONDUIT: text = "Tower costs # MP"; break;
                case FROST_BEAM: text = "Towers slow by #% for 2s"; break;
                case FOURTH: text = "Every fourth Ram deals +#%"; break;
                case FORK: text = "Outer Ram ring hits for #%"; break;
                case WIDE: text = "Wider Ram, +1 MP/rank"; break;
                default: text = text.replace("slam", "Tremor");
            }
        }
        if (hero == Hero.PYRE || hero == Hero.DRUID) {
            String special = Ability.BEAM.title(hero);
            switch (this) {
                case PRISM: text = "Wider " + special + ", +#% damage"; break;
                case CHANNEL: text = "+#% " + special + " damage"; break;
                case FROST_BEAM: text = special + " slows foes by #%"; break;
                case CONDUIT: text = special + " costs # MP"; break;
                case RAMMING: text = Ability.DASH.title(hero) + " through foes to stun"; break;
                default:
                    text = text.replace("slam", Ability.SLAM.title(hero))
                            .replace("Dash", Ability.DASH.title(hero)).replace("dash", Ability.DASH.title(hero));
            }
        }
        if (hero == Hero.TEMPEST) {
            switch (this) {
                case PRISM: text = "Wider Storm, +#% damage"; break;
                case WIND: text = "# MP Surge, faster recharge"; break;
                case CONDUIT: text = "Storm costs # MP"; break;
                case FROST_BEAM: text = "Storm slows by #% for 2s"; break;
                case AFTERGLOW: text = "Immune for #ms after Surge"; break;
                case CHANNEL: text = "+#% Storm damage"; break;
                case WIDE: text = "Larger arcs, +1 MP/rank"; break;
                default: text = text.replace("slam", "Nova"); break;
            }
        }
        if (this == BURN) text = text.replace("{radius}", Integer.toString(Tempest.burnRadiusForRank(rank)));
        int value = effect(rank, duel);
        return text.replace("#", Integer.toString(value))
                .replace("{gain}", Integer.toString(value - effect(rank - 1, duel)))
                .replace("{beam}", beamKey);
    }

    int price(int rank) {
        if (isSkin() && rank > 0) return 0;
        if (shop.format == Shop.Format.SIGILS) return baseCost;
        return baseCost + 14 * rank + 4 * rank * rank;
    }

    /** Most effects are read during combat. Override this for immediate stat changes. */
    void purchased(RunState run) {
        if (slot == Slot.ROBE) run.robe = this;
        if (slot == Slot.STAFF) run.staff = this;
    }
}
