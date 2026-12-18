package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.MathUtils;

/** Stats and purchases last for one attempt at the grove. */
public final class RunState {

    enum Mode { 
        READY, 
        PLAYING, 
        REST, 
        SHOP, 
        PAUSED, 
        WON, 
        LOST 
    }

    public enum Ability {
        BOLT("Q", "Bolt", 0, 0.32f),
        DASH("Shift", "Dash", 10, 1.8f),
        SLAM("E", "Slam", 24, 4f),
        BEAM("R", "Beam", 35, 5.5f);

        final String key, label;
        final int cost;
        final float seconds;

        Ability(String key, String label, int cost, float seconds) {
            this.key = key;
            this.label = label;
            this.cost = cost;
            this.seconds = seconds;
        }
    }

    enum Upgrade {

        POWER("Power", "+4 spell damage"),
        HEART("Heart", "+25 max HP & heal"),
        FOCUS("Focus", "+25 mana & +4 regen/s"),
        HASTE("Haste", "10% shorter cooldowns"),

        AEGIS("Aegis", "Block one hit every 14s", 24),
        LIFE("Lifebloom", "Heal 4 HP on each kill", 22),
        ARMOR("Oakskin", "Take 3 less damage per hit", 20),
        PHOENIX("Phoenix", "Revive once per wave at 30%", 32),

        PRISM("Prism", "2x beam width, +75% damage", 24),
        FORK("Fork", "Two extra bolts at 40% power", 30),
        FOURTH("Deadeye", "Every fourth volley hits 2x", 22),
        EXECUTE("Reaper", "+50% damage vs last 30% HP", 18),

        RUSH("Bloodlust", "+50% speed for 4s on kill", 16),
        ECHO("Echo", "Slam hits again after 0.6s", 22),
        FLOW("Flow", "Kills cut cooldowns by 1s", 20),
        WIND("Windstep", "Free dash, half recharge", 18);

        final String label, description;
        final int maxLevel, baseCost;

        Upgrade(String label, String description) {
            this(label, description, 8, MAX_LEVEL);
        }

        Upgrade(String label, String description, int cost) {
            this(label, description, cost, 1);
        }

        Upgrade(String label, String description, int cost, int maxLevel) {
            this.label = label;
            this.description = description;
            this.maxLevel = maxLevel;
            baseCost = cost;
        }

    }

    enum Shop {

        SUPPLIES("Supplies", Upgrade.POWER, Upgrade.HEART, Upgrade.FOCUS, Upgrade.HASTE),
        COTTAGE("Cottage", Upgrade.AEGIS, Upgrade.LIFE, Upgrade.ARMOR, Upgrade.PHOENIX),
        BAZAAR("Bazaar", Upgrade.PRISM, Upgrade.FORK, Upgrade.FOURTH, Upgrade.EXECUTE),
        WELL("Well", Upgrade.RUSH, Upgrade.ECHO, Upgrade.FLOW, Upgrade.WIND);

        final String title;
        final Upgrade[] stock;

        Shop(String title, Upgrade... stock) {
            this.title = title;
            this.stock = stock;
        }

    }

    private static final Stage[] STAGES = Stage.values();
    static final int WAVES = STAGES.length;
    static final int MAX_LEVEL = 4;
    static final int HEAL = 30, RESTORE = 55;
    static final float BREAK_SECONDS = 35f;
    static final float SHIELD_SECONDS = 14f;
    Mode mode = Mode.READY;
    Shop shop = Shop.SUPPLIES;
    boolean intermission, revived;
    float restTime, shieldCooldown, bloodRush, chilled;
    int wave = 1, remaining, kills, coins, clearGold;
    int health = 100, maxHealth = 100, maxMana = 100, damage = 18;
    int healthPotions = 1, manaPotions = 1;
    int chain, bossHealth, bossMax;
    float time, mana = maxMana, chainTime, frenzy, invulnerable;
    String notice = "";
    float noticeTime;
    private final float[] cooldowns = new float[Ability.values().length];
    private final int[] levels = new int[Upgrade.values().length];

    Stage stage() {
        return STAGES[wave - 1];
    }

    Stage nextStage() {
        return STAGES[Math.min(wave, WAVES - 1)];
    }

    boolean lowHealth() {
        return health > 0 && health * 10 <= maxHealth * 3;
    }

    float pulse() {
        return 0.5f + 0.5f * MathUtils.sin(time * MathUtils.PI2 * 1.4f);
    }

    float speedMultiplier() {
        if (intermission) return 1.75f;
        return (bloodRush > 0 ? 1.5f : 1f) * (chilled > 0 ? 0.60f : 1f);
    }

    void openShop(Shop selected) {
        shop = selected;
        mode = Mode.SHOP;
        noticeTime = 0;
    }

    void closeShop() {
        mode = intermission ? Mode.REST : Mode.PLAYING;
        noticeTime = 0;
    }

    void advance(float dt) {
        time += dt;
        if (intermission) restTime = Math.max(0, restTime - dt);
        bloodRush = Math.max(0, bloodRush - dt);
        chilled = Math.max(0, chilled - dt);
        shieldCooldown = Math.max(0, shieldCooldown - dt);
        mana = Math.min(maxMana, mana + (8 + 4 * level(Upgrade.FOCUS)) * dt);
        for (int i = 0; i < cooldowns.length; i++) {
            cooldowns[i] = Math.max(0, cooldowns[i] - dt);
        }
        invulnerable = Math.max(0, invulnerable - dt);
        frenzy = Math.max(0, frenzy - dt);
        chainTime = Math.max(0, chainTime - dt);
        if (chainTime == 0) chain = 0;
        noticeTime = Math.max(0, noticeTime - dt);
    }

    void notice(String message) {
        notice = message;
        noticeTime = 1.5f;
    }

    float cooldown(Ability ability) {
        return cooldowns[ability.ordinal()];
    }

    float duration(Ability ability) {
        float seconds = ability.seconds * (1f - 0.1f * level(Upgrade.HASTE));
        return ability == Ability.DASH && has(Upgrade.WIND) ? seconds / 2 : seconds;
    }

    int cost(Ability ability) {
        return ability == Ability.DASH && has(Upgrade.WIND) ? 0 : ability.cost;
    }

    boolean cast(Ability ability) {
        if (cooldown(ability) > 0) return false;
        if (mana < cost(ability)) {
            notice("Low mana  /  Drink a mana potion");
            return false;
        }
        mana -= cost(ability);
        cooldowns[ability.ordinal()] = duration(ability);
        return true;
    }

    void kill() {
        if (has(Upgrade.LIFE)) health = Math.min(maxHealth, health + 4);
        if (has(Upgrade.RUSH)) bloodRush = 4;
        if (has(Upgrade.FLOW)) {
            for (int i = 0; i < cooldowns.length; i++) cooldowns[i] = Math.max(0, cooldowns[i] - 1);
        }
        kills++;
        remaining--;
        chainTime = 4f;
        if (++chain == 4) {
            frenzy = 5f;
            mana = maxMana;
            chainTime = 0;
            chain = 0;
            notice("Triple shot!  Mana restored");
        }
    }

    int level(Upgrade upgrade) {
        return levels[upgrade.ordinal()];
    }

    boolean has(Upgrade upgrade) {
        return level(upgrade) > 0;
    }

    int price(Upgrade upgrade) {
        return upgrade.baseCost + 6 * level(upgrade);
    }

    boolean buy(Upgrade upgrade) {
        if (level(upgrade) >= upgrade.maxLevel || coins < price(upgrade)) return false;
        float oldDash = duration(Ability.DASH);
        coins -= price(upgrade);
        levels[upgrade.ordinal()]++;
        switch (upgrade) {
            case POWER: damage += 4; break;
            case HEART:
                maxHealth += 25;
                health = Math.min(maxHealth, health + HEAL);
                break;
            case FOCUS:
                maxMana += 25;
                mana = maxMana;
                break;
            case WIND:
                cooldowns[Ability.DASH.ordinal()] *= duration(Ability.DASH) / oldDash;
                break;
            case HASTE:
                // Preserve progress on each spell's newly shortened cooldown.
                for (Ability spell : Ability.values()) {
                    float haste = 1f - 0.1f * level(Upgrade.HASTE);
                    cooldowns[spell.ordinal()] *= haste / (haste + 0.1f);
                }
                break;
        }
        return true;
    }

    boolean drink(boolean healing) {
        if (healing ? healthPotions == 0 : manaPotions == 0) {
            notice(healing ? "Out of health potions" : "Out of mana potions");
            return false;
        }
        if (healing ? health == maxHealth : mana >= maxMana) {
            notice(healing ? "Already at full health" : "Already at full mana");
            return false;
        }
        if (healing) {
            healthPotions--;
            health = Math.min(maxHealth, health + HEAL);
        } else {
            manaPotions--;
            mana = Math.min(maxMana, mana + RESTORE);
        }
        return true;
    }
    
}
