package se.pedramfk.games.wizark;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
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
import se.pedramfk.games.wizark.RunState.Mode;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.WizardPreview;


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

    private static final int CARD_WIDTH = 250, GAP = 12;
    private static final int HERO_STEP = 136, HERO_HALF = 65;
    private static final int MAP_WIDTH = 146, MAP_HEIGHT = 136;
    private static final Color VIOLET = Color.valueOf("c59aff");
    private static final Color BROWN = Color.valueOf("c68956");

    private final GroveArt art;
    private final WizardPreview preview = new WizardPreview(), partnerPreview = new WizardPreview();
    private final WizardPreview[] portraits = new WizardPreview[Hero.ALL.length];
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
    private int stockCount, firstCard;
    private boolean outfits;
    private float clock, opacity = 1;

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

    void draw(SpriteBatch batch, Battle battle, boolean muted, LocalControls controls, OrthographicCamera camera,
              boolean cameraShake) {
        RunState run = battle.run;
        Gamepad pad = run.mode == Mode.SHOP ? controls.pad(battle.shopper) : controls.menu;
        layout();
        clock += Gdx.graphics.getDeltaTime();
        this.batch = batch;
        this.pad = pad;
        gamepad = pad.active;
        batch.setProjectionMatrix(projection.setToOrtho2D(0, 0, width, height));
        batch.begin();
        if (run.mode == Mode.PLAYING || run.mode == Mode.REST) {
            if (battle.multiplayer()) {
                multiplayer(battle, controls, camera);
            } else {
                status(run, muted);
                if (run.tutorial) lesson(run);
                hotbar(run);
            }
            drawMap(battle, camera);
        } else {
            rect(0, 0, width, height, VEIL);
            switch (run.mode) {
                case READY: welcome(run); break;
                case LOCAL:
                case DUEL_SETUP: matchupMenu(run, controls, battle.series); break;
                case SHOP:
                    RunState buyer = battle.fighters[battle.shopper].run;
                    outfits = buyer.shop.format == Shop.Format.OUTFITS;
                    firstCard = buyer.shop.pageStart(pad.selectedUpgrade);
                    stockCount = buyer.shop.visibleCount(buyer.hero, pad.selectedUpgrade);
                    shop(buyer, gamepad ? pad.selectedUpgrade : hoveredUpgrade(), battle.multiplayer() ? battle.shopper + 1 : 0);
                    break;
                case PAUSED:
                    if (battle.multiplayer()) localPause(battle, controls);
                    else pause(run, muted);
                    String shake = (gamepad ? "Y" : "V") + "    Camera shake   " + (cameraShake ? "ON" : "OFF");
                    boolean campaign = !battle.versus && !run.tutorial;
                    if (campaign) text(body, "Difficulty   " + run.difficulty.label, width / 2 - 112, height / 2 - 127, GOLD);
                    text(body, shake, width / 2 + (campaign ? 102 : 0), height / 2 - 127, MINT);
                    break;
                case WON:
                case LOST:
                    if (battle.series != null) duelUpgrades(battle);
                    else if (battle.versus) duelResult(battle);
                    else result(battle);
                    break;
            }
        }
        batch.setColor(Color.WHITE);
        batch.end();
    }

    private int difficultyY() {
        return height / 2 - 38;
    }

    private static final int DIFFICULTY_SLOT = 318 / Difficulty.ALL.length;

    private int difficultyX(Difficulty option) {
        return width / 2 - 93 + option.ordinal() * DIFFICULTY_SLOT;
    }

    Difficulty hoveredDifficulty() {
        layout();
        if (Math.abs(mouseY() - difficultyY()) > 17) return null;
        for (Difficulty option : Difficulty.ALL) {
            float offset = mouseX() - difficultyX(option);
            if (offset >= 0 && offset < DIFFICULTY_SLOT - 6) return option;
        }
        return null;
    }

    private void difficultySelector(RunState run) {
        Difficulty selected = run.difficulty;
        int x = width / 2, y = difficultyY();
        text(heading, "Difficulty", x - 160, y - 9, CREAM);
        text(body, gamepad ? "D-pad L / R" : "Left / Right", x - 160, y + 9, DIM);
        Difficulty hover = gamepad ? null : hoveredDifficulty();
        for (Difficulty option : Difficulty.ALL) {
            int left = difficultyX(option), w = DIFFICULTY_SLOT - 6;
            boolean active = selected == option;
            plate(left, y - 17, w, 34, active ? MINT : hover == option ? GOLD : EDGE);
            plate(left + 2, y - 15, w - 4, 30, active || hover == option ? HOVER : TILE);
            text(heading, option.label, left + w / 2, y, active ? MINT : CREAM);
        }
        String detail = run.mode == Mode.DUEL_SETUP ? "Difficulty changes CPU aim, speed and reaction time"
                : "Enemy HP " + selected.healthPercent + "%      Damage " + selected.damagePercent
                + "%      Speed " + selected.speedPercent + "%";
        text(body, detail, x, y + 32, GOLD);
    }

    private void welcome(RunState run) {
        int x = width / 2, y = height / 2;
        panel(x - 358, y - 230, 716, 460);
        banner("WIZARK", x, y - 205);
        text(body, run.hero.label + "   " + (run.hero.ordinal() + 1) + " / " + Hero.ALL.length, x + 261, y - 205, GOLD);
        int hovered = gamepad ? -1 : hoveredSoloHero();
        for (Hero hero : Hero.ALL) {
            int i = hero.ordinal(), cx = soloHeroX(i), cy = y - 122;
            boolean selected = hero == run.hero;
            Color color = selected ? MINT : hovered == i ? GOLD : EDGE;
            plate(cx - HERO_HALF, cy - 58, HERO_HALF * 2, 116, color);
            plate(cx - HERO_HALF + 2, cy - 56, HERO_HALF * 2 - 4, 112, selected || hovered == i ? HOVER : TILE);
            if (portraits[i] == null) portraits[i] = new WizardPreview();
            portraits[i].draw(batch, hero, Upgrade.CLOAK, Upgrade.STAFF, cx, height - cy + 16, 1.5f);
            text(heading, hero.label, cx, cy + 23, selected ? MINT : CREAM);
            text(body, Ability.SLAM.title(hero) + "   /   " + Ability.BEAM.title(hero), cx, cy + 43, DIM);
            if (selected) icon(Icon.CHECK, cx + HERO_HALF - 14, cy - 40);
        }
        text(body, gamepad ? "D-pad up/down" : "Q   Change hero", x - 261, y - 205, MINT);
        difficultySelector(run);
        boolean saved = run.soloCheckpoint != null;
        int hover = gamepad ? -1 : hoveredMenuOption();
        menuOption(0, gamepad ? "A" : "Enter", "New game",
                saved ? "Replace saved run" : "Defend the grove for " + RunState.WAVES + " waves", true, hover);
        menuOption(1, gamepad ? "Y" : "T", "Tutorial", "Practice as " + run.hero.label, true, hover);
        menuOption(2, gamepad ? "X" : "L", "Load game",
                saved ? run.soloCheckpoint : "No checkpoint yet", saved, hover);
        menuOption(3, gamepad ? "L" : "2", "Two players", "Co-op or versus", true, hover);
        boolean mirrorHover = !gamepad && overMirrorDuel();
        plate(x - 337, y + 155, 674, 34, mirrorHover ? GOLD : EDGE);
        plate(x - 335, y + 157, 670, 30, mirrorHover ? HOVER : TILE);
        key(gamepad ? "B" : "V", x - 293, y + 172, 56);
        text(heading, "Mirror Duel", x - 190, y + 172, CREAM);
        String mirror = "Choose your CPU rival   /   Earn upgrades each round";
        text(body, run.noticeTime > 0 ? run.notice : mirror, x + 84, y + 172, run.noticeTime > 0 ? GOLD : MINT);
        text(body, gamepad ? "+    Controls" : "Esc    Controls", x - 112, y + 207, MINT);
        mappingShortcut(x + 103, y + 207);
    }

    // Hero cards and menu actions share the same two column centers.
    private int menuX(int index) {
        return width / 2 + (index % 2 == 0 ? -171 : 171);
    }

    private int soloHeroX(int i) {
        return width / 2 + HERO_STEP * i - HERO_STEP * (Hero.ALL.length - 1) / 2;
    }

    int hoveredSoloHero() {
        layout();
        if (Math.abs(mouseY() - (height / 2 - 122)) > 58) return -1;
        for (int i = 0; i < Hero.ALL.length; i++) if (Math.abs(mouseX() - soloHeroX(i)) <= HERO_HALF) return i;
        return -1;
    }

    int hoveredHero() {
        layout();
        if (Math.abs(mouseY() - (height / 2 - 122)) > 58) return -1;
        for (int i = 0; i < 2; i++) if (Math.abs(mouseX() - menuX(i)) <= 166) return i;
        return -1;
    }

    private int menuY(int index) {
        return height / 2 + 46 + index / 2 * 73;
    }

    int hoveredMenuOption() {
        layout();
        for (int i = 0; i < 4; i++) {
            if (Math.abs(mouseX() - menuX(i)) <= 166 && Math.abs(mouseY() - menuY(i)) <= 31) return i;
        }
        return -1;
    }

    boolean overMirrorDuel() {
        layout();
        return Math.abs(mouseX() - width / 2) <= 337 && Math.abs(mouseY() - (height / 2 + 172)) <= 17;
    }

    private void menuOption(int i, String shortcut, String name, String detail, boolean enabled, int hover) {
        int x = menuX(i), y = menuY(i);
        boolean active = enabled && hover == i;
        plate(x - 166, y - 31, 332, 62, active ? GOLD : EDGE);
        plate(x - 164, y - 29, 328, 58, active ? HOVER : enabled ? TILE : PANEL);
        if (enabled) key(shortcut, x - 122, y, 56);
        text(heading, name, x + 24, y - 11, enabled ? CREAM : DIM);
        text(body, detail, x + 24, y + 11, enabled ? MINT : DIM);
    }

    private void heroCard(int index, Hero hero, boolean partner, Color border, boolean highlight) {
        int cx = menuX(index), cy = height / 2 - 122;
        plate(cx - 166, cy - 58, 332, 116, border);
        plate(cx - 164, cy - 56, 328, 112, highlight ? HOVER : TILE);
        plate(cx - 156, cy - 48, 86, 96, INK);
        WizardPreview portrait = index == 0 ? preview : partnerPreview;
        portrait.draw(batch, hero, partner ? Upgrade.ROSE : Upgrade.CLOAK,
                partner ? Upgrade.SOLAR : Upgrade.STAFF, cx - 113, height - cy - 4);
    }

    private void matchupMenu(RunState run, LocalControls controls, DuelSeries series) {
        boolean duel = series != null;
        int x = width / 2, y = height / 2;
        panel(x - 358, y - 230, 716, 460);
        banner(duel ? "Mirror Duel" : "Two players", x, y - 205);
        int hovered = gamepad ? -1 : hoveredHero();
        for (int i = 0; i < 2; i++) {
            int cx = menuX(i), cy = y - 122;
            Hero hero = duel ? series.heroes[i] : controls.heroes[i];
            Color color = i == 0 ? MINT : GOLD;
            boolean highlight = (!duel && controls.movingStick(i)) || hovered == i;
            heroCard(i, hero, i == 1, highlight ? CREAM : color, highlight);
            String name = duel ? (i == 0 ? "You" : "CPU") : "P" + (i + 1);
            text(heading, name + "   " + hero.label, cx + 46, cy - 37, color);
            text(body, duel ? hero.spellNames() : controls.device(i), cx + 46, cy - 17, DIM);
            text(body, hero.style, cx + 46, cy + 6, CREAM);
            String shortcut = gamepad ? (i == 0 ? "L" : "R") : (i == 0 ? "Q" : "J");
            key(duel ? shortcut : controls.heroShortcut(i), cx - 11, cy + 33, 32);
            text(body, "Change hero", cx + 62, cy + 33, color);
        }
        difficultySelector(run);
        int hover = gamepad ? -1 : hoveredMenuOption();
        if (duel) {
            String health = "You " + series.heroes[0].baseHealth(true) + " HP   CPU " + series.heroes[1].baseHealth(true) + " HP";
            menuOption(0, gamepad ? "A" : "Enter", "Start duel", health, true, hover);
            menuOption(1, gamepad ? "B" : "Esc", "Back", "Main menu", true, hover);
            text(heading, "Both heroes start with no upgrades", x, y + 118, MINT);
            text(body, "Each round, pick one of four upgrades tailored to your hero.", x, y + 151, CREAM);
            text(body, "Your picks last until you leave the duel. Campaign saves stay untouched.", x, y + 179, DIM);
            return;
        }
        boolean saved = run.coopCheckpoint != null;
        menuOption(0, gamepad ? "A" : "Enter", "New co-op", saved ? "Replace co-op save" : "Fight all 30 waves", true, hover);
        menuOption(1, gamepad ? "Y" : "V", "Versus", "Duel in the grove", true, hover);
        menuOption(2, gamepad ? "X" : "L", "Load co-op",
                saved ? run.coopCheckpoint : "No co-op save yet", saved, hover);
        menuOption(3, gamepad ? "B" : "Esc", "Back", "Main menu", true, hover);
        text(body, "Each player can pick any hero. Loading restores both saved heroes.", x, y + 176, CREAM);
        text(body, gamepad ? "Move a stick to highlight your player." : "Click a hero card or press Q for P1 and J for P2.",
                x, y + 202, MINT);
    }

    private void mappingShortcut(int x, int y) {
        plate(x - 88, y - 14, 176, 28, TILE);
        text(body, gamepad ? "R    Button mapping" : "C    Button mapping", x, y, MINT);
    }

    boolean overMappingShortcut(Mode mode) {
        layout();
        int x = width / 2 + (mode == Mode.READY ? 103 : 0);
        int y = height / 2 + (mode == Mode.READY ? 207 : 181);
        return Math.abs(mouseX() - x) <= 88 && Math.abs(mouseY() - y) <= 14;
    }

    private static final int MAPPING_WIDTH = 560, MAPPING_HEIGHT = 442;
    static final int MAPPING_ROWS = (Gamepad.ACTIONS.length + 1) / 2;

    private int mappingX(int index) {
        return width / 2 - 258 + (index / MAPPING_ROWS) * 264;
    }

    private int mappingY(int index) {
        return (height - MAPPING_HEIGHT) / 2 + 88 + (index % MAPPING_ROWS) * Math.min(36, 264 / MAPPING_ROWS);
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

    void drawMappings(SpriteBatch batch, Gamepad pad, Hero hero, int selected, boolean capturing) {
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
            text(heading, Ability.mappingLabel(action, hero), x + 96, y + 15, highlighted ? Color.WHITE : CREAM);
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

    private int screenX(OrthographicCamera camera, Vector2 pos) {
        return Math.round(width * (0.5f + (pos.x - camera.position.x) / (camera.viewportWidth * camera.zoom)));
    }

    private void multiplayer(Battle battle, LocalControls controls, OrthographicCamera camera) {
        RunState run = battle.run;
        int center = width / 2;
        if (battle.versus || run.intermission) {
            panel(center - 122, 12, 244, 62);
            if (battle.versus) {
                DuelSeries series = battle.series;
                String title = series == null ? "Versus" : "Round " + series.round() + "     " + series.wins + " - " + series.losses;
                text(heading, title, center, 31, GOLD);
                String status = battle.countdown > 0 ? "Ready in " + (int) Math.ceil(battle.countdown)
                        : run.time < 1 ? "Fight!" : (int) run.time + "s    /    Last hero standing";
                text(body, status, center, 55, CREAM);
            } else {
                text(heading, run.waygateOpen() ? run.area() : "Wave " + (run.wave + 1) + " in "
                        + (int) Math.ceil(run.restTime) + "s", center, 31, MINT);
                String reward = "+" + run.clearGold + " gold each" + (run.wave % 5 == 0 ? "   +1 sigil" : "");
                text(body, run.waygateOpen() ? "Gate to " + run.destination()
                        : battle.celebration > 0 ? reward : run.nextStage().title, center, 55, GOLD);
            }
        } else {
            combat(run, battle.kills(), false);
        }
        float scale = height / (camera.viewportHeight * camera.zoom);
        for (Fighter fighter : battle.fighters) {
            int i = fighter.index;
            Color color = i == 0 ? MINT : GOLD;
            RunState stats = fighter.run;
            int x = i == 0 ? 12 : width - 252;
            panel(x, 12, 240, 62);
            String tag = fighterTag(battle, i);
            text(heading, tag, x + 30, battle.versus ? 43 : 31, color);
            if (stats.lowHealth()) pulse.set(CRITICAL).lerp(CREAM, stats.pulse());
            gauge(x + 54, 24, 76, 13, stats.health / (float) stats.maxHealth, stats.lowHealth() ? pulse : RED);
            gauge(x + 54, 49, 76, 13, stats.mana / stats.maxMana, BLUE);
            text(body, String.valueOf(stats.health), x + 146, 30, CREAM);
            text(body, String.valueOf((int) stats.mana), x + 146, 55, CREAM);
            if (!battle.versus) {
                icon(Icon.COIN, x + 15, 55);
                text(body, String.valueOf(stats.coins), x + 37, 55, GOLD);
            }
            if (battle.mirror == null || i == 0) {
                key(controls.label(i, Action.HEAL), x + 182, 30, 38);
                key(controls.label(i, Action.MANA), x + 182, 55, 38);
            }
            icon(Icon.HEALTH, x + 211, 30);
            icon(Icon.MANA, x + 211, 55);
            potionCount(x + 226, 30, stats.healthPotions, stats.potionLimit());
            potionCount(x + 226, 55, stats.manaPotions, stats.potionLimit());
            potionTimer(x + 182, 43, stats.healDelay, RunState.HEAL_DELAY, RED);
            potionTimer(x + 182, 68, stats.manaDelay, RunState.MANA_DELAY, BLUE);

            // Screen-space tags stay legible even when the players are far apart.
            int tx = screenX(camera, fighter.pos);
            int clearance = fighter.pyre == null ? 44 : 66;
            int ty = Math.round(height / 2f - (fighter.pos.y + clearance - camera.position.y) * scale) - 15;
            Vector2 other = battle.other(fighter).pos;
            int half = battle.mirror != null ? 19 : 14;
            if (Math.abs(tx - screenX(camera, other)) < half * 2 + 2 && Math.abs(other.y - fighter.pos.y) * scale < 65) {
                tx += (fighter.pos.x < other.x || (fighter.pos.x == other.x && i == 0)) ? -25 : 25;
            }
            tx = MathUtils.clamp(tx, half + 1, width - half - 1);
            ty = Math.max(87, ty);
            plate(tx - half, ty - 10, half * 2, 20, INK);
            text(body, tag, tx, ty, color);
            rect(tx - 2, ty + 10, 4, 3, color);
            localBar(battle, fighter, controls, color);
        }
    }

    private String fighterTag(Battle battle, int index) {
        if (battle.mirror != null) return index == 0 ? "You" : "CPU";
        return index == 0 ? "P1" : "P2";
    }

    private void localBar(Battle battle, Fighter fighter, LocalControls controls, Color color) {
        int i = fighter.index, x = i == 0 ? 12 : width - 378, y = height - 63;
        RunState stats = fighter.run;
        boolean cpu = battle.mirror != null && i == 1;
        panel(x, y, 366, 53);
        rect(x + 8, y + 9, 3, 35, color);
        if (!fighter.alive()) {
            text(heading, "P" + (i + 1) + " down!   Stand in the ring to revive", x + 183, y + 19, color);
            gauge(x + 33, y + 32, 300, 10, fighter.rescue / Battle.RESCUE_TIME, MINT);
            return;
        }
        if (stats.intermission) {
            String shortcuts = controls.label(i, Action.TRADE) + "   Trade       " + controls.label(i, Action.SUPPLIES)
                    + "   Supplies";
            text(heading, shortcuts, x + 183, y + 16, color);
            if (Shop.SUPPLIES.complete(stats)) {
                measure.setText(heading, shortcuts);
                icon(Icon.CHECK, x + 195 + Math.round(measure.width / 2), y + 16);
            }
            text(body, stats.sigils + (stats.sigils == 1 ? " sigil       " : " sigils       ") + controls.label(i, Action.NEXT_WAVE) + "   Start wave",
                    x + 183, y + 35, CREAM);
        } else {
            int slotWidth = 276 / Ability.ALL.length;
            int barWidth = slotWidth - 13;
            for (Ability spell : Ability.ALL) {
                int cx = x + 14 + slotWidth / 2 + spell.ordinal() * slotWidth;
                float cooldown = stats.cooldown(spell);
                boolean low = stats.mana < stats.cost(spell);
                String label = spell.title(stats);
                text(body, label, cx, y + 13, cooldown > 0 ? DIM : CREAM);
                String key = cpu ? (low ? "Low MP" : "Ready") : controls.label(i, spell.action);
                int tenths = (int) Math.ceil(cooldown * 10);
                String detail = cooldown > 0 ? tenths / 10 + "." + tenths % 10 + "s" : key;
                boolean channel = spell == Ability.BEAM && stats.channelTime > 0;
                float ratio = channel ? stats.channelTime / stats.channelDuration() : 1 - cooldown / stats.duration(spell);
                text(body, channel ? Ability.CHANNEL_RATE + " / s" : detail, cx, y + 31, low ? RED : color);
                rect(cx - barWidth / 2, y + 42, barWidth, 3, INK);
                rect(cx - barWidth / 2, y + 42, Math.round(barWidth * ratio), 3, channel ? VIOLET : low ? RED : color);
            }
            text(body, cpu ? "Rival" : "Jump", x + 319, y + 13, CREAM);
            text(body, cpu ? "CPU" : controls.label(i, Action.JUMP), x + 319, y + 31, color);
        }
        if (cpu) return;
        if (stats.noticeTime > 0 || stats.lowHealth() || stats.frenzy > 0) {
            String notice = stats.noticeTime > 0 ? stats.notice : "Triple shot!";
            if (stats.lowHealth()) notice = "Low health!   " + healHint(stats, controls.label(i, Action.HEAL));
            plate(x, y - 27, 366, 24, stats.lowHealth() ? WARNING : INK);
            text(body, notice, x + 183, y - 16, CREAM);
        }
    }

    private void localPause(Battle battle, LocalControls controls) {
        int x = width / 2, y = height / 2;
        panel(x - 288, y - 205, 576, 410);
        banner("Paused", x, y - 162);
        for (int i = 0; i < 2; i++) {
            int left = x - 263 + 275 * i;
            Color color = i == 0 ? MINT : GOLD;
            RunState stats = battle.fighters[i].run;
            text(heading, fighterTag(battle, i) + "   " + stats.hero.label, left + 122, y - 103, color);
            if (battle.mirror != null && i == 1) {
                text(heading, "Mirror Duel   /   " + stats.difficulty.label, left + 122, y - 60, GOLD);
                text(body, "Knock out the CPU to win.", left + 122, y - 26, CREAM);
                text(body, "Collect red and blue drops", left + 122, y + 5, MINT);
                text(body, "to restore health and mana.", left + 122, y + 26, MINT);
                text(body, "Leaving resets the duel.", left + 122, y + 64, DIM);
                continue;
            }
            for (int j = 0; j < Ability.ALL.length; j++) {
                Ability spell = Ability.ALL[j];
                hint(left, y - 82 + 116 * j / Ability.ALL.length, controls.label(i, spell.action),
                        spell.title(stats) + "    " + stats.cost(spell) + " MP");
            }
            hint(left, y + 34, controls.label(i, Action.JUMP), "Jump");
            hint(left, y + 63, controls.label(i, Action.HEAL) + " / " + controls.label(i, Action.MANA), "HP / MP potions");
            if (battle.versus) {
                hint(left, y + 92, controls.pad(i).active ? "R stick" : i == 0 ? "Mouse" : "Auto", "Aim");
            } else {
                hint(left, y + 92, controls.label(i, Action.SUPPLIES) + " / " + controls.label(i, Action.TRADE),
                        "Supplies / trade");
            }
        }
        boolean tempest = battle.fighters[0].tempest != null || battle.fighters[1].tempest != null;
        boolean bastion = battle.fighters[0].bastion != null || battle.fighters[1].bastion != null;
        String tip = "Stand beside a fallen teammate to revive them.";
        if (battle.versus) tip = tempest ? "Dash out of the ring or jump to dodge Storm."
                : "Clear bolts with your area spell. Jump or dash to dodge.";
        if (bastion) {
            text(body, "Hold Ram to charge. Release to stun. Hold Tower and move the ring to build.", x, y + 121, CREAM);
        } else if (tempest) {
            String arc = battle.versus ? "Arc fires fast." : "Arc chains once.";
            text(body, arc + " Hold Storm, move the ring, then release to strike.", x, y + 121, CREAM);
        }
        text(body, battle.run.noticeTime > 0 ? battle.run.notice : tip, x, y + 144, GOLD);
        text(heading, gamepad ? "+    Resume" : "Esc    Resume", x - 183, y + 181, MINT);
        mappingShortcut(x, y + 181);
        text(heading, gamepad ? "-    Main menu" : "H    Main menu", x + 183, y + 181, CREAM);
    }

    private void duelUpgrades(Battle battle) {
        DuelSeries series = battle.series;
        int x = width / 2, y = height / 2;
        panel(x - 294, y - 220, 588, 440);
        String result = battle.fighters[0].alive() ? "You win!" : battle.fighters[1].alive() ? "You lose!" : "Draw!";
        banner(result, x, y - 184);
        text(heading, "You   " + series.wins, x - 138, y - 145, MINT);
        text(heading, "Round " + series.round(), x, y - 145, CREAM);
        text(heading, series.losses + "   CPU", x + 138, y - 145, GOLD);
        outfits = false;
        firstCard = 0;
        stockCount = series.choices.size();
        if (stockCount == 0) {
            text(heading, "Series complete", x, y - 42, MINT);
            text(body, "One or both heroes have fewer than four upgrades left.", x, y, CREAM);
            text(heading, gamepad ? "A    New series" : "Enter    New series", x, y + 66, GOLD);
        } else {
            RunState rival = battle.fighters[1].run;
            text(body, "Choose one for " + battle.run.hero.label, x - 131, y - 108, MINT);
            text(body, "CPU chose " + series.cpuPick.label(rival.hero) + " (rank " + (rival.level(series.cpuPick) + 1) + ")",
                    x + 131, y - 108, GOLD);
            for (int i = 0; i < stockCount; i++) {
                Upgrade item = series.choices.get(i);
                boolean selected = i == pad.selectedUpgrade;
                int left = cardX(i), top = cardY(i), cx = left + CARD_WIDTH / 2;
                plate(left, top, CARD_WIDTH, cardHeight(), selected ? MINT : EDGE);
                plate(left + 2, top + 2, CARD_WIDTH - 4, cardHeight() - 4, selected ? HOVER : TILE);
                if (!gamepad || selected) key(gamepad ? "A" : String.valueOf(i + 1), left + 22, top + 22, 24);
                icon(item.icon, left + 57, top + 22);
                text(heading, item.label(battle.run.hero), cx + 15, top + 22, CREAM);
                text(body, duelDescription(battle.run, item), cx, top + 49, CREAM);
                String rank = "Rank " + (battle.run.level(item) + 1) + " / " + item.maxLevel;
                if (DuelSeries.heroSpecific(battle.run.hero, item)) rank += "     " + battle.run.hero.label;
                text(body, rank, cx, top + 75, item == series.cpuPick ? GOLD : MINT);
            }
            text(body, gamepad ? "Stick or D-pad to select     A to choose" : "Click a card, press 1-4 or use arrows and Enter",
                    x, y + 151, CREAM);
        }
        text(body, (gamepad ? "-" : "H") + "    Leave duel and reset upgrades", x, y + 188, DIM);
    }

    private String duelDescription(RunState run, Upgrade item) {
        int rank = run.level(item) + 1;
        int value = item.effect(rank, true);
        switch (item) {
            case HEART: return "+" + (value - run.effect(item)) + " max HP";
            case FUEL: return "+" + value + " starting and max heat";
            case AEGIS: return "Block after " + Battle.DUEL_SHIELD_DELAY + "s, then every " + value + "s";
            case FOCUS: return "+" + (value - run.effect(item)) + " max MP, +1/s between casts";
            case LIFE: return "+" + value + " HP on hit, once per 2s";
            case RUSH: return "+" + value + "% speed for 4s on hit";
            case FLOW: return "Hit cuts CDs " + value + "ms, once per 2s";
            case SATCHEL: return "Start and carry +" + value + " of each";
            case CHANNEL:
                if (run.hero == Hero.WIZARD && rank > 1) return "+" + value + "% Sunray tick damage";
                return item.describe(run.hero, rank - 1, binding(Ability.BEAM), true);
            case TANGLE: return "+" + value / 2 + " ms Vine root in duels";
            default: return item.describe(run.hero, rank - 1, binding(Ability.BEAM), true);
        }
    }

    private void duelResult(Battle battle) {
        int x = width / 2, y = height / 2;
        panel(x - 220, y - 128, 440, 256);
        String result = "Draw!";
        if (battle.fighters[0].alive()) result = "P1 wins!";
        else if (battle.fighters[1].alive()) result = "P2 wins!";
        banner(result, x, y - 78);
        text(heading, fighterTag(battle, 0) + "    " + battle.run.health + " HP", x - 98, y - 20, MINT);
        text(heading, fighterTag(battle, 1) + "    " + battle.fighters[1].run.health + " HP", x + 98, y - 20, GOLD);
        rect(x - 182, y + 14, 364, 1, EDGE);
        text(heading, gamepad ? "A    Rematch" : "Enter    Rematch", x, y + 49, CREAM);
        text(body, gamepad ? "-    Main menu" : "H    Main menu", x, y + 89, DIM);
    }

    private void status(RunState run, boolean muted) {
        vitals(run);
        if (run.tutorial) return;
        if (run.mode == Mode.REST) rest(run);
        else combat(run, run.kills, true);

        int x = width - 122;
        panel(x - 110, 12, 220, 62);
        icon(Icon.COIN, x - 87, 32);
        text(heading, String.valueOf(run.coins), x - 55, 32, GOLD);
        key(gamepad ? pad.label(Action.SUPPLIES) : "B", x + 3, 32, gamepad ? 44 : 24);
        boolean canBuy = false;
        for (Upgrade upgrade : Shop.SUPPLIES.stock(run.hero)) {
            if (run.level(upgrade) < upgrade.maxLevel && run.coins >= run.price(upgrade)) canBuy = true;
        }
        text(heading, "Supplies", x + 62, 32, canBuy ? MINT : CREAM);
        if (Shop.SUPPLIES.complete(run)) icon(Icon.CHECK, x + (gamepad ? 23 : 15), 23);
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
        boolean tempest = run.hero == Hero.TEMPEST;
        String task, tip;
        switch (run.lesson) {
            case 0:
                task = gamepad ? "Move with the left stick" : "Move with WASD or the arrows";
                tip = gamepad ? "Aim with the right stick as you move." : "Aim with the mouse as you move.";
                break;
            case 1:
                task = "Hold " + binding(Ability.BOLT) + (gamepad ? "" : " or right mouse") + " to fire";
                tip = run.hero.hint(Ability.BOLT) + ". Each shot costs " + run.cost(Ability.BOLT) + " MP.";
                if (run.hero == Hero.BASTION) {
                    task = "Hold " + binding(Ability.BOLT) + " to ram. Release to stun.";
                    tip = "Rush through enemies to push them aside and slow them.";
                }
                break;
            case 2:
                task = Ability.DASH.title(run) + " with " + binding(Ability.DASH);
                tip = tempest ? "Surge through targets to shock them along your path."
                        : "Dash along your movement or stand still to dash where you aim.";
                if (run.hero == Hero.PYRE) tip = "Stoke adds one heat. Watch the orange sparks above your hat.";
                if (run.hero == Hero.DRUID) tip = "Sow leaves a seed where you started. Keep up to three seeds.";
                if (run.hero == Hero.BASTION) tip = "Dash is slower. Your armor reduces incoming damage by 20%.";
                break;
            case 3:
                task = "Press " + binding(Ability.SLAM) + " to cast " + Ability.SLAM.title(run);
                tip = tempest ? "Aim ahead to stun targets and clear shots with Nova."
                        : "Get close to stun targets and clear nearby projectiles.";
                if (run.hero == Hero.PYRE) tip = "Forge stuns nearby foes and leaves a burning circle.";
                if (run.hero == Hero.DRUID) tip = "Burst all seeds. Hitting a target with a seed heals you.";
                if (run.hero == Hero.BASTION) tip = "Tremor slows nearby foes and clears incoming bolts.";
                break;
            case 4:
                task = tempest ? "Hold " + binding(Ability.BEAM) + " to aim Storm"
                        : "Press " + binding(Ability.BEAM) + " to cast " + Ability.BEAM.title(run);
                tip = tempest ? "Move the ring with " + (gamepad ? "the left stick" : "WASD") + ". Release for three strikes."
                        : "Line up two targets to hit them both with a single cast.";
                if (run.hero == Hero.PYRE) tip = "Aim the cone. More heat makes Blaze wider and stronger.";
                if (run.hero == Hero.DRUID) tip = "Vine roots targets in a line and plants seeds for Bloom.";
                if (run.hero == Hero.BASTION) {
                    task = "Hold " + binding(Ability.BEAM) + " to place a tower";
                    tip = "Move the ring with " + (gamepad ? "the left stick" : "WASD") + ". Release on clear ground.";
                }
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
            String heal = healHint(run, gamepad ? pad.label(Action.HEAL) : "1");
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
        if (run.waygateOpen()) {
            panel(x - 122, 12, 244, 62);
            text(heading, run.area(), x, 30, MINT);
            text(body, "Gate to " + run.destination(), x, 55, GOLD);
            plate(x - 118, 78, 236, 29, PANEL);
            text(body, "Wave " + (run.wave + 1) + " when ready", x, 92, CREAM);
            return;
        }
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

    private void drawMap(Battle battle, OrthographicCamera camera) {
        RunState run = battle.run;
        boolean rest = run.intermission;
        int left = width - MAP_WIDTH - 27, top = 108;
        int panelHeight = rest ? 283 : 174;
        // The map stays north-up in one corner. Fade it when either wizard or a threat passes beneath it.
        for (Fighter fighter : battle.fighters) {
            if (underMap(fighter.pos, camera, panelHeight)) opacity = 0.22f;
        }
        for (Battle.Foe enemy : battle.foes) {
            if (underMap(enemy.pos, camera, panelHeight)) opacity = Math.min(opacity, 0.38f);
        }
        panel(left - 15, top - 26, 176, panelHeight);
        String area = battle.versus ? "Duel" : run.tutorial ? "Training" : run.area();
        text(body, area, left + MAP_WIDTH / 2, top - 12, run.level == 2 ? GOLD : MINT);
        rect(left - 1, top - 1, MAP_WIDTH + 2, MAP_HEIGHT + 2, EDGE);
        batch.setColor(1, 1, 1, opacity);
        batch.draw(minimap, left, height - top - MAP_HEIGHT);
        if (!battle.versus && !run.tutorial) {
            for (LandmarkShops.Site site : shops.sites) {
                int x = left + Math.round(site.position.x * scaleX);
                int y = top + MAP_HEIGHT - Math.round(site.position.y * scaleY);
                shopMarker(site.shop, x, y, battle.shopComplete(site.shop));
            }
            if (shops.gate != null) {
                gateMarker(left + Math.round(shops.gate.x * scaleX),
                        top + MAP_HEIGHT - Math.round(shops.gate.y * scaleY), run.waygateOpen());
            }
            Vector2 key = battle.treasure.keyPosition(), chest = battle.treasure.chestPosition();
            if (key != null) keyMarker(left + Math.round(key.x * scaleX), top + MAP_HEIGHT - Math.round(key.y * scaleY));
            if (chest != null) chestMarker(left + Math.round(chest.x * scaleX), top + MAP_HEIGHT - Math.round(chest.y * scaleY));
            if (rest) {
                int row = top + MAP_HEIGHT + 16;
                if (chest == null) text(body, "Loot collected", left + 73, row, DIM);
                else {
                    keyMarker(left + 8, row);
                    text(body, key == null ? "Held" : "Key", left + 40, row, GOLD);
                    chestMarker(left + 83, row);
                    text(body, "Chest", left + 119, row, CREAM);
                }
                int index = 0;
                int spacing = Math.min(22, 65 / Math.max(1, (shops.legend.size() + 1) / 2));
                for (Shop shop : shops.legend) {
                    int x = left + (index % 2) * 80;
                    int y = row + 22 + index / 2 * spacing;
                    shopMarker(shop, x + 3, y, battle.shopComplete(shop));
                    text(body, shop.title, x + 41, y, CREAM);
                    index++;
                }
                if (shops.gate != null) {
                    gateMarker(left + 6, row + 89, run.waygateOpen());
                    String info = run.waygateOpen() ? "Gate open" : "Gate after wave 30";
                    text(body, info, left + 85, row + 89, run.waygateOpen() ? MINT : DIM);
                }
            }
        }
        for (Battle.Drop drop : battle.drops) {
            if (drop.kind == Icon.COIN) continue;
            int x = left + Math.round(drop.pos.x * scaleX);
            int y = top + MAP_HEIGHT - Math.round(drop.pos.y * scaleY);
            rect(x - 2, y - 2, 5, 5, INK);
            rect(x - 1, y - 1, 3, 3, drop.kind == Icon.MANA ? BLUE : CREAM);
        }
        for (Battle.Foe enemy : battle.foes) {
            int x = left + Math.round(enemy.pos.x * scaleX);
            int y = top + MAP_HEIGHT - Math.round(enemy.pos.y * scaleY);
            int r = enemy.boss ? 4 : 2;
            rect(x - r - 1, y - r - 1, 2 * r + 3, 2 * r + 3, enemy.boss ? GOLD : INK);
            rect(x - r, y - r, 2 * r + 1, 2 * r + 1, RED);
        }
        for (Fighter fighter : battle.fighters) {
            int x = left + Math.round(fighter.pos.x * scaleX);
            int y = top + MAP_HEIGHT - Math.round(fighter.pos.y * scaleY);
            int radius = 5 + Math.round(MathUtils.sin(clock * 5));
            Color color = fighter.index == 0 ? MINT : GOLD;
            rect(x - radius, y - 1, radius * 2 + 1, 3, color);
            rect(x - 1, y - radius, 3, radius * 2 + 1, color);
            rect(x - 4, y - 4, 9, 9, INK);
            rect(x - 3, y - 3, 7, 7, color);
            rect(x - 1, y - 1, 3, 3, fighter.alive() ? Color.WHITE : RED);
        }
        opacity = 1;
    }

    private boolean underMap(Vector2 point, OrthographicCamera camera, int panelHeight) {
        if (screenX(camera, point) < width - 225) return false;
        float y = height * (0.5f - (point.y - camera.position.y) / (camera.viewportHeight * camera.zoom));
        return y >= 55 && y < 82 + panelHeight + 62;
    }

    private void gateMarker(int x, int y, boolean open) {
        int r = open ? 8 + Math.round(MathUtils.sin(clock * 5)) : 7;
        plate(x - r, y - r, r * 2, r * 2, open ? GOLD : INK);
        plate(x - 5, y - 6, 10, 12, open ? VIOLET : EDGE);
        rect(x - 2, y - 3, 4, 7, INK);
    }

    private void shopMarker(Shop shop, int x, int y, boolean complete) {
        plate(x - 8, y - 8, 16, 16, INK);
        text(body, shop.marker, x, y, shop.markerColor);
        if (complete) icon(Icon.CHECK, x - 8, y - 6);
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

    private void combat(RunState run, int kills, boolean showChain) {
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
            text(body, count + "    /    " + kills + " defeated", x, 55, CREAM);
        }
        if (showChain && (run.frenzy > 0 || run.chain > 0)) {
            boolean frenzy = run.frenzy > 0;
            int time = Math.round(160 * (frenzy ? run.frenzy / 5f : run.chainTime / 4f));
            plate(x - 84, 78, 168, 29, PANEL);
            String bonus = run.hero == Hero.BASTION ? "RAM +50%" : "TRIPLE SHOT";
            text(body, frenzy ? bonus : "Kill chain    " + run.chain + " / 4", x, 90, frenzy ? GOLD : MINT);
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
            text(body, run.waygateOpen() ? "Use" : "Trade", x + 80, y + 28, GOLD);
            key(gamepad ? pad.label(Action.NEXT_WAVE) : "Enter", x + 277, y + 28, 76);
            text(body, run.waygateOpen() ? "Start next wave" : "Start wave early", x + 380, y + 28, MINT);
        }
        boolean resting = run.mode == Mode.REST;
        int slotWidth = resting ? 109 : 436 / Ability.ALL.length;
        int barWidth = slotWidth - 19;
        for (Ability spell : Ability.ALL) {
            if (resting && spell != Ability.DASH) continue;
            int left = x + 12 + (resting ? 109 : spell.ordinal() * slotWidth);
            int caption = left + slotWidth / 2 + 18;
            float cooldown = run.cooldown(spell);
            int mana = run.cost(spell);
            boolean low = run.mana < mana;
            String shortcut = gamepad ? pad.label(spell.action) : spell.key();
            key(shortcut, left + Math.min(22, slotWidth / 5), y + 25, Math.min(slotWidth - 52, gamepad || shortcut.length() > 1 ? 44 : 28));
            boolean mastered = spell.mastered(run);
            boolean channeling = spell == Ability.BEAM && run.channelTime > 0;
            String label = spell.title(run);
            text(body, label, caption, y + 16, mastered ? VIOLET : cooldown > 0 ? DIM : CREAM);
            int tenths = (int) Math.ceil(cooldown * 10);
            String cost = mana == 0 ? "Free" : mana + " MP";
            String detail = cooldown > 0 ? tenths / 10 + "." + tenths % 10 + "s" : cost;
            text(body, channeling ? Ability.CHANNEL_RATE + " / s" : detail, caption, y + 33,
                    channeling ? MINT : cooldown > 0 ? GOLD : low ? RED : BLUE);
            rect(left + 6, y + 45, barWidth, 3, INK);
            float ratio = channeling ? run.channelTime / run.channelDuration() : 1 - cooldown / run.duration(spell);
            rect(left + 6, y + 45, Math.round(barWidth * MathUtils.clamp(ratio, 0, 1)), 3, channeling ? VIOLET : low ? RED : MINT);
        }
        rect(x + 449, y + 11, 1, 34, EDGE);
        key(gamepad ? pad.label(Action.JUMP) : "Space", x + 488, y + 28, 54);
        text(body, "Jump", x + 540, y + 28, run.has(Upgrade.LEAP) ? VIOLET : CREAM);
        rect(x + 567, y + 11, 1, 34, EDGE);
        potion(x + 589, y + 28, gamepad ? pad.label(Action.HEAL) : "1", Icon.HEALTH, run.healthPotions, run.potionLimit());
        potion(x + 657, y + 28, gamepad ? pad.label(Action.MANA) : "2", Icon.MANA, run.manaPotions, run.potionLimit());
        potionTimer(x + 607, y + 44, run.healDelay, RunState.HEAL_DELAY, RED);
        potionTimer(x + 675, y + 44, run.manaDelay, RunState.MANA_DELAY, BLUE);
    }

    private String healHint(RunState run, String shortcut) {
        if (run.healthPotions == 0) return "No health potions";
        if (run.healDelay > 0) return "Heal in " + MathUtils.ceil(run.healDelay) + "s";
        return "Press " + shortcut + " to heal";
    }

    private void potionTimer(int x, int y, float remaining, float duration, Color color) {
        if (remaining <= 0) return;
        rect(x - 26, y, 52, 3, INK);
        rect(x - 26, y, Math.round(52 * (1 - remaining / duration)), 3, color);
    }

    private void potion(int x, int y, String shortcut, Icon icon, int count, int limit) {
        key(shortcut, x, y, gamepad ? 36 : 22);
        icon(icon, x + 26, y);
        potionCount(x + 44, y, count, limit);
    }

    private void potionCount(int x, int y, int count, int limit) {
        text(body, String.valueOf(count), x, y, count == limit ? MINT : count > 0 ? CREAM : DIM);
    }

    private int cardX(int index) {
        if (outfits) return width / 2 - 334 + index % 2 * (CARD_WIDTH + GAP);
        if (stockCount % 2 == 1 && index == stockCount - 1) return width / 2 - CARD_WIDTH / 2;
        return width / 2 - CARD_WIDTH - GAP / 2 + index % 2 * (CARD_WIDTH + GAP);
    }

    private int cardY(int index) {
        if (outfits) return height / 2 - 102 + index / 2 * 51;
        return height / 2 + (stockCount > 4 ? -104 : -84) + index / 2 * (cardHeight() + GAP);
    }

    private int cardHeight() {
        if (outfits) return 45;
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
                return firstCard + i;
            }
        }
        return -1;
    }

    private void shop(RunState run, int selected, int buyer) {
        int x = width / 2, y = height / 2;
        int extra = outfits || stockCount > 4 ? 20 : 0;
        boolean camp = outfits;
        int halfWidth = camp ? 354 : 280;
        panel(x - halfWidth, y - 210 - extra, halfWidth * 2, 420 + 2 * extra);
        String context = run.waygateOpen() ? run.area() + "   /   Gate open"
                : run.intermission
                ? "Break paused    /    " + (int) Math.ceil(run.restTime) + "s until " + run.nextStage().title
                : "Battle paused    /    " + run.stage().title;
        if (buyer > 0) context = "P" + buyer + " shopping    /    " + context;
        text(body, context, x, y - 186 - extra, buyer == 2 ? GOLD : MINT);
        banner(run.shop.title, x, y - 151 - extra);
        boolean complete = run.shop.complete(run);
        if (complete) {
            measure.setText(title, run.shop.title);
            icon(Icon.CHECK, x + Math.round(measure.width / 2) + 14, y - 151 - extra);
        }
        int stats = y - 108 - extra;
        if (run.shop.format == Shop.Format.SIGILS) {
            text(body, "Earn one sigil every five waves", x - 82, stats, CREAM);
            icon(Icon.SPARK, x + 112, stats);
            text(heading, run.sigils + (run.sigils == 1 ? " sigil" : " sigils"), x + 170, stats, VIOLET);
        } else {
            if (camp) {
                text(heading, "Robes", x - 209, stats, MINT);
                text(heading, "Staffs", x + 53, stats, MINT);
                outfit(run, selected, x + 256, y);
            } else if (run.shop == Shop.FOUNTAIN && run.hero == Hero.WIZARD && !run.has(Upgrade.CHANNEL)) {
                text(body, "Sustain needs Sunray from Sentinel", x - 60, stats, CREAM);
            } else {
                text(body, "Damage   " + run.damage, x - 195, stats, CREAM);
                text(body, "HP   " + run.health + " / " + run.maxHealth, x - 67, stats, CREAM);
                text(body, "MP   " + (int) run.mana + " / " + run.maxMana, x + 69, stats, CREAM);
            }
            icon(Icon.COIN, x + (camp ? 198 : 150), stats);
            text(heading, run.coins + " gold", x + (camp ? 256 : 206), stats, GOLD);
        }
        for (int i = 0; i < stockCount; i++) {
            card(run, i, selected == firstCard + i);
        }
        String action = camp ? "buy or equip" : "upgrade";
        String help = gamepad ? "D-pad or left stick to select. Press A to " + action + "."
                : "Click a card or press " + (stockCount == 10 ? "1-9 or 0" : "1-" + stockCount) + " to " + action + ".";
        int total = run.shop.stock(run.hero).size();
        if (total > run.shop.pageSize()) {
            int pages = 1 + (total - 1) / run.shop.pageSize();
            help = "Page " + (1 + firstCard / run.shop.pageSize()) + " / " + pages
                    + (gamepad ? "    Scroll with D-pad    A to " : "    Left / right    Click to ") + action;
        }
        if (complete) help = camp ? "All outfits owned. Select a robe or staff to equip it." : "All upgrades purchased";
        text(body, run.noticeTime > 0 ? run.notice : help, x, y + 145 + extra, complete ? MINT : CREAM);
        text(heading, gamepad ? "B    Leave shop" : "Enter    Leave shop", x, y + 179 + extra, MINT);
    }

    private void outfit(RunState run, int selected, int x, int y) {
        Upgrade item = selected >= 0 ? run.shop.stock(run.hero).get(selected) : null;
        Upgrade robe = item != null && item.isRobe() ? item : run.robe;
        Upgrade staff = item != null && !item.isRobe() ? item : run.staff;
        plate(x - 72, y - 102, 144, 249, EDGE);
        plate(x - 70, y - 100, 140, 245, INK);
        text(heading, item == null || run.equipped(item) ? "Equipped" : "Preview", x, y - 82, GOLD);
        preview.draw(batch, run.hero, robe, staff, x, height - y + 14);
        text(body, robe.label, x, y + 52, robe.skinColor());
        text(body, staff.label, x, y + 73, staff.skinColor());
        rect(x - 56, y + 90, 112, 1, EDGE);
        text(body, "Swap owned", x, y + 108, DIM);
        text(body, "skins for free", x, y + 126, DIM);
    }

    private void card(RunState run, int i, boolean hovered) {
        Upgrade upgrade = run.shop.stock(run.hero).get(firstCard + i);
        int x = cardX(i), y = cardY(i), h = cardHeight();
        int labelY = y + (h > 76 ? 25 : 19);
        int level = run.level(upgrade);
        boolean maxed = level >= upgrade.maxLevel;
        boolean unique = upgrade.maxLevel == 1;
        boolean sentinel = run.shop.format == Shop.Format.SIGILS;
        boolean camp = outfits;
        int funds = run.shop.funds(run);
        boolean afford = !maxed && funds >= run.price(upgrade);
        boolean equipped = camp && run.equipped(upgrade);
        plate(x, y, CARD_WIDTH, h, hovered ? GOLD : equipped ? MINT : afford ? BRASS : EDGE);
        plate(x + 2, y + 2, CARD_WIDTH - 4, h - 4, hovered ? HOVER : TILE);
        if (camp) labelY = y + 22;
        if (!gamepad || hovered) key(gamepad ? "A" : String.valueOf((i + 1) % 10), x + 20, labelY, 24);
        if (camp) {
            skinIcon(upgrade, x + 46, labelY);
            text(body, upgrade.label, x + 112, labelY, CREAM);
            String price = maxed ? (equipped ? "Equipped" : "Equip") : run.price(upgrade) + " gold";
            text(body, price, x + 209, labelY, maxed ? MINT : afford ? GOLD : DIM);
            return;
        }
        icon(upgrade.icon, x + 56, labelY);
        text(heading, upgrade.label(run.hero), x + (unique ? 134 : 117), labelY, CREAM);
        int spacing = Math.min(16, 62 / upgrade.maxLevel);
        for (int j = 0; j < upgrade.maxLevel; j++) {
            rect(x + 236 - (upgrade.maxLevel - j) * spacing, labelY - 4, spacing - 3, 8, j < level ? MINT : INK);
        }
        String description = upgrade.describe(run.hero, level, binding(Ability.BEAM));
        text(body, description, x + CARD_WIDTH / 2, y + h / 2 + 3, CREAM);
        String price = run.price(upgrade) + (sentinel ? run.price(upgrade) == 1 ? " sigil" : " sigils" : " gold");
        if (maxed) price = unique ? "Owned" : "Fully upgraded";
        text(body, price, x + CARD_WIDTH / 2, y + h - (h > 76 ? 20 : 15), maxed ? MINT : afford ? GOLD : DIM);
    }

    private void skinIcon(Upgrade skin, int x, int y) {
        if (skin.isRobe()) {
            Color cloth = skin.skinColor();
            rect(x - 5, y - 9, 10, 4, cloth);
            rect(x - 7, y - 5, 14, 8, cloth);
            rect(x - 9, y + 3, 18, 5, cloth);
            rect(x - 9, y + 7, 18, 2, GOLD);
            rect(x - 3, y - 6, 6, 4, INK);
            rect(x - 1, y - 1, 2, 8, INK);
        } else {
            Color crystal = skin.skinColor();
            rect(x - 1, y - 4, 3, 15, BROWN);
            rect(x - 4, y - 2, 9, 2, GOLD);
            rect(x - 2, y - 10, 5, 8, crystal);
            rect(x - 4, y - 8, 9, 4, crystal);
            rect(x - 1, y - 8, 2, 3, CREAM);
        }
    }

    private String binding(Ability spell) {
        if (!gamepad) return spell.key();
        return spell.alternate == null ? pad.label(spell.action) : pad.labels(spell.action, spell.alternate);
    }

    private void pause(RunState run, boolean muted) {
        int x = width / 2, y = height / 2;
        panel(x - 288, y - 205, 576, 410);
        banner("Paused", x, y - 162);
        hint(x - 265, y - 82, gamepad ? "L stick" : "WASD", gamepad ? "Move" : "Move or use arrows");
        hint(x - 265, y - 42, gamepad ? "R stick" : "LMB", gamepad ? "Aim" : "Walk to cursor");
        hint(x - 265, y - 2, binding(Ability.BOLT) + (gamepad ? "" : " / RMB"), run.hero.hint(Ability.BOLT));
        hint(x - 265, y + 38, binding(Ability.DASH), run.hero.hint(Ability.DASH));
        hint(x - 265, y + 78, gamepad ? pad.label(Action.JUMP) : "Space", "Jump to dodge");
        hint(x + 12, y - 82, binding(Ability.SLAM), run.hero.hint(Ability.SLAM));
        String beamHint = run.has(Upgrade.CHANNEL) ? "Stand still, hold and aim" : "Piercing beam";
        if (run.has(Upgrade.QUICK_BEAM)) beamHint = run.has(Upgrade.CHANNEL) ? "Tap on move, hold to aim" : "Tap while moving";
        hint(x + 12, y - 42, binding(Ability.BEAM), run.hero == Hero.WIZARD ? beamHint : run.hero.hint(Ability.BEAM));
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

    private void result(Battle battle) {
        RunState run = battle.run;
        boolean won = run.mode == Mode.WON;
        int x = width / 2, y = height / 2;
        panel(x - 235, y - 174, 470, 348);
        banner(won ? "Victory" : "Defeat", x, y - 129);
        icon(run.stage().boss, x, y - 60);
        String result = won ? "Wave " + run.wave + " cleared    /    " + run.stage().bossName
                : "Wave " + run.wave + "    /    " + run.stage().title;
        text(heading, result, x, y - 6, CREAM);
        int seconds = (int) run.time;
        text(body, battle.kills() + " defeated", x - 138, y + 29, DIM);
        icon(Icon.COIN, x - 45, y + 29);
        text(body, battle.multiplayer() ? run.coins + " / " + battle.fighters[1].run.coins : run.coins + " gold", x + 8, y + 29, GOLD);
        text(body, seconds / 60 + "m " + seconds % 60 + "s", x + 138, y + 29, DIM);
        rect(x - 198, y + 54, 396, 1, EDGE);
        String confirm = gamepad ? "A" : "Enter";
        if (won) {
            text(heading, confirm + "    Explore or start wave " + (run.wave + 1), x, y + 82, MINT);
            text(body, "Waygate open to " + run.destination() + "   /   No time limit", x, y + 109, GOLD);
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
        batch.setColor(tint.r, tint.g, tint.b, tint.a * opacity);
        batch.draw(white, x, height - y - h, w, h);
    }

    private void icon(Icon icon, int x, int y) {
        TextureRegion region = art.get(icon, clock);
        batch.setColor(1, 1, 1, opacity);
        if (icon == Icon.SENTRY) {
            batch.draw(region, x - 8, height - y - 10, 16, 21);
            return;
        }
        batch.draw(region, x - region.getRegionWidth() / 2, height - y - region.getRegionHeight() / 2);
    }

    private void text(BitmapFont font, String label, int x, int y, Color tint) {
        font.setColor(tint.r, tint.g, tint.b, tint.a * opacity);
        font.draw(batch, label, x, height - y + font.getCapHeight() / 2, 0, Align.center, false);
    }

    @Override
    public void dispose() {
        preview.dispose();
        for (WizardPreview portrait : portraits) if (portrait != null) portrait.dispose();
        partnerPreview.dispose();
        minimap.dispose();
        body.dispose();
        heading.dispose();
        title.dispose();
        atlas.dispose();
    }
}
