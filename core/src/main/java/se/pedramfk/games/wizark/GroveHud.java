package se.pedramfk.games.wizark;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;

import se.pedramfk.games.wizark.GroveArt.Icon;
import se.pedramfk.games.wizark.RunState.Ability;
import se.pedramfk.games.wizark.RunState.Mode;
import se.pedramfk.games.wizark.RunState.Upgrade;
import se.pedramfk.games.wizark.sprites.CollisionMap;


final class GroveHud implements Disposable {
    
    private static final Color INK = Color.valueOf("0b1322");
    private static final Color PANEL = Color.valueOf("162638");
    private static final Color TILE = Color.valueOf("20364a");
    private static final Color HOVER = Color.valueOf("245052");
    private static final Color EDGE = Color.valueOf("526879");
    private static final Color BRASS = Color.valueOf("b18551");
    private static final Color GOLD = Color.valueOf("ffda85");
    private static final Color CREAM = Color.valueOf("fff4d8");
    private static final Color DIM = Color.valueOf("b0c5d3");
    private static final Color MINT = Color.valueOf("83f7d1");
    private static final Color RED = Color.valueOf("f06970");
    private static final Color CRITICAL = Color.valueOf("ff414f");
    private static final Color WARNING = Color.valueOf("581b31");
    private static final Color BLUE = Color.valueOf("5dbaf3");
    private static final Color VEIL = Color.valueOf("070d1ab0");

    private static final Ability[] SPELLS = Ability.values();
    private static final Stage[] STAGES = Stage.values();
    private static final String[] PAD_SPELLS = {"ZR", "ZL", "L", "R"};
    private static final int CARD_WIDTH = 250, CARD_HEIGHT = 96, GAP = 12;
    private static final int MAP_WIDTH = 146, MAP_HEIGHT = 120;

    private final GroveArt art;
    private final LandmarkShops shops;
    private final Texture minimap;
    private final float scaleX, scaleY;
    private final TextureAtlas atlas = new TextureAtlas("ui/uiskin.atlas");
    private final TextureRegion white = atlas.findRegion("white");
    private final BitmapFont body = font("font");
    private final BitmapFont heading = font("font-window");
    private final BitmapFont title = font("font-window");
    private final Matrix4 projection = new Matrix4();
    private final Color pulse = new Color();
    private SpriteBatch batch;
    private boolean gamepad;
    private int width, height;
    private float clock;

    GroveHud(GroveArt art, LandmarkShops shops, CollisionMap collisions) {
        this.art = art;
        this.shops = shops;
        scaleX = MAP_WIDTH / collisions.width;
        scaleY = MAP_HEIGHT / collisions.height;
        minimap = makeMap(collisions);
        title.getData().setScale(2);
    }

    private Texture makeMap(CollisionMap collisions) {
        // Sample the wizard's actual foot clearance once. Pixmap rows start at the north edge.
        Pixmap pixels = new Pixmap(MAP_WIDTH, MAP_HEIGHT, Pixmap.Format.RGBA8888);
        for (int x = 0; x < MAP_WIDTH; x++) {
            boolean previous = false;
            for (int y = 0; y < MAP_HEIGHT; y++) {
                boolean open = collisions.walkable((x + 0.5f) / scaleX, (MAP_HEIGHT - y - 0.5f) / scaleY);
                int shade = open ? (previous ? 0x38625eff : 0x568378ff) : 0x0b1c2fff;
                pixels.drawPixel(x, y, shade);
                previous = open;
            }
        }
        Texture texture = new Texture(pixels);
        pixels.dispose();
        return texture;
    }

    private BitmapFont font(String name) {
        return new BitmapFont(Gdx.files.internal("ui/" + name + ".fnt"), atlas.findRegion(name));
    }

    private void layout() {
        int w = Math.max(1, Gdx.graphics.getWidth());
        int h = Math.max(1, Gdx.graphics.getHeight());
        float scale = Math.min(w / 768f, h / 480f);
        // Prefer whole pixels for the atlas and fonts whenever the window fits.
        if (scale >= 1) scale = (int) scale;
        width = Math.round(w / scale);
        height = Math.round(h / scale);
    }

    void draw(SpriteBatch batch, RunState run, boolean muted, boolean gamepad, int selectedUpgrade, Vector2 hero) {
        layout();
        clock += Gdx.graphics.getDeltaTime();
        this.batch = batch;
        this.gamepad = gamepad;
        batch.setProjectionMatrix(projection.setToOrtho2D(0, 0, width, height));
        batch.begin();
        if (run.mode == Mode.PLAYING || run.mode == Mode.READY || run.mode == Mode.REST) {
            if (run.mode == Mode.READY) welcome();
            else status(run, muted);
            if (run.mode == Mode.REST) drawMap(hero);
            hotbar(run);
        } else {
            rect(0, 0, width, height, VEIL);
            switch (run.mode) {
                case SHOP: shop(run, gamepad ? selectedUpgrade : hoveredUpgrade()); break;
                case PAUSED: pause(run, muted); break;
                case WON:
                case LOST: result(run); break;
            }
        }
        batch.setColor(Color.WHITE);
        batch.end();
    }

    private void welcome() {
        int x = width / 2, y = height / 2 - 220;
        panel(x - 228, y, 456, 178);
        banner("WIZARK", x, y + 36);
        icon(Icon.BRIAR, x - 191, y + 36);
        icon(Icon.WISP, x + 191, y + 36);
        text(heading, "Defeat five bosses to save the grove.", x, y + 75, CREAM);
        key(gamepad ? "L stick" : "WASD", x - 167, y + 110, 54);
        text(body, "Move", x - 112, y + 110, DIM);
        if (gamepad) {
            key("R stick", x - 34, y + 110, 54);
            text(body, "Aim", x + 18, y + 110, DIM);
            key("ZR", x + 99, y + 110, 34);
            text(body, "Hold to fire", x + 161, y + 110, DIM);
            text(heading, "A    Start      +    Controls", x, y + 150, MINT);
        } else {
            key("Q / RMB", x - 36, y + 110, 66);
            text(body, "Hold to fire", x + 44, y + 110, DIM);
            key("Esc", x + 117, y + 110, 36);
            text(body, "Controls", x + 170, y + 110, DIM);
            text(heading, "Press Enter to begin", x, y + 150, MINT);
        }
    }

    private void status(RunState run, boolean muted) {
        vitals(run);
        if (run.mode == Mode.REST) rest(run);
        else combat(run);

        int x = width - 122;
        panel(x - 110, 12, 220, 62);
        icon(Icon.COIN, x - 87, 32);
        text(heading, String.valueOf(run.coins), x - 55, 32, GOLD);
        key(gamepad ? "-" : "B", x + 12, 32, 24);
        boolean canBuy = false;
        for (Upgrade upgrade : RunState.Shop.SUPPLIES.stock) {
            if (run.level(upgrade) < upgrade.maxLevel && run.coins >= run.price(upgrade)) canBuy = true;
        }
        text(heading, "Supplies", x + 62, 32, canBuy ? MINT : CREAM);
        text(body, "Damage  " + run.damage, x - 53, 56, DIM);
        String shortcut = gamepad ? "+   Pause" : "Esc   Pause";
        if (muted) shortcut = gamepad ? "Down   Unmute" : "M   Unmute";
        text(body, shortcut, x + 49, 56, DIM);

        if (run.noticeTime > 0) {
            plate(width / 2 - 174, height - 108, 348, 30, INK);
            text(body, run.notice, width / 2, height - 93, GOLD);
        }
    }

    private void vitals(RunState run) {
        panel(12, 12, 240, 62);
        boolean low = run.lowHealth();
        if (low) {
            pulse.set(CRITICAL).lerp(CREAM, run.pulse());
            plate(19, 19, 226, 24, WARNING);
            rect(57, 23, 106, 16, pulse);
            plate(12, 78, 240, 29, WARNING);
            icon(Icon.HEALTH, 30, 92);
            String heal = gamepad ? "D-pad left to heal" : "Press 1 to heal";
            if (run.healthPotions == 0) heal = "No health potions";
            text(body, "LOW HP     " + heal, 141, 92, CREAM);
        }
        meter("HP", 31, run.health, run.maxHealth, low ? pulse : RED);
        meter("MP", 55, (int) run.mana, run.maxMana, BLUE);

        int y = low ? 111 : 78;
        boolean shield = run.has(Upgrade.AEGIS);
        if (shield) {
            plate(12, y, 117, 29, PANEL);
            int seconds = (int) Math.ceil(run.shieldCooldown);
            text(body, seconds > 0 ? "Shield   " + seconds + "s" : "Shield ready", 70, y + 13, seconds > 0 ? DIM : MINT);
            rect(16, y + 24, Math.round(109 * (1 - run.shieldCooldown / RunState.SHIELD_SECONDS)), 3, BLUE);
        }
        if (run.bloodRush > 0) {
            int x = shield ? 135 : 12;
            plate(x, y, 117, 29, PANEL);
            text(body, "Bloodlust  " + (int) Math.ceil(run.bloodRush) + "s", x + 58, y + 14, GOLD);
        }
    }

    private void rest(RunState run) {
        int x = width / 2;
        int seconds = (int) Math.ceil(run.restTime);
        Color tint = seconds <= 5 ? RED : MINT;
        panel(x - 122, 12, 244, 62);
        text(heading, "Stage " + (run.wave + 1) + " in " + seconds + "s", x, 29, tint);
        rect(x - 107, 41, 214, 3, INK);
        rect(x - 107, 41, Math.round(214 * run.restTime / RunState.BREAK_SECONDS), 3, tint);
        text(body, run.nextStage().title, x, 57, CREAM);
        if (run.restTime > RunState.BREAK_SECONDS - 2.5f) {
            panel(x - 122, 80, 244, 72);
            icon(run.stage().boss, x - 84, 116);
            text(heading, "Stage " + run.wave + " cleared!", x + 24, 105, GOLD);
            text(body, "Loot collected    +" + run.clearGold + " gold", x + 24, 130, MINT);
        } else {
            plate(x - 103, 78, 206, 29, PANEL);
            text(body, "Next boss    " + run.nextStage().bossName, x, 92, GOLD);
        }
    }

    private void drawMap(Vector2 hero) {
        int left = width - 173, top = 108;
        panel(width - 188, 82, 176, 216);
        shopMarker(left + 9, 96);
        text(body, "Shops", left + 40, 96, GOLD);
        rect(left + 91, 93, 7, 7, MINT);
        text(body, "You", left + 121, 96, MINT);
        rect(left - 1, top - 1, MAP_WIDTH + 2, MAP_HEIGHT + 2, EDGE);
        batch.setColor(Color.WHITE);
        batch.draw(minimap, left, height - top - MAP_HEIGHT);
        for (LandmarkShops.Site site : shops.sites) {
            int x = left + Math.round(site.position.x * scaleX);
            int y = top + MAP_HEIGHT - Math.round(site.position.y * scaleY);
            int labelX = MathUtils.clamp(x, left + 30, left + MAP_WIDTH - 30);
            int labelY = y < top + 18 ? y + 12 : y - 12;
            text(body, site.shop.title, labelX + 1, labelY + 1, INK);
            text(body, site.shop.title, labelX, labelY, CREAM);
            shopMarker(x, y);
        }
        int x = left + Math.round(hero.x * scaleX);
        int y = top + MAP_HEIGHT - Math.round(hero.y * scaleY);
        int radius = 5 + Math.round(MathUtils.sin(clock * 5));
        rect(x - radius, y - 1, radius * 2 + 1, 3, MINT);
        rect(x - 1, y - radius, 3, radius * 2 + 1, MINT);
        rect(x - 4, y - 4, 9, 9, INK);
        rect(x - 3, y - 3, 7, 7, MINT);
        rect(x - 1, y - 1, 3, 3, Color.WHITE);
        text(body, "Bazaar", left + 31, 243, GOLD);
        text(body, "Damage", left + 111, 243, CREAM);
        text(body, "Cottage", left + 31, 263, GOLD);
        text(body, "Defense", left + 111, 263, CREAM);
        text(body, "Well", left + 31, 283, GOLD);
        text(body, "Abilities", left + 111, 283, CREAM);
    }

    private void shopMarker(int x, int y) {
        plate(x - 5, y - 5, 11, 11, INK);
        rect(x - 4, y - 1, 9, 3, GOLD);
        rect(x - 1, y - 4, 3, 9, GOLD);
        rect(x - 2, y - 2, 5, 5, GOLD);
    }

    private void combat(RunState run) {
        int x = width / 2;
        panel(x - 122, 12, 244, 62);
        boolean boss = run.bossHealth > 0;
        text(body, run.wave + " / " + RunState.WAVES, x - 93, 32, DIM);
        text(heading, boss ? run.stage().bossName : run.stage().title, x + 22, 32, GOLD);
        if (boss) {
            float hp = run.bossHealth / (float) run.bossMax;
            gauge(x - 107, 49, 165, 11, hp, RED);
            text(body, (int) Math.ceil(100 * hp) + "%", x + 82, 55, CREAM);
        } else {
            String count = run.remaining + (run.remaining == 1 ? " foe left" : " foes left");
            text(body, count + "    /    " + run.kills + " defeated", x, 55, CREAM);
        }
        if (run.frenzy > 0 || run.chain > 0) {
            boolean frenzy = run.frenzy > 0;
            int time = Math.round(160 * (frenzy ? run.frenzy / 5f : run.chainTime / 4f));
            plate(x - 84, 78, 168, 29, PANEL);
            text(body, frenzy ? "TRIPLE SHOT" : "Kill chain    " + run.chain + " / 4", x, 90, frenzy ? GOLD : MINT);
            rect(x - 80, 102, time, 3, frenzy ? GOLD : MINT);
        }
    }

    private void meter(String name, int y, int value, int max, Color tint) {
        text(body, name, 39, y, tint);
        gauge(59, y - 6, 102, 12, value / (float) max, tint);
        text(body, value + " / " + max, 200, y, CREAM);
    }

    private void gauge(int x, int y, int w, int h, float fraction, Color tint) {
        int fill = Math.round((w - 4) * fraction);
        rect(x, y, w, h, INK);
        rect(x + 2, y + 2, fill, h - 4, tint);
        rect(x + 2, y + 2, fill, 1, CREAM);
        for (int i = 1; i < 4; i++) rect(x + w * i / 4, y + 2, 1, h - 4, PANEL);
    }

    private void hotbar(RunState run) {
        int x = width / 2 - 360, y = height - 68;
        panel(x, y, 720, 56);
        if (run.mode == Mode.REST) {
            key(gamepad ? "A" : "F", x + 34, y + 28, 28);
            text(body, "Trade", x + 80, y + 28, GOLD);
            key(gamepad ? "D-pad Up" : "Enter", x + 277, y + 28, 76);
            text(body, "Start stage early", x + 380, y + 28, MINT);
        }
        for (Ability spell : SPELLS) {
            if (run.mode == Mode.REST && spell != Ability.DASH) continue;
            int left = x + 12 + spell.ordinal() * 109;
            float cooldown = run.cooldown(spell);
            int mana = run.cost(spell);
            boolean low = run.mana < mana;
            String shortcut = gamepad ? PAD_SPELLS[spell.ordinal()] : spell.key;
            key(shortcut, left + 22, y + 25, gamepad ? 34 : spell == Ability.DASH ? 44 : 28);
            text(body, spell.label, left + 72, y + 16, cooldown > 0 ? DIM : CREAM);
            int tenths = (int) Math.ceil(cooldown * 10);
            String cost = mana == 0 ? "Free" : mana + " MP";
            String detail = cooldown > 0 ? tenths / 10 + "." + tenths % 10 + "s" : cost;
            text(body, detail, left + 72, y + 33, cooldown > 0 ? GOLD : low ? RED : BLUE);
            rect(left + 6, y + 45, 90, 3, INK);
            int fill = Math.round(90 * (1 - cooldown / run.duration(spell)));
            rect(left + 6, y + 45, fill, 3, low ? RED : MINT);
        }
        rect(x + 449, y + 11, 1, 34, EDGE);
        key(gamepad ? "B" : "Space", x + 488, y + 28, gamepad ? 28 : 54);
        text(body, "Jump", x + 540, y + 28, CREAM);
        rect(x + 567, y + 11, 1, 34, EDGE);
        potion(x + 589, y + 28, "1", Icon.HEALTH, run.healthPotions);
        potion(x + 657, y + 28, "2", Icon.MANA, run.manaPotions);
    }

    private void potion(int x, int y, String shortcut, Icon icon, int count) {
        if (gamepad) {
            // Highlight the side of the D-pad that drinks this potion.
            rect(x - 4, y - 11, 8, 22, INK);
            rect(x - 11, y - 4, 22, 8, INK);
            rect(x - 3, y - 10, 6, 20, EDGE);
            rect(x - 10, y - 3, 20, 6, EDGE);
            rect(icon == Icon.HEALTH ? x - 10 : x + 3, y - 3, 7, 6, GOLD);
        } else {
            key(shortcut, x, y, 22);
        }
        icon(icon, x + 24, y);
        text(body, String.valueOf(count), x + 44, y, count > 0 ? CREAM : DIM);
    }

    private int cardX(int index) {
        return width / 2 - CARD_WIDTH - GAP / 2 + index % 2 * (CARD_WIDTH + GAP);
    }

    private int cardY(int index) {
        return height / 2 - 84 + index / 2 * (CARD_HEIGHT + GAP);
    }

    int hoveredUpgrade() {
        layout();
        float x = Gdx.input.getX() * (float) width / Gdx.graphics.getWidth();
        float y = Gdx.input.getY() * (float) height / Gdx.graphics.getHeight();
        for (int i = 0; i < 4; i++) {
            if (x >= cardX(i) && x < cardX(i) + CARD_WIDTH && y >= cardY(i) && y < cardY(i) + CARD_HEIGHT) {
                return i;
            }
        }
        return -1;
    }

    private void shop(RunState run, int selected) {
        int x = width / 2, y = height / 2;
        panel(x - 280, y - 210, 560, 420);
        String context = run.intermission
                ? "Break paused    /    " + (int) Math.ceil(run.restTime) + "s until " + run.nextStage().title
                : "Battle paused    /    " + run.stage().title;
        text(body, context, x, y - 186, MINT);
        banner(run.shop.title, x, y - 151);
        text(body, "Damage   " + run.damage, x - 195, y - 108, CREAM);
        text(body, "HP   " + run.health + " / " + run.maxHealth, x - 67, y - 108, CREAM);
        text(body, "MP   " + (int) run.mana + " / " + run.maxMana, x + 69, y - 108, CREAM);
        icon(Icon.COIN, x + 168, y - 108);
        text(heading, run.coins + " gold", x + 212, y - 108, GOLD);
        for (int i = 0; i < run.shop.stock.length; i++) {
            card(run, i, selected == i);
        }
        String help = gamepad ? "D-pad or left stick to select. Press A to buy." : "Click an upgrade or press 1-4 to buy.";
        text(body, run.noticeTime > 0 ? run.notice : help, x, y + 145, CREAM);
        text(heading, gamepad ? "B    Leave shop" : "Enter    Leave shop", x, y + 179, MINT);
    }

    private void card(RunState run, int i, boolean hovered) {
        Upgrade upgrade = run.shop.stock[i];
        int x = cardX(i), y = cardY(i);
        int level = run.level(upgrade);
        boolean maxed = level >= upgrade.maxLevel;
        boolean unique = upgrade.maxLevel == 1;
        boolean afford = !maxed && run.coins >= run.price(upgrade);
        plate(x, y, CARD_WIDTH, CARD_HEIGHT, hovered ? GOLD : afford ? BRASS : EDGE);
        plate(x + 2, y + 2, CARD_WIDTH - 4, CARD_HEIGHT - 4, hovered ? HOVER : TILE);
        if (!gamepad || hovered) key(gamepad ? "A" : String.valueOf(i + 1), x + 24, y + 25, 24);
        icon(emblem(upgrade), x + 56, y + 25);
        text(heading, upgrade.label, x + (unique ? 134 : 107), y + 25, CREAM);
        for (int j = 0; j < upgrade.maxLevel; j++) {
            rect(x + 236 - (upgrade.maxLevel - j) * 16, y + 21, 12, 8, j < level ? MINT : INK);
        }
        text(body, upgrade.description, x + CARD_WIDTH / 2, y + 51, CREAM);
        String price = maxed ? (unique ? "Owned" : "Fully upgraded") : run.price(upgrade) + " gold";
        text(body, price, x + CARD_WIDTH / 2, y + 76, maxed ? MINT : afford ? GOLD : DIM);
    }

    private Icon emblem(Upgrade upgrade) {
        switch (upgrade) {
            case HEART: case LIFE: case RUSH: return Icon.HEALTH;
            case FOCUS: case FLOW: return Icon.MANA;
            case PRISM: case POWER: case FORK: case ECHO: return Icon.BOLT;
            case PHOENIX: case EXECUTE: return Icon.EMBER;
            default: return Icon.SPARK;
        }
    }

    private void pause(RunState run, boolean muted) {
        int x = width / 2, y = height / 2;
        panel(x - 288, y - 205, 576, 410);
        banner("Paused", x, y - 162);
        hint(x - 265, y - 82, gamepad ? "L stick" : "WASD", gamepad ? "Move" : "Move or use arrows");
        hint(x - 265, y - 42, gamepad ? "R stick" : "LMB", gamepad ? "Aim" : "Walk to cursor");
        hint(x - 265, y - 2, gamepad ? "ZR / Y" : "Q / RMB", "Hold to fire");
        hint(x - 265, y + 38, gamepad ? "ZL / X" : "Shift", "Dash along movement");
        hint(x - 265, y + 78, gamepad ? "B" : "Space", "Jump to dodge");
        hint(x + 12, y - 82, gamepad ? "L" : "E", "Slam and stun");
        hint(x + 12, y - 42, "R", "Piercing beam");
        hint(x + 12, y - 2, gamepad ? "D-pad L/R" : "1 / 2", "Health / mana potion");
        hint(x + 12, y + 38, gamepad ? "-" : "B", "Buy supplies anywhere");
        hint(x + 12, y + 78, gamepad ? "D-pad Dn" : "M", muted ? "Unmute sound" : "Mute sound");
        hint(x - 265, y + 118, gamepad ? "A" : "F", "Trade at a landmark");
        hint(x + 12, y + 118, gamepad ? "D-pad Up" : "Enter", "End break early");
        String tip = run.bossHealth > 0 ? run.stage().hint : "Four quick kills refill mana and grant triple shot for five seconds.";
        text(body, tip, x, y + 151, GOLD);
        text(heading, gamepad ? "+    Resume" : "Esc    Resume", x, y + 181, MINT);
    }

    private void hint(int x, int y, String shortcut, String description) {
        key(shortcut, x + 35, y, 70);
        body.setColor(CREAM);
        body.draw(batch, description, x + 86, height - y + body.getCapHeight() / 2);
    }

    private void result(RunState run) {
        boolean won = run.mode == Mode.WON;
        int x = width / 2, y = height / 2;
        int extra = won ? 40 : 0;
        panel(x - 235, y - 112 - extra, 470, 224 + extra * 2);
        banner(won ? "Victory" : "Defeat", x, y - 67 - extra);
        if (won) {
            for (int i = 0; i < STAGES.length; i++) {
                icon(STAGES[i].boss, x + (i - STAGES.length / 2) * 72, y - 44);
            }
        }
        y += extra;
        String result = won ? "Five bosses fell. The grove is safe." : "Stage " + run.wave + "    /    " + run.stage().title;
        text(heading, result, x, y - 20, CREAM);
        int seconds = (int) run.time;
        text(body, run.kills + " defeated", x - 129, y + 20, DIM);
        icon(Icon.COIN, x - 38, y + 20);
        text(body, run.coins + " gold", x + 6, y + 20, GOLD);
        text(body, seconds / 60 + "m " + seconds % 60 + "s", x + 129, y + 20, DIM);
        text(heading, gamepad ? "Press A to play again" : "Press Enter to play again", x, y + 70, MINT);
    }

    private void banner(String label, int x, int y) {
        for (int side = -1; side <= 1; side += 2) {
            rect(x + side * 155 - 25, y, 50, 1, BRASS);
            icon(Icon.SPARK, x + side * 117, y);
        }
        text(title, label, x, y + 3, INK);
        text(title, label, x, y, GOLD);
    }

    private void key(String label, int x, int y, int w) {
        plate(x - w / 2, y - 11, w, 24, EDGE);
        plate(x - w / 2 + 1, y - 10, w - 2, 21, INK);
        text(body, label, x, y, GOLD);
    }

    private void panel(int x, int y, int w, int h) {
        plate(x, y + 3, w, h, VEIL);
        plate(x, y, w, h, INK);
        plate(x + 2, y + 2, w - 4, h - 4, BRASS);
        plate(x + 3, y + 3, w - 6, h - 6, PANEL);
        rect(x + 7, y + 3, w - 14, 1, EDGE);
        rect(x + 4, y + 3, 3, 3, GOLD);
        rect(x + w - 7, y + 3, 3, 3, GOLD);
    }

    private void plate(int x, int y, int w, int h, Color tint) {
        rect(x + 3, y, w - 6, 3, tint);
        rect(x, y + 3, w, h - 6, tint);
        rect(x + 3, y + h - 3, w - 6, 3, tint);
    }

    private void rect(int x, int y, int w, int h, Color tint) {
        batch.setColor(tint);
        batch.draw(white, x, height - y - h, w, h);
    }

    private void icon(Icon icon, int x, int y) {
        TextureRegion region = art.get(icon, clock);
        batch.setColor(Color.WHITE);
        batch.draw(region, x - region.getRegionWidth() / 2, height - y - region.getRegionHeight() / 2);
    }

    private void text(BitmapFont font, String label, int x, int y, Color tint) {
        font.setColor(tint);
        font.draw(batch, label, x, height - y + font.getCapHeight() / 2, 0, Align.center, false);
    }

    @Override
    public void dispose() {
        minimap.dispose();
        body.dispose();
        heading.dispose();
        title.dispose();
        atlas.dispose();
    }
}
