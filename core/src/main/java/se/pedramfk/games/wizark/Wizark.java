package se.pedramfk.games.wizark;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Buttons;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.maps.MapLayer;
import com.badlogic.gdx.maps.MapObject;
import com.badlogic.gdx.maps.objects.PointMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTile;
import com.badlogic.gdx.maps.tiled.TiledMapTileSet;
import com.badlogic.gdx.maps.tiled.TmxMapLoader;
import com.badlogic.gdx.maps.tiled.objects.TiledMapTileMapObject;
import com.badlogic.gdx.maps.tiled.renderers.OrthogonalTiledMapRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.ScreenUtils;

import se.pedramfk.games.wizark.Gamepad.Action;
import se.pedramfk.games.wizark.Gamepad.Button;
import se.pedramfk.games.wizark.GroveSound.Cue;
import se.pedramfk.games.wizark.RunState.Ability;
import se.pedramfk.games.wizark.RunState.Mode;
import se.pedramfk.games.wizark.RunState.Shop;
import se.pedramfk.games.wizark.RunState.Upgrade;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;
import se.pedramfk.games.wizark.sprites.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;


public class Wizark extends ApplicationAdapter {

    private static final String MAP_PATH = "tiles/maps/level-1.tmx";
    private static final String TUTORIAL_PATH = "tiles/maps/tutorial-1.tmx";

    private SpriteBatch batch;
    private OrthographicCamera camera;
    private TiledMap map;
    private OrthogonalTiledMapRenderer mapRenderer;
    private Player player;
    private CollisionMap collisions;
    private GrovePaths paths;
    private GroveTreasure treasure;
    private LandmarkShops shops;
    private GroveArt art;
    private GroveSound sound;
    private GroveRenderer renderer;
    private GroveHud hud;
    private Battle battle;
    private Mode beforePause;
    private GroveSave save;
    private boolean mappingOpen, capturingButton;
    private int selectedBinding;
    private final Gamepad pad = new Gamepad();
    private final List<TiledMapTileMapObject> landmarks = new ArrayList<TiledMapTileMapObject>();

    @Override
    public void create() {
        batch = new SpriteBatch();
        camera = new OrthographicCamera();
        camera.setToOrtho(false, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());

        art = new GroveArt();
        sound = new GroveSound();
        renderer = new GroveRenderer(batch, art);
        save = new GroveSave(Gdx.app.getPreferences("wizark"));
        pad.loadBindings(Gdx.app.getPreferences("wizark-controller"));
        title();
    }

    private void title() {
        loadWorld(MAP_PATH, null);
        GroveSave.Checkpoint checkpoint = save.read();
        battle.run.savedWave = checkpoint == null ? 0 : checkpoint.run.wave;
    }

    private void loadWorld(String path, GroveSave.Checkpoint saved) {
        disposeWorld();
        landmarks.clear();
        pad.selectedUpgrade = 0;
        map = new TmxMapLoader().load(path);
        mapRenderer = new OrthogonalTiledMapRenderer(map, 1f, batch);
        setPixelArtFiltering();
        collectLandmarks();
        shops = new LandmarkShops(landmarks);
        int width = map.getProperties().get("width", Integer.class) * map.getProperties().get("tilewidth", Integer.class);
        int height = map.getProperties().get("height", Integer.class) * map.getProperties().get("tileheight", Integer.class);
        collisions = new CollisionMap(map, width, height);
        treasure = new GroveTreasure(map);
        if (saved != null) {
            treasure.restore(saved.props);
            collisions.refreshProps();
        }
        paths = new GrovePaths(collisions);
        player = new Player(map, collisions);
        RunState run = saved == null ? new RunState() : saved.run;
        if (saved != null) {
            player.restorePosition(saved.position);
            player.equip(run.robe, run.staff);
        }
        hud = new GroveHud(art, shops, collisions);
        battle = new Battle(collisions, paths, sound, player.getX(), player.getY(), run);
        battle.treasure = treasure;
        MapLayer markers = map.getLayers().get("Gameplay markers");
        if (markers != null) {
            for (MapObject object : markers.getObjects()) {
                if (object instanceof PointMapObject) battle.spawnPoints.add(((PointMapObject) object).getPoint());
            }
        }
        resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    @Override
    public void render() {
        float delta = Math.min(Gdx.graphics.getDeltaTime(), 0.05f);
        update(delta);
        sound.channel(battle.run.mode == Mode.PLAYING && battle.run.channelTime > 0);
        player.updateCamera(camera);
        // Keep shake out of mouse unprojection, depth sorting and screen-space menus.
        if (battle.run.mode == Mode.PLAYING && battle.shake > 0) {
            camera.position.add(MathUtils.random(-battle.shake, battle.shake), MathUtils.random(-battle.shake, battle.shake), 0);
            camera.update();
        }
        ScreenUtils.clear(0.045f, 0.075f, 0.13f, 1f);
        mapRenderer.setView(camera);
        batch.setColor(battle.run.stage().light);
        mapRenderer.render();
        batch.setColor(Color.WHITE);
        renderer.draw(battle, player, landmarks, camera, pad, shops);
        if (mappingOpen) hud.drawMappings(batch, pad, selectedBinding, capturingButton);
        else hud.draw(batch, battle.run, sound.muted, pad, battle.hero, treasure);
    }

    private void update(float dt) {
        RunState run = battle.run;
        pad.poll(run.mode == Mode.SHOP ? run.shop.stock.length : 0);
        if (mappingOpen) {
            updateMappings();
            return;
        }
        if ((run.mode == Mode.READY || run.mode == Mode.PAUSED)
                && (pressed(Keys.C) || pad.pressed(Button.R) || clickedMappings(run.mode))) {
            mappingOpen = true;
            capturingButton = false;
            selectedBinding = 0;
            return;
        }
        if (pad.disconnected && (run.mode == Mode.PLAYING || run.mode == Mode.REST)) {
            pause();
            return;
        }
        boolean playing = run.mode == Mode.PLAYING || run.mode == Mode.REST;
        if (pressed(Keys.M) || (playing && pad.pressed(Action.MUTE))) sound.muted = !sound.muted;
        boolean confirm = pressed(Keys.ENTER) || pad.pressed(Button.A);
        boolean pausePressed = pressed(Keys.ESCAPE) || (playing ? pad.pressed(Action.PAUSE) : pad.pressed(Button.PLUS));
        boolean menu = pressed(Keys.H) || pad.pressed(Button.MINUS);
        boolean skip = pressed(Keys.ENTER) || (playing ? pad.pressed(Action.NEXT_WAVE) : pad.pressed(Button.UP));
        if (run.tutorial && skip) {
            loadWorld(MAP_PATH, null);
            beginWave();
            return;
        }
        switch (run.mode) {
            case WON:
                if (menu) title();
                else if (confirm) {
                    run.mode = Mode.REST;
                    battle.celebration = 2;
                    save.write(battle);
                }
                return;
            case LOST:
                if (confirm || menu) title();
                return;
            case SHOP:
                shop(dt);
                return;
            case PAUSED:
                if (menu) title();
                else if (pausePressed || confirm || pad.pressed(Button.B)) run.mode = beforePause;
                return;
            case READY:
                run.noticeTime = Math.max(0, run.noticeTime - dt);
                if (pausePressed) pause();
                else startMenu(confirm);
                return;
            case PLAYING:
            case REST:
                if (pausePressed) {
                    pause();
                    return;
                }
                if (run.mode == Mode.REST && skip) {
                    nextStage();
                    return;
                } else if (!run.tutorial && (pressed(Keys.B) || pad.pressed(Action.SUPPLIES))) {
                    openShop(Shop.SUPPLIES);
                    return;
                } else if (!run.tutorial && (pressed(Keys.F) || pad.pressed(Action.TRADE))) {
                    LandmarkShops.Site site = shops.nearest(battle.hero);
                    if (site != null) {
                        openShop(site.shop);
                        return;
                    }
                    run.notice("Move closer to a marked shop");
                }
        }
        boolean holdBeam = Gdx.input.isKeyPressed(Keys.R) || pad.down(Action.BEAM);
        player.channel(run.channelTime > 0 && holdBeam, battle.rayDirection);
        player.update(dt, camera, pad.active ? pad.move : null, pad.aim, run.speedMultiplier());
        battle.moveHero(player.getX(), player.getY(), player.dashing(), player.getAim(), holdBeam);
        boolean heal = pressed(Keys.NUM_1) || pad.pressed(Action.HEAL);
        boolean restore = pressed(Keys.NUM_2) || pad.pressed(Action.MANA);
        boolean drank = (heal || restore) && run.drink(heal);
        if (drank) {
            sound.play(Cue.POTION);
            if (run.tutorial && run.lesson == 6 && !heal) run.lesson++;
        }
        if (!player.casting() && !player.jumping()) {
            if (pressed(Keys.SPACE) || pad.pressed(Action.JUMP)) {
                player.jump(run.has(Upgrade.LEAP));
                if (run.tutorial && run.lesson == 5) run.lesson++;
                sound.play(Cue.JUMP);
            } else {
                Ability spell = requestedSpell();
                if (spell != null && (!run.intermission || spell == Ability.DASH)
                        && battle.cast(spell, player.getAim())) player.cast(spell);
            }
        }
        boolean collected = treasure.update(battle, sound);
        if (run.intermission) {
            battle.rest(dt);
            if (run.restTime <= 0) nextStage();
            else if (drank || collected) save.write(battle);
        } else {
            battle.update(dt, player.evading());
            if (run.intermission) save.write(battle);
        }
    }

    private boolean clickedMappings(Mode mode) {
        return Gdx.input.isButtonJustPressed(Buttons.LEFT) && hud.overMappingShortcut(mode);
    }

    private void updateMappings() {
        int clicked = Gdx.input.isButtonJustPressed(Buttons.LEFT) ? hud.mappingHit() : -1;
        if (capturingButton) {
            if (pressed(Keys.ESCAPE) || clicked == Gamepad.ACTIONS.length + 1) {
                capturingButton = false;
                return;
            }
            Button chosen = pad.newlyPressedButton();
            if (chosen != null) {
                pad.bind(Gamepad.ACTIONS[selectedBinding], chosen);
                capturingButton = false;
            }
            return;
        }

        if (pressed(Keys.ESCAPE) || pad.pressed(Button.B) || clicked == Gamepad.ACTIONS.length + 1) {
            mappingOpen = false;
        } else if (pressed(Keys.FORWARD_DEL) || pressed(Keys.BACKSPACE)
                || pad.pressed(Button.Y) || clicked == Gamepad.ACTIONS.length) {
            pad.resetBindings();
        } else if (clicked >= 0) {
            selectedBinding = clicked;
            capturingButton = true;
        } else if (pressed(Keys.ENTER) || pad.pressed(Button.A)) {
            capturingButton = true;
        } else {
            int rows = Gamepad.ACTIONS.length / 2;
            int row = selectedBinding % rows;
            int column = selectedBinding / rows;
            if (pressed(Keys.UP) || pad.pressed(Button.UP)) row = (row + rows - 1) % rows;
            if (pressed(Keys.DOWN) || pad.pressed(Button.DOWN)) row = (row + 1) % rows;
            if (pressed(Keys.LEFT) || pad.pressed(Button.LEFT)) column = 0;
            if (pressed(Keys.RIGHT) || pad.pressed(Button.RIGHT)) column = 1;
            selectedBinding = column * rows + row;
        }
    }

    private void startMenu(boolean confirm) {
        int clicked = Gdx.input.isButtonJustPressed(Buttons.LEFT) ? hud.hoveredStart() : -1;
        if (pressed(Keys.T) || pad.pressed(Button.Y) || pad.pressed(Button.ZR) || clicked == 1) {
            loadWorld(TUTORIAL_PATH, null);
            battle.startTutorial();
        } else if (pressed(Keys.L) || pad.pressed(Button.X) || pad.pressed(Button.ZL) || clicked == 2) {
            GroveSave.Checkpoint saved = save.read();
            if (saved == null) {
                battle.run.notice("No saved run available");
                return;
            }
            loadWorld(MAP_PATH, saved);
            if (!battle.run.intermission) battle.startWave();
        } else if (confirm || clicked == 0) {
            beginWave();
        }
    }

    private void beginWave() {
        battle.startWave();
        save.write(battle);
    }

    private void nextStage() {
        int location = battle.run.nextStage().location;
        player.relocate(map, location == 1 ? "spawn" : "stage-" + location);
        battle.hero.set(player.getX(), player.getY());
        beginWave();
    }

    private void openShop(Shop shop) {
        pad.selectedUpgrade = 0;
        battle.run.openShop(shop);
    }

    private Ability requestedSpell() {
        if (pressed(Keys.SHIFT_LEFT) || pressed(Keys.SHIFT_RIGHT)
                || pad.pressed(Action.DASH) || pad.pressed(Action.DASH_ALT)) return Ability.DASH;
        if (pressed(Keys.E) || pad.pressed(Action.SLAM)) return Ability.SLAM;
        if (pressed(Keys.R) || pad.pressed(Action.BEAM)) return Ability.BEAM;
        if (Gdx.input.isButtonPressed(Buttons.RIGHT) || Gdx.input.isKeyPressed(Keys.Q) || pad.down(Action.STRIKE)
                || pad.down(Action.STRIKE_ALT)) return Ability.BOLT;
        return null;
    }

    private static boolean pressed(int key) {
        return Gdx.input.isKeyJustPressed(key);
    }

    private void shop(float dt) {
        RunState run = battle.run;
        run.noticeTime = Math.max(0, run.noticeTime - dt);
        if (pressed(Keys.ENTER) || pressed(Keys.ESCAPE) || pressed(Keys.B)
                || pad.pressed(Button.B) || pad.pressed(Button.MINUS) || pad.pressed(Button.PLUS)) {
            run.closeShop();
            return;
        }
        int choice = Gdx.input.isButtonJustPressed(Buttons.LEFT) ? hud.hoveredUpgrade() : -1;
        if (pad.pressed(Button.A)) choice = pad.selectedUpgrade;
        for (int i = 0; i < run.shop.stock.length; i++) {
            if (pressed(Keys.NUM_1 + i)) choice = i;
        }
        if (choice < 0 || choice >= run.shop.stock.length) return;
        Upgrade upgrade = run.shop.stock[choice];
        if (run.buy(upgrade)) {
            sound.play(Cue.BUY);
            if (run.shop == Shop.CAMP) player.equip(run.robe, run.staff);
            run.notice(upgrade.label + (upgrade.maxLevel == 1 ? " equipped!" : " upgraded to " + run.level(upgrade)));
            if (run.intermission) save.write(battle);
        } else if (run.equipped(upgrade)) {
            run.notice("Already equipped");
        } else if (run.level(upgrade) == upgrade.maxLevel && run.shop != Shop.CAMP) {
            run.notice("Fully upgraded");
        } else {
            run.notice(run.shop == Shop.SENTINEL ? "Earn a sigil every five waves" : "Need more gold");
        }
    }

    @Override
    public void pause() {
        if (battle != null && (battle.run.mode == Mode.PLAYING || battle.run.mode == Mode.READY || battle.run.mode == Mode.REST)) {
            beforePause = battle.run.mode;
            sound.channel(false);
            if (battle.run.intermission) save.write(battle);
            battle.run.mode = Mode.PAUSED;
        }
    }

    private void setPixelArtFiltering() {
        for (TiledMapTileSet tileset : map.getTileSets()) {
            for (TiledMapTile tile : tileset) {
                if (tile.getTextureRegion() != null) {
                    tile.getTextureRegion().getTexture().setFilter(TextureFilter.Nearest, TextureFilter.Nearest);
                }
            }
        }
    }

    private void collectLandmarks() {
        MapLayer layer = map.getLayers().get("Landmarks");
        if (layer == null) {
            return;
        }
        for (MapObject object : layer.getObjects()) {
            if (object instanceof TiledMapTileMapObject) {
                TiledMapTileMapObject landmark = (TiledMapTileMapObject) object;
                // The landmarks tileset uses Tiled's bottom-center alignment.
                landmark.setX(landmark.getX() - landmark.getTextureRegion().getRegionWidth() * landmark.getScaleX() / 2f);
                landmarks.add(landmark);
            }
        }
        landmarks.sort(Comparator.comparingDouble(TiledMapTileMapObject::getY).reversed());
    }

    @Override
    public void resize(int width, int height) {
        if (camera != null && width > 0 && height > 0) {
            float scale = Math.min(width / 736f, height / 520f);
            camera.viewportWidth = width / scale;
            camera.viewportHeight = height / scale;
            if (player != null) {
                player.updateCamera(camera);
            }
        }
    }

    @Override
    public void dispose() {
        if (battle != null && battle.run.intermission) save.write(battle);
        disposeWorld();
        if (renderer != null) renderer.dispose();
        if (art != null) art.dispose();
        if (sound != null) sound.dispose();
        if (batch != null) batch.dispose();
    }

    private void disposeWorld() {
        if (hud != null) hud.dispose();
        if (mapRenderer != null) mapRenderer.dispose();
        if (map != null) map.dispose();
        if (player != null) player.dispose();
    }

}
