package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.MathUtils;

/** Stats and purchases last for one attempt at the grove. */
public final class RunState {

    enum Mode { 
        READY,
        LOCAL,
        DUEL_SETUP,
        PLAYING, 
        REST, 
        SHOP, 
        PAUSED, 
        WON, 
        LOST 
    }

    private static final Stage[] STAGES = Stage.values();
    static final int WAVES = STAGES.length;
    static final int HEAL = 30, RESTORE = 60;
    static final float BREAK_SECONDS = 35f;
    private static final int BASE_POTION_LIMIT = 3;
    static final float HEAL_DELAY = 6, MANA_DELAY = 3.2f;
    transient String soloCheckpoint, coopCheckpoint;
    transient int lesson;
    transient boolean tutorial, duel;
    Difficulty difficulty = Difficulty.NORMAL;
    Hero hero = Hero.WIZARD;
    int sigils;
    float channelTime, regenDelay, healDelay, manaDelay;
    private float lifeDelay, flowDelay;
    Upgrade robe = Upgrade.CLOAK, staff = Upgrade.STAFF;
    Mode mode = Mode.READY;
    Shop shop = Shop.SUPPLIES;
    boolean intermission, revived;
    float restTime, shieldCooldown, bloodRush, chilled;
    transient float rootTime, stunTime, frostSlow;
    int level = 1, wave = 1, remaining, kills, coins, clearGold;
    int health = 100, maxHealth = 100, maxMana = 100, damage = 18;
    int healthPotions = 1, manaPotions = 1;
    int chain, bossHealth, bossMax;
    float time, mana = maxMana, chainTime, frenzy, invulnerable, afterglow;
    String notice = "";
    float noticeTime;
    private final Loadout loadout = new Loadout();
    // Read-only compatibility with checkpoints that used ordinal arrays.
    private float[] cooldowns;
    private int[] levels;

    RunState() {
        loadout.own(robe);
        loadout.own(staff);

        // run tests
        //wave = 35;
        //coins = 10000;
        //sigils = 14;

    }

    void restoreProgress() {
        if (levels != null) {
            loadout.importLegacy(levels, cooldowns);
            levels = null;
            cooldowns = null;
        }
        if (hero == Hero.TEMPEST) loadout.migrateTempestImpact();
        healthPotions = Math.min(healthPotions, potionLimit());
        manaPotions = Math.min(manaPotions, potionLimit());
        maxMana = 100 + effect(Upgrade.FOCUS);
        mana = Math.min(mana, maxMana);
        if (intermission && mode != Mode.WON) mode = Mode.REST;
    }

    boolean waygateOpen() {
        return intermission && wave >= WAVES;
    }

    String area() {
        return level == 2 ? "Ember Vault" : "Starlight Grove";
    }

    String destination() {
        return level == 2 ? "Starlight Grove" : "Ember Vault";
    }

    GroveArt.Icon[] pack() {
        return level == 2 ? stage().vaultPack() : stage().pack;
    }

    static RunState partner() {
        RunState run = new RunState();
        run.robe = Upgrade.ROSE;
        run.staff = Upgrade.SOLAR;
        run.loadout.own(run.robe);
        run.loadout.own(run.staff);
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
        if (rootTime > 0 || stunTime > 0) return 0;
        if (intermission) return 1.75f;
        float slow = chilled > 0 ? (frostSlow > 0 ? frostSlow : 0.4f) : 0;
        return (bloodRush > 0 ? 1 + effect(Upgrade.RUSH) / 100f : 1f) * (1 - slow);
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
        if (intermission && !waygateOpen()) restTime = Math.max(0, restTime - dt);
        bloodRush = Math.max(0, bloodRush - dt);
        chilled = Math.max(0, chilled - dt);
        if (chilled == 0) frostSlow = 0;
        stunTime = Math.max(0, stunTime - dt);
        rootTime = Math.max(0, rootTime - dt);
        shieldCooldown = Math.max(0, shieldCooldown - dt);
        float recovering = Math.max(0, dt - regenDelay);
        regenDelay = Math.max(0, regenDelay - dt);
        // Focus rewards measured volleys. Casting never scales its own mana supply.
        if (channelTime <= 0) mana = Math.min(maxMana, mana + 5 * dt + (16 + level(Upgrade.FOCUS)) * recovering);
        healDelay = Math.max(0, healDelay - dt);
        manaDelay = Math.max(0, manaDelay - dt);
        lifeDelay = Math.max(0, lifeDelay - dt);
        flowDelay = Math.max(0, flowDelay - dt);
        loadout.advance(dt);
        invulnerable = Math.max(0, invulnerable - dt);
        afterglow = Math.max(0, afterglow - dt);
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
        return loadout.remaining(ability);
    }

    float duration(Ability ability) {
        return ability.duration(this);
    }

    float channelDuration() {
        return Ability.CHANNEL_SECONDS + effect(Upgrade.SUSTAIN) / 1000f;
    }

    void refundBeamCooldown() {
        float refund = duration(Ability.BEAM) * effect(Upgrade.QUICK_BEAM) / 100f;
        loadout.start(Ability.BEAM, Math.max(0, cooldown(Ability.BEAM) - refund));
    }

    int cost(Ability ability) {
        return ability.cost(this);
    }

    boolean cast(Ability ability) {
        if (stunTime > 0) return false;
        if (rootTime > 0 && (ability == Ability.DASH || (hero == Hero.BASTION && ability == Ability.BOLT))) return false;
        if (cooldown(ability) > 0 || channelTime > 0) return false;
        if (mana < cost(ability)) {
            if (noticeTime == 0) notice(manaPotions > 0 && manaDelay == 0
                    ? "Low mana  /  Drink a mana potion" : "Low mana  /  Pause fire to recharge");
            return false;
        }
        mana -= cost(ability);
        regenDelay = 0.65f;
        loadout.start(ability, duration(ability));
        return true;
    }

    // Duels award these effects on a damaging hit, without advancing the campaign kill chain.
    void triggerCombatBonuses() {
        if (health > 0 && health < maxHealth && lifeDelay == 0 && has(Upgrade.LIFE)) {
            health = Math.min(maxHealth, health + effect(Upgrade.LIFE));
            lifeDelay = 2;
        }
        if (has(Upgrade.RUSH)) bloodRush = 4;
        if (has(Upgrade.FLOW) && flowDelay == 0) {
            float reduction = effect(Upgrade.FLOW) / 1000f;
            for (Ability spell : Ability.ALL) {
                if (spell == Ability.BOLT) continue;
                float floor = duration(spell) * 0.5f;
                if (cooldown(spell) > floor) {
                    loadout.start(spell, Math.max(floor, cooldown(spell) - reduction));
                    flowDelay = 2;
                }
            }
        }
    }

    void kill() {
        triggerCombatBonuses();
        kills++;
        chainTime = 4f;
        if (++chain == 4) {
            frenzy = 5f;
            mana = Math.min(maxMana, mana + 15);
            chainTime = 0;
            chain = 0;
            notice(hero == Hero.BASTION ? "Ram +50%!  +15 MP" : "Triple shot!  +15 MP");
        }
    }

    int level(Upgrade upgrade) {
        return loadout.rank(upgrade);
    }

    boolean has(Upgrade upgrade) {
        return level(upgrade) > 0;
    }

    int effect(Upgrade upgrade) {
        return upgrade.effect(level(upgrade), duel);
    }

    int price(Upgrade upgrade) {
        return upgrade.price(level(upgrade));
    }

    boolean equipped(Upgrade upgrade) {
        return upgrade == robe || upgrade == staff;
    }

    boolean buy(Upgrade upgrade) {
        return loadout.buy(this, upgrade);
    }

    void grantDuelUpgrade(Upgrade upgrade) {
        loadout.grantRank(this, upgrade);
    }

    int potionLimit() {
        return BASE_POTION_LIMIT + effect(Upgrade.SATCHEL);
    }

    boolean drink(boolean healing) {
        float delay = healing ? healDelay : manaDelay;
        if (delay > 0) {
            notice((healing ? "Health" : "Mana") + " potion ready in " + MathUtils.ceil(delay) + "s");
            return false;
        }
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
            healDelay = HEAL_DELAY;
            health = Math.min(maxHealth, health + HEAL);
        } else {
            manaPotions--;
            manaDelay = MANA_DELAY;
            mana = Math.min(maxMana, mana + RESTORE);
        }
        return true;
    }
    
}
