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
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTile;
import com.badlogic.gdx.maps.tiled.TiledMapTileSet;
import com.badlogic.gdx.maps.tiled.TmxMapLoader;
import com.badlogic.gdx.maps.tiled.objects.TiledMapTileMapObject;
import com.badlogic.gdx.maps.tiled.renderers.OrthogonalTiledMapRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.ScreenUtils;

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
    private final Gamepad pad = new Gamepad();
    private final List<TiledMapTileMapObject> landmarks = new ArrayList<TiledMapTileMapObject>();

    @Override
    public void create() {
        batch = new SpriteBatch();
        camera = new OrthographicCamera();
        camera.setToOrtho(false, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());

        map = new TmxMapLoader().load(MAP_PATH);
        mapRenderer = new OrthogonalTiledMapRenderer(map, 1f, batch);
        setPixelArtFiltering();
        collectLandmarks();
        shops = new LandmarkShops(landmarks);
        int width = map.getProperties().get("width", Integer.class) * map.getProperties().get("tilewidth", Integer.class);
        int height = map.getProperties().get("height", Integer.class) * map.getProperties().get("tileheight", Integer.class);
        collisions = new CollisionMap(map, width, height);
        paths = new GrovePaths(collisions);
        treasure = new GroveTreasure(map);
        player = new Player(map, collisions);
        art = new GroveArt();
        sound = new GroveSound();
        renderer = new GroveRenderer(batch, art);
        hud = new GroveHud(art, shops, collisions);
        battle = new Battle(collisions, paths, sound, player.getX(), player.getY());
        resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    @Override
    public void render() {
        float delta = Math.min(Gdx.graphics.getDeltaTime(), 0.05f);
        update(delta);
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
        renderer.draw(battle, player, landmarks, camera, pad.active, shops);
        hud.draw(batch, battle.run, sound.muted, pad.active, pad.selectedUpgrade, battle.hero);
    }

    private void update(float dt) {
        RunState run = battle.run;
        pad.poll(run.mode == Mode.SHOP);
        if (pad.disconnected && (run.mode == Mode.PLAYING || run.mode == Mode.REST)) {
            pause();
            return;
        }
        if (pressed(Keys.M) || (run.mode != Mode.SHOP && pad.pressed(Button.DOWN))) sound.muted = !sound.muted;
        boolean confirm = pressed(Keys.ENTER) || pad.pressed(Button.A);
        boolean pausePressed = pressed(Keys.ESCAPE) || pad.pressed(Button.PLUS);
        switch (run.mode) {
            case WON:
            case LOST:
                if (confirm) {
                    pad.selectedUpgrade = 0;
                    player.reset(map);
                    treasure.reset();
                    battle = new Battle(collisions, paths, sound, player.getX(), player.getY());
                    battle.startWave();
                }
                return;
            case SHOP:
                shop(dt);
                return;
            case PAUSED:
                if (pausePressed || confirm || pad.pressed(Button.B)) run.mode = beforePause;
                return;
            case READY:
            case PLAYING:
            case REST:
                if (pausePressed) {
                    pause();
                    return;
                }
                if (run.mode == Mode.READY) {
                    if (!confirm && !startRequested()) return;
                    battle.startWave();
                } else if (run.mode == Mode.REST && (pressed(Keys.ENTER) || pad.pressed(Button.UP))) {
                    nextStage();
                    return;
                } else if (pressed(Keys.B) || pad.pressed(Button.MINUS)) {
                    openShop(Shop.SUPPLIES);
                    return;
                } else if (pressed(Keys.F) || pad.pressed(Button.A)) {
                    LandmarkShops.Site site = shops.nearest(battle.hero);
                    if (site != null) {
                        openShop(site.shop);
                        return;
                    }
                    run.notice("Move closer to a cottage, bazaar or well");
                }
        }
        player.update(dt, camera, pad.active ? pad.move : null, pad.aim, run.speedMultiplier());
        battle.hero.set(player.getX(), player.getY());
        boolean heal = pressed(Keys.NUM_1) || pad.pressed(Button.LEFT);
        boolean restore = pressed(Keys.NUM_2) || pad.pressed(Button.RIGHT);
        if ((heal || restore) && run.drink(heal)) sound.play(Cue.POTION);
        if (!player.casting() && !player.jumping()) {
            if (pressed(Keys.SPACE) || pad.pressed(Button.B)) {
                player.jump();
                sound.play(Cue.JUMP);
            } else {
                Ability spell = requestedSpell();
                if (spell != null && (!run.intermission || spell == Ability.DASH)
                        && battle.cast(spell, player.getAim())) player.cast(spell);
            }
        }
        treasure.update(battle, sound);
        if (run.intermission) {
            battle.rest(dt);
            if (run.restTime <= 0) nextStage();
        } else {
            battle.update(dt, player.evading());
        }
    }

    private void nextStage() {
        player.relocate(map, "stage-" + (battle.run.wave + 1));
        battle.hero.set(player.getX(), player.getY());
        battle.startWave();
    }

    private void openShop(Shop shop) {
        pad.selectedUpgrade = 0;
        battle.run.openShop(shop);
    }

    private Ability requestedSpell() {
        if (pressed(Keys.SHIFT_LEFT) || pressed(Keys.SHIFT_RIGHT) || pad.pressed(Button.DASH)) return Ability.DASH;
        if (pressed(Keys.E) || pad.pressed(Button.SLAM)) return Ability.SLAM;
        if (pressed(Keys.R) || pad.pressed(Button.BEAM)) return Ability.BEAM;
        if (Gdx.input.isButtonPressed(Buttons.RIGHT) || Gdx.input.isKeyPressed(Keys.Q) || pad.down(Button.FIRE)) return Ability.BOLT;
        return null;
    }

    private boolean startRequested() {
        return pressed(Keys.SPACE) || pad.pressed(Button.B) || requestedSpell() != null
                || (pad.active && !pad.move.isZero())
                || Gdx.input.isButtonJustPressed(Buttons.LEFT)
                || pressed(Keys.W) || pressed(Keys.A) || pressed(Keys.S) || pressed(Keys.D)
                || pressed(Keys.UP) || pressed(Keys.DOWN) || pressed(Keys.LEFT) || pressed(Keys.RIGHT);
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
            run.notice(upgrade.label + (upgrade.maxLevel == 1 ? " equipped!" : " upgraded to " + run.level(upgrade)));
        } else {
            run.notice(run.level(upgrade) == upgrade.maxLevel ? "Already owned" : "Need more gold");
        }
    }

    @Override
    public void pause() {
        if (battle != null && (battle.run.mode == Mode.PLAYING || battle.run.mode == Mode.READY || battle.run.mode == Mode.REST)) {
            beforePause = battle.run.mode;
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
        if (hud != null) hud.dispose();
        if (renderer != null) renderer.dispose();
        if (art != null) art.dispose();
        if (sound != null) sound.dispose();
        if (mapRenderer != null) mapRenderer.dispose();
        if (map != null) map.dispose();
        if (player != null) player.dispose();
        if (batch != null) batch.dispose();
    }

}
