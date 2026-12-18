package se.pedramfk.games.wizark;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;

import se.pedramfk.games.wizark.GroveArt.Icon;
import se.pedramfk.games.wizark.Gamepad.Action;
import se.pedramfk.games.wizark.RunState.Ability;
import se.pedramfk.games.wizark.RunState.Mode;
import se.pedramfk.games.wizark.RunState.Shop;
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
    private static final Action[] PAD_SPELLS = {Action.STRIKE, Action.DASH, Action.SLAM, Action.BEAM};
    private static final Upgrade[] MASTERY = {Upgrade.WIDE, Upgrade.RAMMING, Upgrade.QUAKE, Upgrade.CHANNEL};
    private static final int CARD_WIDTH = 250, GAP = 12;
    private static final int MAP_WIDTH = 146, MAP_HEIGHT = 136;
    private static final Color VIOLET = Color.valueOf("c59aff");
    private static final Color BROWN = Color.valueOf("c68956");
    private static final Shop[] MAP_SHOPS = {Shop.BAZAAR, Shop.COTTAGE, Shop.WELL, Shop.CAMP, Shop.SENTINEL};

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
    private final GlyphLayout measure = new GlyphLayout();
    private final Color pulse = new Color();
    private SpriteBatch batch;
    private boolean gamepad;
    private Gamepad pad;
    private int width, height;
    private int stockCount;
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

    void draw(SpriteBatch batch, RunState run, boolean muted, Gamepad pad,
              Vector2 hero, GroveTreasure treasure) {
        layout();
        clock += Gdx.graphics.getDeltaTime();
        this.batch = batch;
        this.pad = pad;
        gamepad = pad.active;
        batch.setProjectionMatrix(projection.setToOrtho2D(0, 0, width, height));
        batch.begin();
        if (run.mode == Mode.PLAYING || run.mode == Mode.REST) {
            status(run, muted);
            if (run.mode == Mode.REST) drawMap(run, hero, treasure);
            if (run.tutorial) lesson(run);
            hotbar(run);
        } else {
            rect(0, 0, width, height, VEIL);
            switch (run.mode) {
                case READY: welcome(run); break;
                case SHOP:
                    stockCount = run.shop.stock.length;
                    shop(run, gamepad ? pad.selectedUpgrade : hoveredUpgrade());
                    break;
                case PAUSED: pause(run, muted); break;
                case WON:
                case LOST: result(run); break;
            }
        }
        batch.setColor(Color.WHITE);
        batch.end();
    }

    private void welcome(RunState run) {
        int x = width / 2, y = height / 2;
        panel(x - 255, y - 180, 510, 360);
        banner("WIZARK", x, y - 131);
        icon(Icon.BRIAR_KING, x - 205, y - 132);
        icon(Icon.STORM_OWL, x + 205, y - 132);
        text(heading, "Defend the grove through " + RunState.WAVES + " waves", x, y - 89, CREAM);
        boolean saved = run.savedWave > 0;
        int hover = gamepad ? -1 : hoveredStart();
        startOption(0, gamepad ? "A" : "Enter", "New game",
                saved ? "Replace saved run" : "Start at wave 1", hover == 0, true);
        startOption(1, gamepad ? "Y" : "T", "Tutorial", "Practice with targets", hover == 1, true);
        startOption(2, gamepad ? "X" : "L", "Load game",
                saved ? "Wave " + run.savedWave : "No checkpoint yet", hover == 2, saved);
        text(body, run.noticeTime > 0 ? run.notice : "Autosaves at wave start and during breaks",
                x, y + 120, run.noticeTime > 0 ? GOLD : DIM);
        text(body, gamepad ? "+    Controls" : "Esc    Controls", x - 112, y + 149, MINT);
        mappingShortcut(x + 103, y + 149);
    }

    private void mappingShortcut(int x, int y) {
        plate(x - 88, y - 14, 176, 28, TILE);
        text(body, gamepad ? "R    Button mapping" : "C    Button mapping", x, y, MINT);
    }

    boolean overMappingShortcut(Mode mode) {
        layout();
        int x = width / 2 + (mode == Mode.READY ? 103 : 0);
        int y = height / 2 + (mode == Mode.READY ? 149 : 181);
        return Math.abs(mouseX() - x) <= 88 && Math.abs(mouseY() - y) <= 14;
    }

    private static final int MAPPING_WIDTH = 560, MAPPING_HEIGHT = 442;
    private static final int MAPPING_ROWS = Gamepad.ACTIONS.length / 2;

    private int mappingX(int index) {
        return width / 2 - 258 + (index / MAPPING_ROWS) * 264;
    }

    private int mappingY(int index) {
        return (height - MAPPING_HEIGHT) / 2 + 88 + (index % MAPPING_ROWS) * 36;
    }

    int mappingHit() {
        layout();
        float x = mouseX(), y = mouseY();
        for (int i = 0; i < Gamepad.ACTIONS.length; i++) {
            int left = mappingX(i), top = mappingY(i);
            if (x >= left && x <= left + 252 && y >= top && y <= top + 32) return i;
        }
        float footer = (height - MAPPING_HEIGHT) / 2 + 410;
        if (Math.abs(y - footer) > 15) return -1;
        if (Math.abs(x - (width / 2 - 128)) <= 110) return Gamepad.ACTIONS.length;
        if (Math.abs(x - (width / 2 + 128)) <= 110) return Gamepad.ACTIONS.length + 1;
        return -1;
    }

    void drawMappings(SpriteBatch batch, Gamepad pad, int selected, boolean capturing) {
        layout();
        this.batch = batch;
        batch.setProjectionMatrix(projection.setToOrtho2D(0, 0, width, height));
        batch.begin();
        rect(0, 0, width, height, VEIL);
        int center = width / 2, top = (height - MAPPING_HEIGHT) / 2;
        panel(center - MAPPING_WIDTH / 2, top, MAPPING_WIDTH, MAPPING_HEIGHT);
        text(title, "Button mapping", center, top + 32, GOLD);
        text(body, "Gameplay bindings apply across all runs. Menu controls are fixed.", center, top + 65, DIM);
        int hovered = pad.active ? -1 : mappingHit();
        for (int i = 0; i < Gamepad.ACTIONS.length; i++) {
            Action action = Gamepad.ACTIONS[i];
            int x = mappingX(i), y = mappingY(i);
            boolean highlighted = selected == i || (!capturing && hovered == i);
            plate(x, y, 252, 32, highlighted ? MINT : EDGE);
            plate(x + 2, y + 2, 248, 28, highlighted ? HOVER : TILE);
            text(heading, action.label, x + 96, y + 15, highlighted ? Color.WHITE : CREAM);
            key(capturing && selected == i ? "..." : pad.label(action), x + 217, y + 15, 54);
        }
        String help = "Arrows or D-pad to select. Enter, A, or click to change.";
        if (capturing) help = pad.connected()
                ? "Press a controller button. Its current action will swap with this one."
                : "Connect a controller, then press the button you want to use.";
        text(body, help, center, top + 365, capturing ? GOLD : CREAM);
        text(body, capturing ? "Press the current button to keep it, or use Cancel." : "Changes are saved automatically.",
                center, top + 385, DIM);
        if (!capturing) mappingFooter("Del / Y   Reset defaults", center - 128, top + 410);
        mappingFooter(capturing ? "Esc   Cancel" : "Esc / B   Back", center + 128, top + 410);
        batch.setColor(Color.WHITE);
        batch.end();
    }

    private void mappingFooter(String label, int x, int y) {
        plate(x - 110, y - 15, 220, 30, TILE);
        text(heading, label, x, y, MINT);
    }

    private int startY(int index) {
        return height / 2 - 60 + index * 54;
    }

    private void startOption(int index, String shortcut, String name, String detail, boolean hover, boolean enabled) {
        int x = width / 2, y = startY(index);
        boolean selected = enabled && hover;
        plate(x - 222, y, 444, 46, selected ? GOLD : EDGE);
        plate(x - 220, y + 2, 440, 42, selected ? HOVER : enabled ? TILE : PANEL);
        if (enabled) key(shortcut, x - 178, y + 22, 56);
        text(heading, name, x - 72, y + 22, enabled ? CREAM : DIM);
        text(body, detail, x + 109, y + 22, enabled ? MINT : DIM);
    }

    int hoveredStart() {
        layout();
        if (Math.abs(mouseX() - width / 2) > 222) return -1;
        float y = mouseY();
        for (int i = 0; i < 3; i++) {
            if (y >= startY(i) && y < startY(i) + 46) return i;
        }
        return -1;
    }

    private void status(RunState run, boolean muted) {
        vitals(run);
        if (run.tutorial) return;
        if (run.mode == Mode.REST) rest(run);
        else combat(run);

        int x = width - 122;
        panel(x - 110, 12, 220, 62);
        icon(Icon.COIN, x - 87, 32);
        text(heading, String.valueOf(run.coins), x - 55, 32, GOLD);
        key(gamepad ? pad.label(Action.SUPPLIES) : "B", x + 3, 32, gamepad ? 44 : 24);
        boolean canBuy = false;
        for (Upgrade upgrade : RunState.Shop.SUPPLIES.stock) {
            if (run.level(upgrade) < upgrade.maxLevel && run.coins >= run.price(upgrade)) canBuy = true;
        }
        text(heading, "Supplies", x + 62, 32, canBuy ? MINT : CREAM);
        text(body, "Damage  " + run.damage, x - 53, 56, DIM);
        String shortcut = gamepad ? pad.label(Action.PAUSE) + "   Pause" : "Esc   Pause";
        if (muted) shortcut = gamepad ? pad.label(Action.MUTE) + "   Unmute" : "M   Unmute";
        text(body, shortcut, x + 49, 56, DIM);

        if (run.noticeTime > 0) {
            measure.setText(body, run.notice);
            int half = Math.max(130, Math.round(measure.width / 2) + 15);
            plate(width / 2 - half, height - 108, half * 2, 30, INK);
            text(body, run.notice, width / 2, height - 93, GOLD);
        }
    }

    private void lesson(RunState run) {
        int x = width / 2, y = height - 143;
        panel(x - 122, 12, 244, 62);
        text(heading, "Training grounds", x, 32, GOLD);
        text(body, run.kills + (run.kills == 1 ? " target defeated" : " targets defeated"), x, 55, CREAM);
        panel(width - 232, 12, 220, 62);
        key(gamepad ? pad.label(Action.NEXT_WAVE) : "Enter", width - 179, 32, 74);
        text(body, "Start wave 1", width - 79, 32, MINT);
        text(body, gamepad ? pad.label(Action.PAUSE) + "    Controls" : "Esc    Controls", width - 122, 57, DIM);
        String task, tip;
        switch (run.lesson) {
            case 0:
                task = gamepad ? "Move with the left stick" : "Move with WASD or the arrows";
                tip = gamepad ? "Aim with the right stick as you move." : "Aim with the mouse as you move.";
                break;
            case 1:
                task = gamepad ? "Hold " + pad.labels(Action.STRIKE, Action.STRIKE_ALT) + " to fire" : "Hold Q or right mouse to fire";
                tip = "Aim at a target. Each strike costs " + run.cost(Ability.BOLT) + " MP.";
                break;
            case 2:
                task = gamepad ? "Dash with " + pad.labels(Action.DASH, Action.DASH_ALT) : "Dash with Shift";
                tip = "Dash along your movement or stand still to dash where you aim.";
                break;
            case 3:
                task = gamepad ? "Press " + pad.label(Action.SLAM) + " to slam" : "Press E to slam";
                tip = "Get close to stun targets and clear nearby projectiles.";
                break;
            case 4:
                task = "Press " + (gamepad ? pad.label(Action.BEAM) : "R") + " to cast a beam";
                tip = "Line up two targets to hit them both with a single cast.";
                break;
            case 5:
                task = gamepad ? "Jump with " + pad.label(Action.JUMP) : "Jump with Space";
                tip = "Time a jump to dodge incoming attacks.";
                break;
            case 6:
                task = gamepad ? "Press " + pad.label(Action.MANA) + " to drink mana" : "Press 2 to drink mana";
                tip = gamepad ? "Press " + pad.label(Action.HEAL) + " to drink a health potion." : "Press 1 to drink a health potion.";
                break;
            default:
                task = "Free practice";
                tip = gamepad ? "Try a combo or press " + pad.label(Action.NEXT_WAVE) + " to start wave 1." :
                        "Try a combo or press Enter to start wave 1.";
        }
        panel(x - 246, y, 492, 66);
        text(heading, task, x, y + 19, MINT);
        text(body, run.noticeTime > 0 ? run.notice : tip, x, y + 41, run.noticeTime > 0 ? GOLD : CREAM);
        for (int i = 0; i < 7; i++) {
            rect(x - 110 + i * 32, y + 55, 28, 3, i < run.lesson ? MINT : i == run.lesson ? GOLD : EDGE);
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
            String heal = "Press " + (gamepad ? pad.label(Action.HEAL) : "1") + " to heal";
            if (run.healthPotions == 0) heal = "No health potions";
            text(body, "LOW HP     " + heal, 141, 92, CREAM);
        }
        meter("HP", 31, run.health, run.maxHealth, low ? pulse : RED);
        meter("MP", 55, (int) run.mana, run.maxMana, BLUE);
        if (run.mode == Mode.REST) return;

        int y = low ? 111 : 78;
        boolean shield = run.has(Upgrade.AEGIS);
        if (shield) {
            plate(12, y, 117, 29, PANEL);
            int seconds = (int) Math.ceil(run.shieldCooldown);
            text(body, seconds > 0 ? "Shield   " + seconds + "s" : "Shield ready", 70, y + 13, seconds > 0 ? DIM : MINT);
            rect(16, y + 24, Math.round(109 * (1 - run.shieldCooldown / run.effect(Upgrade.AEGIS))), 3, BLUE);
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
        text(heading, "Wave " + (run.wave + 1) + " in " + seconds + "s", x, 29, tint);
        rect(x - 107, 41, 214, 3, INK);
        rect(x - 107, 41, Math.round(214 * run.restTime / RunState.BREAK_SECONDS), 3, tint);
        text(body, run.nextStage().title, x, 57, CREAM);
        if (run.restTime > RunState.BREAK_SECONDS - 2.5f) {
            panel(x - 122, 80, 244, 72);
            icon(run.stage().boss, x - 84, 116);
            text(heading, "Wave " + run.wave + " cleared!", x + 24, 105, GOLD);
            String bonus = run.wave % 5 == 0 ? "   +1 sigil" : "";
            text(body, "+" + run.clearGold + " gold" + bonus, x + 24, 130, MINT);
        } else {
            plate(x - 118, 78, 236, 29, PANEL);
            text(body, "Next boss    " + run.nextStage().bossName, x, 92, GOLD);
        }
    }

    private void drawMap(RunState run, Vector2 hero, GroveTreasure treasure) {
        // Move the panel away from the wizard at the east edge of the grove.
        boolean east = hero.x * scaleX > MAP_WIDTH * 0.75f;
        int left = east ? 27 : width - 173;
        int top = east && run.lowHealth() ? 138 : 108;
        panel(left - 15, top - 26, 176, 274);
        rect(left + 1, top - 15, 7, 7, MINT);
        text(body, "You", left + 24, top - 12, MINT);
        Vector2 key = treasure.keyPosition();
        Vector2 chest = treasure.chestPosition();
        if (chest != null) {
            keyMarker(left + 51, top - 12);
            text(body, key == null ? "Held" : "Key", left + 74, top - 12, GOLD);
            chestMarker(left + 99, top - 12);
            text(body, "Chest", left + 129, top - 12, CREAM);
        } else {
            text(body, "Loot collected", left + 98, top - 12, DIM);
        }
        rect(left - 1, top - 1, MAP_WIDTH + 2, MAP_HEIGHT + 2, EDGE);
        batch.setColor(Color.WHITE);
        batch.draw(minimap, left, height - top - MAP_HEIGHT);
        for (LandmarkShops.Site site : shops.sites) {
            int x = left + Math.round(site.position.x * scaleX);
            int y = top + MAP_HEIGHT - Math.round(site.position.y * scaleY);
            shopMarker(site.shop, x, y);
        }
        if (key != null) keyMarker(left + Math.round(key.x * scaleX), top + MAP_HEIGHT - Math.round(key.y * scaleY));
        if (chest != null) chestMarker(left + Math.round(chest.x * scaleX), top + MAP_HEIGHT - Math.round(chest.y * scaleY));
        int x = left + Math.round(hero.x * scaleX);
        int y = top + MAP_HEIGHT - Math.round(hero.y * scaleY);
        int radius = 5 + Math.round(MathUtils.sin(clock * 5));
        rect(x - radius, y - 1, radius * 2 + 1, 3, MINT);
        rect(x - 1, y - radius, 3, radius * 2 + 1, MINT);
        rect(x - 4, y - 4, 9, 9, INK);
        rect(x - 3, y - 3, 7, 7, MINT);
        rect(x - 1, y - 1, 3, 3, Color.WHITE);
        for (int i = 0; i < MAP_SHOPS.length; i++) {
            Shop shop = MAP_SHOPS[i];
            int row = top + MAP_HEIGHT + 19 + i * 20;
            shopMarker(shop, left + 4, row);
            String specialty;
            switch (shop) {
                case BAZAAR: specialty = "Damage"; break;
                case COTTAGE: specialty = "Defense"; break;
                case WELL: specialty = "Abilities"; break;
                case CAMP: specialty = "Skins"; break;
                default: specialty = run.sigils + (run.sigils == 1 ? " sigil" : " sigils");
            }
            text(body, shop == Shop.CAMP ? "Tent" : shop.title, left + 46, row, CREAM);
            text(body, specialty, left + 119, row, shop == Shop.SENTINEL && run.sigils > 0 ? MINT : DIM);
        }
    }

    private void shopMarker(Shop shop, int x, int y) {
        plate(x - 8, y - 8, 16, 16, INK);
        switch (shop) {
            case BAZAAR: text(body, "B", x, y, GOLD); break;
            case COTTAGE: text(body, "C", x, y, RED); break;
            case WELL: text(body, "W", x, y, BLUE); break;
            case CAMP: text(body, "T", x, y, MINT); break;
            case SENTINEL: text(body, "S", x, y, VIOLET); break;
        }
    }

    private void keyMarker(int x, int y) {
        rect(x - 7, y - 4, 8, 8, INK);
        rect(x, y - 2, 7, 6, INK);
        rect(x - 6, y - 3, 6, 6, GOLD);
        rect(x - 4, y - 1, 2, 2, INK);
        rect(x, y - 1, 6, 2, GOLD);
        rect(x + 4, y + 1, 2, 2, GOLD);
    }

    private void chestMarker(int x, int y) {
        rect(x - 7, y - 6, 14, 12, INK);
        rect(x - 5, y - 4, 10, 3, GOLD);
        rect(x - 5, y, 10, 4, BROWN);
        rect(x - 1, y - 1, 2, 3, CREAM);
    }

    private void combat(RunState run) {
        int x = width / 2;
        panel(x - 122, 12, 244, 62);
        boolean boss = run.bossHealth > 0;
        String number = run.wave > RunState.WAVES ? "Wave " + run.wave : run.wave + " / " + RunState.WAVES;
        text(body, number, x - 88, 32, DIM);
        String title = boss ? run.stage().bossName : run.stage().title;
        measure.setText(heading, title);
        text(measure.width <= 166 ? heading : body, title, x + 28, 32, GOLD);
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
            key(gamepad ? pad.label(Action.TRADE) : "F", x + 34, y + 28, gamepad ? 44 : 28);
            text(body, "Trade", x + 80, y + 28, GOLD);
            key(gamepad ? pad.label(Action.NEXT_WAVE) : "Enter", x + 277, y + 28, 76);
            text(body, "Start wave early", x + 380, y + 28, MINT);
        }
        for (Ability spell : SPELLS) {
            if (run.mode == Mode.REST && spell != Ability.DASH) continue;
            int left = x + 12 + spell.ordinal() * 109;
            float cooldown = run.cooldown(spell);
            int mana = run.cost(spell);
            boolean low = run.mana < mana;
            String shortcut = gamepad ? pad.label(PAD_SPELLS[spell.ordinal()]) : spell.key;
            key(shortcut, left + 22, y + 25, gamepad || spell == Ability.DASH ? 44 : 28);
            boolean mastered = run.has(MASTERY[spell.ordinal()]);
            boolean channeling = spell == Ability.BEAM && run.channelTime > 0;
            String label = spell == Ability.BEAM && mastered ? "Sunray" : spell.label;
            text(body, label, left + 72, y + 16, mastered ? VIOLET : cooldown > 0 ? DIM : CREAM);
            int tenths = (int) Math.ceil(cooldown * 10);
            String cost = mana == 0 ? "Free" : mana + " MP";
            String detail = cooldown > 0 ? tenths / 10 + "." + tenths % 10 + "s" : cost;
            text(body, channeling ? "35 / s" : detail, left + 72, y + 33,
                    channeling ? MINT : cooldown > 0 ? GOLD : low ? RED : BLUE);
            rect(left + 6, y + 45, 90, 3, INK);
            float ratio = channeling ? run.channelTime / RunState.CHANNEL_SECONDS : 1 - cooldown / run.duration(spell);
            rect(left + 6, y + 45, Math.round(90 * MathUtils.clamp(ratio, 0, 1)), 3, channeling ? VIOLET : low ? RED : MINT);
        }
        rect(x + 449, y + 11, 1, 34, EDGE);
        key(gamepad ? pad.label(Action.JUMP) : "Space", x + 488, y + 28, 54);
        text(body, "Jump", x + 540, y + 28, run.has(Upgrade.LEAP) ? VIOLET : CREAM);
        rect(x + 567, y + 11, 1, 34, EDGE);
        potion(x + 589, y + 28, gamepad ? pad.label(Action.HEAL) : "1", Icon.HEALTH, run.healthPotions);
        potion(x + 657, y + 28, gamepad ? pad.label(Action.MANA) : "2", Icon.MANA, run.manaPotions);
    }

    private void potion(int x, int y, String shortcut, Icon icon, int count) {
        key(shortcut, x, y, gamepad ? 36 : 22);
        icon(icon, x + 26, y);
        text(body, String.valueOf(count), x + 44, y, count == RunState.POTION_LIMIT ? MINT : count > 0 ? CREAM : DIM);
    }

    private int cardX(int index) {
        if (stockCount == 5 && index == 4) return width / 2 - CARD_WIDTH / 2;
        return width / 2 - CARD_WIDTH - GAP / 2 + index % 2 * (CARD_WIDTH + GAP);
    }

    private int cardY(int index) {
        return height / 2 + (stockCount > 4 ? -104 : -84) + index / 2 * (cardHeight() + GAP);
    }

    private int cardHeight() {
        return stockCount > 4 ? 76 : 96;
    }

    private float mouseX() {
        return Gdx.input.getX() * (float) width / Gdx.graphics.getWidth();
    }

    private float mouseY() {
        return Gdx.input.getY() * (float) height / Gdx.graphics.getHeight();
    }

    int hoveredUpgrade() {
        layout();
        float x = mouseX(), y = mouseY();
        for (int i = 0; i < stockCount; i++) {
            if (x >= cardX(i) && x < cardX(i) + CARD_WIDTH && y >= cardY(i) && y < cardY(i) + cardHeight()) {
                return i;
            }
        }
        return -1;
    }

    private void shop(RunState run, int selected) {
        int x = width / 2, y = height / 2;
        int extra = stockCount > 4 ? 20 : 0;
        panel(x - 280, y - 210 - extra, 560, 420 + 2 * extra);
        String context = run.intermission
                ? "Break paused    /    " + (int) Math.ceil(run.restTime) + "s until " + run.nextStage().title
                : "Battle paused    /    " + run.stage().title;
        text(body, context, x, y - 186 - extra, MINT);
        banner(run.shop.title, x, y - 151 - extra);
        int stats = y - 108 - extra;
        if (run.shop == Shop.SENTINEL) {
            text(body, "Earn one sigil every five waves", x - 82, stats, CREAM);
            icon(Icon.SPARK, x + 112, stats);
            text(heading, run.sigils + (run.sigils == 1 ? " sigil" : " sigils"), x + 170, stats, VIOLET);
        } else {
            if (run.shop == Shop.CAMP) {
                text(body, "Swap owned skins for free", x - 93, stats, CREAM);
            } else {
                text(body, "Damage   " + run.damage, x - 195, stats, CREAM);
                text(body, "HP   " + run.health + " / " + run.maxHealth, x - 67, stats, CREAM);
                text(body, "MP   " + (int) run.mana + " / " + run.maxMana, x + 69, stats, CREAM);
            }
            icon(Icon.COIN, x + 150, stats);
            text(heading, run.coins + " gold", x + 206, stats, GOLD);
        }
        for (int i = 0; i < stockCount; i++) {
            card(run, i, selected == i);
        }
        String action = run.shop == Shop.CAMP ? "buy or equip" : "upgrade";
        String help = gamepad ? "D-pad or left stick to select. Press A to " + action + "."
                : "Click a card or press 1-" + stockCount + " to " + action + ".";
        text(body, run.noticeTime > 0 ? run.notice : help, x, y + 145 + extra, CREAM);
        text(heading, gamepad ? "B    Leave shop" : "Enter    Leave shop", x, y + 179 + extra, MINT);
    }

    private void card(RunState run, int i, boolean hovered) {
        Upgrade upgrade = run.shop.stock[i];
        int x = cardX(i), y = cardY(i), h = cardHeight();
        int labelY = y + (h > 76 ? 25 : 19);
        int level = run.level(upgrade);
        boolean maxed = level >= upgrade.maxLevel;
        boolean unique = upgrade.maxLevel == 1;
        boolean sentinel = run.shop == Shop.SENTINEL;
        boolean camp = run.shop == Shop.CAMP;
        int funds = sentinel ? run.sigils : run.coins;
        boolean afford = !maxed && funds >= run.price(upgrade);
        boolean equipped = camp && run.equipped(upgrade);
        plate(x, y, CARD_WIDTH, h, hovered ? GOLD : equipped ? MINT : afford ? BRASS : EDGE);
        plate(x + 2, y + 2, CARD_WIDTH - 4, h - 4, hovered ? HOVER : TILE);
        if (!gamepad || hovered) key(gamepad ? "A" : String.valueOf(i + 1), x + 24, labelY, 24);
        if (camp) skinIcon(upgrade, x + 58, labelY);
        else icon(emblem(upgrade), x + 56, labelY);
        text(heading, upgrade.label, x + (unique ? 134 : 117), labelY, CREAM);
        if (!camp) {
            int spacing = Math.min(16, 62 / upgrade.maxLevel);
            for (int j = 0; j < upgrade.maxLevel; j++) {
                rect(x + 236 - (upgrade.maxLevel - j) * spacing, labelY - 4, spacing - 3, 8, j < level ? MINT : INK);
            }
        }
        String description = upgrade == Upgrade.CHANNEL && gamepad
                ? "Hold " + pad.label(Action.BEAM) + " to steer, 35 MP/s" : upgrade.describe(level);
        text(body, description, x + CARD_WIDTH / 2, y + h / 2 + 3, CREAM);
        String price = sentinel ? "1 sigil" : run.price(upgrade) + " gold";
        if (maxed) price = unique ? "Owned" : "Fully upgraded";
        if (maxed && camp) price = equipped ? "Equipped" : "Equip";
        text(body, price, x + CARD_WIDTH / 2, y + h - (h > 76 ? 20 : 15), maxed ? MINT : afford ? GOLD : DIM);
    }

    private void skinIcon(Upgrade skin, int x, int y) {
        if (skin == Upgrade.CLOAK || skin == Upgrade.JADE || skin == Upgrade.ROSE) {
            Color cloth = skin == Upgrade.CLOAK ? BLUE : skin == Upgrade.JADE ? MINT : RED;
            rect(x - 5, y - 9, 10, 4, cloth);
            rect(x - 7, y - 5, 14, 8, cloth);
            rect(x - 9, y + 3, 18, 5, cloth);
            rect(x - 9, y + 7, 18, 2, GOLD);
            rect(x - 3, y - 6, 6, 4, INK);
            rect(x - 1, y - 1, 2, 8, INK);
        } else {
            Color crystal = skin == Upgrade.STAFF ? MINT : skin == Upgrade.SOLAR ? GOLD : VIOLET;
            rect(x - 1, y - 4, 3, 15, BROWN);
            rect(x - 4, y - 2, 9, 2, GOLD);
            rect(x - 2, y - 10, 5, 8, crystal);
            rect(x - 4, y - 8, 9, 4, crystal);
            rect(x - 1, y - 8, 2, 3, CREAM);
        }
    }

    private Icon emblem(Upgrade upgrade) {
        switch (upgrade) {
            case HEART: case LIFE: case RUSH: return Icon.HEALTH;
            case FOCUS: case FLOW: return Icon.MANA;
            case PRISM: case POWER: case FORK: case ECHO: case CHANNEL: case WIDE: return Icon.BOLT;
            case PHOENIX: case EXECUTE: case QUAKE: case RAMMING: return Icon.EMBER;
            default: return Icon.SPARK;
        }
    }

    private void pause(RunState run, boolean muted) {
        int x = width / 2, y = height / 2;
        panel(x - 288, y - 205, 576, 410);
        banner("Paused", x, y - 162);
        hint(x - 265, y - 82, gamepad ? "L stick" : "WASD", gamepad ? "Move" : "Move or use arrows");
        hint(x - 265, y - 42, gamepad ? "R stick" : "LMB", gamepad ? "Aim" : "Walk to cursor");
        hint(x - 265, y - 2, gamepad ? pad.labels(Action.STRIKE, Action.STRIKE_ALT) : "Q / RMB", "Hold to fire");
        hint(x - 265, y + 38, gamepad ? pad.labels(Action.DASH, Action.DASH_ALT) : "Shift", "Dash along movement");
        hint(x - 265, y + 78, gamepad ? pad.label(Action.JUMP) : "Space", "Jump to dodge");
        hint(x + 12, y - 82, gamepad ? pad.label(Action.SLAM) : "E", "Slam and stun");
        hint(x + 12, y - 42, gamepad ? pad.label(Action.BEAM) : "R", run.has(Upgrade.CHANNEL) ? "Stand still, hold and aim" : "Piercing beam");
        hint(x + 12, y - 2, gamepad ? pad.labels(Action.HEAL, Action.MANA) : "1 / 2", "Health / mana potion");
        hint(x + 12, y + 38, gamepad ? pad.label(Action.SUPPLIES) : "B", "Buy supplies anywhere");
        hint(x + 12, y + 78, gamepad ? pad.label(Action.MUTE) : "M", muted ? "Unmute sound" : "Mute sound");
        hint(x - 265, y + 118, gamepad ? pad.label(Action.TRADE) : "F", "Trade at a landmark");
        String advance = run.tutorial ? "D-Up" : pad.label(Action.NEXT_WAVE);
        hint(x + 12, y + 118, gamepad ? advance : "Enter", run.tutorial ? "Start wave 1" : "End break early");
        String tip = run.bossHealth > 0 ? run.stage().hint : "Autosaves at wave start and during breaks";
        if (run.tutorial) tip = "Watch the potion count and mana cost of each spell.";
        text(body, run.noticeTime > 0 ? run.notice : tip, x, y + 151, GOLD);
        text(heading, gamepad ? "+    Resume" : "Esc    Resume", x - 183, y + 181, MINT);
        mappingShortcut(x, y + 181);
        text(heading, gamepad ? "-    Main menu" : "H    Main menu", x + 183, y + 181, CREAM);
    }

    private void hint(int x, int y, String shortcut, String description) {
        key(shortcut, x + 35, y, 78);
        body.setColor(CREAM);
        body.draw(batch, description, x + 86, height - y + body.getCapHeight() / 2);
    }

    private void result(RunState run) {
        boolean won = run.mode == Mode.WON;
        int x = width / 2, y = height / 2;
        panel(x - 235, y - 174, 470, 348);
        banner(won ? "Victory" : "Defeat", x, y - 129);
        icon(run.stage().boss, x, y - 60);
        String result = won ? "Wave " + run.wave + " cleared    /    " + run.stage().bossName
                : "Wave " + run.wave + "    /    " + run.stage().title;
        text(heading, result, x, y - 6, CREAM);
        int seconds = (int) run.time;
        text(body, run.kills + " defeated", x - 138, y + 29, DIM);
        icon(Icon.COIN, x - 45, y + 29);
        text(body, run.coins + " gold", x + 8, y + 29, GOLD);
        text(body, seconds / 60 + "m " + seconds % 60 + "s", x + 138, y + 29, DIM);
        rect(x - 198, y + 54, 396, 1, EDGE);
        String confirm = gamepad ? "A" : "Enter";
        if (won) {
            text(heading, confirm + "    Continue to wave " + (run.wave + 1), x, y + 85, MINT);
            text(body, "Next boss    " + run.nextStage().bossName, x, y + 110, DIM);
            text(body, gamepad ? "-    Main menu" : "H    Main menu", x, y + 143, CREAM);
        } else {
            text(heading, confirm + "    Main menu", x, y + 108, MINT);
        }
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
