package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.MathUtils;

/** Stats and purchases last for one attempt at the grove. */
public final class RunState {

    enum Mode { 
        READY,
        LOCAL,
        PLAYING, 
        REST, 
        SHOP, 
        PAUSED, 
        WON, 
        LOST 
    }

    public enum Ability {
        BOLT("Q", "Strike", 7, 0.32f),
        DASH("Shift", "Dash", 15, 1.8f),
        SLAM("E", "Slam", 30, 4f),
        BEAM("R", "Beam", 42, 5.5f);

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

    public enum Upgrade {

        POWER("Power", "+3 spell damage", 26, 6),
        HEART("Heart", "+25 max HP & heal", 24, 4),
        FOCUS("Focus", "+20 mana & +1 regen/s", 25, 4),
        HASTE("Haste", "8% shorter cooldowns", 32, 4),

        AEGIS("Aegis", "Block one hit every #s", 45, 22, 17, 12),
        LIFE("Lifebloom", "Heal # HP on each kill", 40, 1, 2, 4),
        ARMOR("Oakskin", "Take # less damage per hit", 38, 1, 2, 3),
        PHOENIX("Phoenix", "Revive once a wave at #% HP", 65, 20, 30, 45),

        PRISM("Prism", "Wider beam, +#% damage", 44, 25, 50, 75),
        FORK("Fork", "Two extra bolts at #% power", 52, 15, 25, 40),
        FOURTH("Deadeye", "Fourth volley deals +#%", 42, 40, 70, 100),
        EXECUTE("Reaper", "+#% vs targets below 30%", 36, 15, 30, 50),

        RUSH("Bloodlust", "+#% speed for 4s on kill", 32, 15, 30, 50),
        ECHO("Echo", "Repeat slam at #% power", 46, 40, 70, 100),
        FLOW("Flow", "Kills cut cooldowns by #ms", 40, 350, 650, 1000),
        WIND("Windstep", "# MP dash, faster recharge", 36, 12, 10, 8),

        CHANNEL("Sunray", "Hold R to steer, 35 MP/s", 1, 3),
        QUAKE("Quake", "Wider, stronger slam + stun", 1, 3),
        RAMMING("Impact", "Dash through foes to stun", 1, 3),
        WIDE("Comet", "Larger strikes, +1 MP/rank", 1, 3),
        LEAP("Vault", "Jump down banks safely", 1),

        CLOAK("Dusk robe", "Blue twilight cloth", 0),
        JADE("Jade robe", "Sea green cloth", 135),
        ROSE("Rose robe", "Crimson silk", 210),
        STAFF("Mist staff", "Mint crystal", 0),
        SOLAR("Sun staff", "Gold crystal and spells", 165),
        VOID("Void staff", "Violet crystal and spells", 255);

        final String label, description;
        final int maxLevel, baseCost;

        private final int[] effects;

        Upgrade(String label, String description, int cost) {
            this(label, description, cost, 1);
        }

        Upgrade(String label, String description, int cost, int first, int second, int third) {
            this(label, description, cost, 3, first, second, third);
        }

        Upgrade(String label, String description, int cost, int maxLevel, int... effects) {
            this.label = label;
            this.description = description;
            this.maxLevel = maxLevel;
            this.effects = effects;
            baseCost = cost;
        }

        int effect(int rank) {
            return rank == 0 ? 0 : effects[rank - 1];
        }

        String describe(int owned) {
            if (effects.length == 0) return description;
            int rank = Math.min(maxLevel, owned + 1);
            return description.replace("#", Integer.toString(effect(rank)));
        }
    }

    enum Shop {

        SUPPLIES("Supplies", Upgrade.POWER, Upgrade.HEART, Upgrade.FOCUS, Upgrade.HASTE),
        COTTAGE("Cottage", Upgrade.AEGIS, Upgrade.LIFE, Upgrade.ARMOR, Upgrade.PHOENIX),
        BAZAAR("Bazaar", Upgrade.PRISM, Upgrade.FORK, Upgrade.FOURTH, Upgrade.EXECUTE),
        WELL("Well", Upgrade.RUSH, Upgrade.ECHO, Upgrade.FLOW, Upgrade.WIND),
        CAMP("Camp", Upgrade.CLOAK, Upgrade.STAFF, Upgrade.JADE, Upgrade.SOLAR, Upgrade.ROSE, Upgrade.VOID),
        SENTINEL("Sentinel", Upgrade.CHANNEL, Upgrade.QUAKE, Upgrade.RAMMING, Upgrade.WIDE, Upgrade.LEAP);

        final String title;
        final Upgrade[] stock;

        Shop(String title, Upgrade... stock) {
            this.title = title;
            this.stock = stock;
        }

        boolean sells(Upgrade upgrade) {
            for (Upgrade item : stock) if (item == upgrade) return true;
            return false;
        }

    }

    private static final Stage[] STAGES = Stage.values();
    static final int WAVES = STAGES.length;
    static final int HEAL = 30, RESTORE = 70;
    static final float BREAK_SECONDS = 35f;
    static final float CHANNEL_SECONDS = 2.4f;
    static final int CHANNEL_DRAIN = 7;
    static final int POTION_LIMIT = 5;
    transient int savedWave, savedCoopWave, lesson;
    transient boolean tutorial;
    int sigils;
    float channelTime, regenDelay;
    Upgrade robe = Upgrade.CLOAK, staff = Upgrade.STAFF;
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

    RunState() {
        levels[robe.ordinal()] = levels[staff.ordinal()] = 1;
    }

    static RunState partner() {
        RunState run = new RunState();
        run.robe = Upgrade.ROSE;
        run.staff = Upgrade.SOLAR;
        run.levels[run.robe.ordinal()] = run.levels[run.staff.ordinal()] = 1;
        return run;
    }

    // Endless play cycles through the final ten encounters, with stronger enemies.
    private Stage stageAt(int number) {
        int index = number <= WAVES ? number - 1 : WAVES - 10 + (number - WAVES - 1) % 10;
        return STAGES[index];
    }

    Stage stage() {
        return stageAt(wave);
    }

    Stage nextStage() {
        return stageAt(wave + 1);
    }

    boolean lowHealth() {
        return health > 0 && health * 10 <= maxHealth * 3;
    }

    float pulse() {
        return 0.5f + 0.5f * MathUtils.sin(time * MathUtils.PI2 * 1.4f);
    }

    float speedMultiplier() {
        if (intermission) return 1.75f;
        return (bloodRush > 0 ? 1 + effect(Upgrade.RUSH) / 100f : 1f) * (chilled > 0 ? 0.60f : 1f);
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
        float recovering = Math.max(0, dt - regenDelay);
        regenDelay = Math.max(0, regenDelay - dt);
        // Sustained fire spends mana faster than it regenerates. Pausing between volleys helps.
        if (channelTime <= 0) mana = Math.min(maxMana, mana + (6 + level(Upgrade.FOCUS)) * dt + 8 * recovering);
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
        float seconds = ability.seconds * (1f - 0.08f * level(Upgrade.HASTE));
        if (ability == Ability.DASH) seconds *= 1f - level(Upgrade.WIND) / 6f;
        return seconds;
    }

    int cost(Ability ability) {
        if (ability == Ability.DASH && has(Upgrade.WIND)) return effect(Upgrade.WIND);
        if (ability == Ability.BOLT) return ability.cost + level(Upgrade.WIDE);
        return ability.cost;
    }

    boolean cast(Ability ability) {
        if (cooldown(ability) > 0 || channelTime > 0) return false;
        if (mana < cost(ability)) {
            notice("Low mana  /  Drink a mana potion");
            return false;
        }
        mana -= cost(ability);
        regenDelay = 0.8f;
        cooldowns[ability.ordinal()] = duration(ability);
        return true;
    }

    void kill() {
        if (health > 0) health = Math.min(maxHealth, health + effect(Upgrade.LIFE));
        if (has(Upgrade.RUSH)) bloodRush = 4;
        if (has(Upgrade.FLOW)) {
            float reduction = effect(Upgrade.FLOW) / 1000f;
            for (int i = 0; i < cooldowns.length; i++) cooldowns[i] = Math.max(0, cooldowns[i] - reduction);
        }
        kills++;
        chainTime = 4f;
        if (++chain == 4) {
            frenzy = 5f;
            mana = Math.min(maxMana, mana + 15);
            chainTime = 0;
            chain = 0;
            notice("Triple shot!  +15 MP");
        }
    }

    int level(Upgrade upgrade) {
        return levels[upgrade.ordinal()];
    }

    boolean has(Upgrade upgrade) {
        return level(upgrade) > 0;
    }

    int effect(Upgrade upgrade) {
        return upgrade.effect(level(upgrade));
    }

    int price(Upgrade upgrade) {
        if (Shop.SENTINEL.sells(upgrade)) return 1;
        if (Shop.CAMP.sells(upgrade) && has(upgrade)) return 0;
        int rank = level(upgrade);
        return upgrade.baseCost + 14 * rank + 4 * rank * rank;
    }

    boolean equipped(Upgrade upgrade) {
        return upgrade == robe || upgrade == staff;
    }

    boolean buy(Upgrade upgrade) {
        int price = price(upgrade);
        if (Shop.CAMP.sells(upgrade)) {
            if (equipped(upgrade) || coins < price) return false;
            coins -= price;
            levels[upgrade.ordinal()] = 1;
            if (upgrade == Upgrade.CLOAK || upgrade == Upgrade.JADE || upgrade == Upgrade.ROSE) robe = upgrade;
            else staff = upgrade;
            return true;
        }
        if (level(upgrade) >= upgrade.maxLevel) return false;
        if (Shop.SENTINEL.sells(upgrade)) {
            if (sigils < price) return false;
            sigils -= price;
        } else {
            if (coins < price) return false;
            coins -= price;
        }
        float oldDash = duration(Ability.DASH);
        levels[upgrade.ordinal()]++;
        switch (upgrade) {
            case AEGIS:
                shieldCooldown = Math.min(shieldCooldown, effect(Upgrade.AEGIS));
                break;
            case POWER: damage += 3; break;
            case HEART:
                maxHealth += 25;
                health = Math.min(maxHealth, health + HEAL);
                break;
            case FOCUS:
                maxMana += 20;
                mana += 20;
                break;
            case WIND:
                cooldowns[Ability.DASH.ordinal()] *= duration(Ability.DASH) / oldDash;
                break;
            case HASTE:
                // Preserve progress on each spell's newly shortened cooldown.
                for (Ability spell : Ability.values()) {
                    float haste = 1f - 0.08f * level(Upgrade.HASTE);
                    cooldowns[spell.ordinal()] *= haste / (haste + 0.08f);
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
