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
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.ScreenUtils;

import se.pedramfk.games.wizark.Gamepad.Action;
import se.pedramfk.games.wizark.Gamepad.Button;
import se.pedramfk.games.wizark.GroveSound.Cue;
import se.pedramfk.games.wizark.RunState.Mode;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;
import se.pedramfk.games.wizark.sprites.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;


public class Wizark extends ApplicationAdapter {

    private enum GameType { SOLO, TUTORIAL, COOP, VERSUS, MIRROR }

    private static final String MAP_PATH = "tiles/maps/level-1.tmx";
    private static final String VAULT_PATH = "tiles/maps/level-2.tmx";
    private static final String TUTORIAL_PATH = "tiles/maps/tutorial-1.tmx";
    private static final float PLACEMENT_SENSITIVITY = 1.5f;

    private SpriteBatch batch;
    private OrthographicCamera camera;
    private TiledMap map;
    private OrthogonalTiledMapRenderer mapRenderer;
    private Player[] players = new Player[0];
    private final SharedView sharedView = new SharedView();
    private float placementCameraReturn;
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
    private boolean mappingOpen, capturingButton, applicationPaused;
    private boolean cameraShake;
    private int selectedBinding;
    private final LocalControls controls = new LocalControls();
    private Gamepad pad = controls.menu;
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
        cameraShake = Gdx.app.getPreferences("wizark").getBoolean("camera-shake", true);
        controls.layout.loadBindings(Gdx.app.getPreferences("wizark-controller"));
        title();

    }

    private void title() {

        loadWorld(GameType.SOLO, null);
        battle.run.soloCheckpoint = save.summary(false);
        battle.run.coopCheckpoint = save.summary(true);

    }

    private void loadWorld(GameType type, GroveSave.Checkpoint saved) {

        boolean mirror = type == GameType.MIRROR;
        DuelSeries series = mirror ? battle.series : null;
        boolean versus = type == GameType.VERSUS || mirror;
        boolean local = type == GameType.COOP || versus;
        if (local && !mirror) controls.startLocalPlay();
        String path = versus || type == GameType.TUTORIAL ? TUTORIAL_PATH
                : saved != null && saved.run.level == 2 ? VAULT_PATH : MAP_PATH;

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

        if (saved != null && saved.props != null) treasure.restore(saved.props);
        if (versus) treasure.prepareDuel();
        if (saved != null || versus) collisions.refreshProps();

        paths = new GrovePaths(collisions);
        RunState run;
        RunState partner = null;
        if (saved != null) {
            run = saved.run;
            partner = saved.partner;
        } else if (mirror) {
            run = series.build(0);
            run.difficulty = save.newGameDifficulty();
            partner = series.build(1);
        } else {
            run = new RunState();
            if (type == GameType.SOLO || type == GameType.COOP) run.difficulty = save.newGameDifficulty();
            run.hero = local ? controls.heroes[0] : save.newSoloHero();
            if (local) {
                partner = RunState.partner();
                partner.hero = controls.heroes[1];
            }
        }
        players = new Player[local ? 2 : 1];
        players[0] = new Player(map, collisions, run.robe, run.staff, run.hero);
        if (local) players[1] = new Player(map, collisions, partner.robe, partner.staff, partner.hero);
        hud = new GroveHud(art, shops, collisions);
        battle = new Battle(collisions, paths, sound, players[0].getX(), players[0].getY(), run, partner, versus);
        if (mirror) {
            battle.series = series;
            battle.mirror = new MirrorOpponent();
        }
        battle.treasure = treasure;
        if (saved != null) battle.otherLevelProps = saved.otherLevelProps;
        if (saved != null && saved.position == null) {
            players[0].relocate(map, "waygate");
            if (local) positionPair();
            else syncPositions();
        } else if (saved != null) {
            players[0].restorePosition(saved.position);
            if (local) players[1].restorePosition(saved.partnerPosition);
            syncPositions();
        } else if (local) {
            positionPair();
        }

        sharedView.zoom = 1;
        placementCameraReturn = 0;

        MapLayer markers = map.getLayers().get("Gameplay markers");
        if (markers != null) {
            for (MapObject object : markers.getObjects()) {
                if (object instanceof PointMapObject) battle.spawnPoints.add(((PointMapObject) object).getPoint());
            }
        }

        resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());

    }

    private void syncPositions() {
        for (Fighter fighter : battle.fighters) {
            Player sprite = players[fighter.index];
            fighter.pos.set(sprite.getX(), sprite.getY());
            fighter.paths.target(fighter.pos);
        }
    }

    private void positionPair() {
        Vector2 center = new Vector2(players[0].getX(), players[0].getY());
        paths.target(center);
        // Prefer a horizontal start, then rotate around blocked banks or props.
        Vector2 left = new Vector2(), right = new Vector2(), offset = new Vector2();
        for (int distance = battle.versus ? 152 : 32; distance >= 16; distance -= 8) {
            offset.set(distance, 0);
            for (int i = 0; i < 12; i++, offset.rotateDeg(15)) {
                left.set(center).sub(offset);
                right.set(center).add(offset);
                if (!paths.reachable(left.x, left.y) || !paths.reachable(right.x, right.y)) continue;
                players[0].restorePosition(left);
                players[1].restorePosition(right);
                players[0].face(right);
                players[1].face(left);
                syncPositions();
                return;
            }
        }
        syncPositions();
    }

    private void frameCamera(float dt) {
        if (!battle.multiplayer()) {
            GroundAim spell = battle.fighters[0].placement;
            if (spell == null || !spell.visible()) {
                players[0].updateCamera(camera);
                if (placementCameraReturn > 0) {
                    placementCameraReturn = Math.max(0, placementCameraReturn - dt * 5);
                    camera.position.x = MathUtils.lerp(camera.position.x, sharedView.x, placementCameraReturn);
                    camera.position.y = MathUtils.lerp(camera.position.y, sharedView.y, placementCameraReturn);
                    camera.zoom = MathUtils.lerp(1, sharedView.zoom, placementCameraReturn);
                    camera.update();
                }
                return;
            }
            if (placementCameraReturn == 0) sharedView.zoom = 1;
            placementCameraReturn = 1;
        }
        sharedView.frame(battle.fighters, camera.viewportWidth, camera.viewportHeight,
                collisions.width, collisions.height, dt);
        camera.zoom = sharedView.zoom;
        camera.position.set(sharedView.x, sharedView.y, 0);
        camera.update();
    }

    @Override
    public void render() {
        float frameTime = Gdx.graphics.getDeltaTime();
        float delta = Math.min(frameTime, 0.05f);
        update(delta);
        if (!applicationPaused) controls.updateRumble(battle, frameTime);
        boolean channeling = false;
        for (Fighter fighter : battle.fighters) channeling |= fighter.run.channelTime > 0;
        sound.channel(battle.run.mode == Mode.PLAYING && channeling);
        frameCamera(delta);
        // Keep shake out of mouse unprojection, depth sorting and screen-space menus.
        if (cameraShake && battle.run.mode == Mode.PLAYING && battle.shake > 0) {
            // Smooth, bounded tremor, independent of the combat RNG and frame rate.
            float t = battle.run.time;
            float strength = battle.shake * camera.zoom;
            camera.position.add(strength * MathUtils.sin(t * 81), strength * 0.8f * MathUtils.sin(t * 113), 0);
            camera.update();
        }
        ScreenUtils.clear(0.045f, 0.075f, 0.13f, 1f);
        mapRenderer.setView(camera);
        batch.setColor(battle.run.stage().light);
        mapRenderer.render();
        batch.setColor(Color.WHITE);
        renderer.draw(battle, players, landmarks, camera, controls, shops);
        if (mappingOpen) hud.drawMappings(batch, pad, battle.run.hero, selectedBinding, capturingButton);
        else hud.draw(batch, battle, sound.muted, controls, camera, cameraShake);
    }

    private void update(float dt) {

        RunState run = battle.run;
        RunState buyer = run.mode == Mode.SHOP ? battle.fighters[battle.shopper].run : null;
        int choices = buyer == null ? 0 : buyer.shop.stock(buyer.hero).size();
        if (run.mode == Mode.WON && battle.series != null) choices = battle.series.choices.size();
        controls.poll(battle.twoHumans(), choices);
        pad = controls.menu;
        if (controls.disconnected && (run.mode == Mode.PLAYING || run.mode == Mode.REST || run.mode == Mode.SHOP)) {
            if (run.mode == Mode.SHOP) battle.closeShop();
            pauseBattle();
            run.notice("Controller disconnected. Reconnect or use the keyboard.");
            return;
        }
        if (mappingOpen) {
            updateMappings();
            return;
        }
        if ((run.mode == Mode.READY || run.mode == Mode.LOCAL || run.mode == Mode.DUEL_SETUP)
                && selectDifficulty(run)) return;
        if ((run.mode == Mode.READY || run.mode == Mode.PAUSED)
                && (pressed(Keys.C) || pad.pressed(Button.R) || clickedMappings(run.mode))) {
            mappingOpen = true;
            capturingButton = false;
            selectedBinding = 0;
            return;
        }

        boolean playing = run.mode == Mode.PLAYING || run.mode == Mode.REST;
        if (pressed(Keys.M) || (playing && anyPressed(Action.MUTE))) sound.muted = !sound.muted;

        boolean confirm = pressed(Keys.ENTER) || pad.pressed(Button.A);
        boolean pausePressed = pressed(Keys.ESCAPE) || (playing ? anyPressed(Action.PAUSE) : pad.pressed(Button.PLUS));
        boolean menu = pressed(Keys.H) || pad.pressed(Button.MINUS);
        boolean skip = pressed(Keys.ENTER) || (playing ? anyPressed(Action.NEXT_WAVE) : pad.pressed(Button.UP));
        if (playing && run.tutorial && skip) {
            loadWorld(GameType.SOLO, null);
            beginWave();
            return;
        }
        switch (run.mode) {
            case WON:
                if (menu) title();
                else if (battle.series != null) duelUpgrade(confirm);
                else if (confirm && battle.versus) loadWorld(GameType.VERSUS, null);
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
                if (pressed(Keys.V) || pad.pressed(Button.Y)) {
                    cameraShake = !cameraShake;
                    Gdx.app.getPreferences("wizark").putBoolean("camera-shake", cameraShake).flush();
                    return;
                }
                if (menu) title();
                else if (pausePressed || confirm || pad.pressed(Button.B)) run.mode = beforePause;
                return;
            case LOCAL:
                localMenu(confirm);
                return;
            case DUEL_SETUP:
                duelSetup(confirm);
                return;
            case READY:
                run.noticeTime = Math.max(0, run.noticeTime - dt);
                if (pausePressed) pauseBattle();
                else startMenu(confirm);
                return;
            case PLAYING:
            case REST:
                if (pausePressed) {
                    pauseBattle();
                    return;
                }
                if (run.mode == Mode.REST && skip) {
                    nextStage();
                    return;
                }
                if (!battle.versus && !run.tutorial && trade()) return;
        }

        if (battle.countdown > 0) {
            battle.update(dt);
            return;
        }
        // Unproject the mouse through the same shared view as the last frame, without shake.
        frameCamera(0);
        boolean drank = false;
        for (Fighter fighter : battle.fighters) {
            if (fighter.alive()) drank |= updatePlayer(fighter, dt);
        }

        if (battle.multiplayer()) separatePlayers(battle, players[0], players[1], dt);
        boolean collected = !battle.versus && treasure.update(battle, sound);
        if (run.intermission) {
            battle.rest(dt);
            if (run.restTime <= 0 && !run.waygateOpen()) nextStage();
            else if (drank || collected) save.write(battle);
        } else {
            battle.update(dt);
            for (Fighter fighter : battle.fighters) {
                // Ram and duel knockback resolve after the sprite movement update.
                Player player = players[fighter.index];
                if (fighter.pos.x != player.getX() || fighter.pos.y != player.getY()) {
                    player.restorePosition(fighter.pos);
                }
                if (!fighter.alive() || run.intermission) player.stop();
            }
            if (run.intermission) save.write(battle);
        }
    }

    static void separatePlayers(Battle battle, Player first, Player second, float dt) {
        Fighter a = battle.fighters[0], b = battle.fighters[1];
        if (!a.alive() || !b.alive() || a.dodging || b.dodging || a.ramming() || b.ramming()) return;
        // A gentle push keeps idle sprites distinct without blocking narrow paths.
        float distance = a.pos.dst(b.pos);
        if (distance >= 24) return;
        Vector2 push = distance == 0 ? new Vector2(1, 0) : b.pos.cpy().sub(a.pos).nor();
        push.scl(Math.min((24 - distance) * 0.5f, 60 * dt));
        if (!second.casting() && b.run.rootTime <= 0) battle.collisions.move(b.pos, push);
        if (!first.casting() && a.run.rootTime <= 0) battle.collisions.move(a.pos, push.scl(-1));
        first.restorePosition(a.pos);
        second.restorePosition(b.pos);
    }

    private boolean anyPressed(Action action) {
        if (!battle.twoHumans()) return controls.pad(0).pressed(action);
        for (Fighter fighter : battle.fighters) {
            if (controls.pad(fighter.index).pressed(action)) return true;
        }
        return false;
    }

    private boolean trade() {
        for (Fighter fighter : battle.fighters) {
            if (!fighter.alive()) continue;
            Shop shop;
            if (controls.pressed(fighter.index, Action.SUPPLIES)) shop = Shop.SUPPLIES;
            else if (controls.pressed(fighter.index, Action.TRADE)) {
                if (shops.atGate(fighter.pos)) {
                    GroveSave.Checkpoint arrival = GroveSave.Checkpoint.crossWaygate(battle);
                    if (arrival == null) {
                        fighter.run.notice(battle.run.wave <= RunState.WAVES
                                ? "Waygate opens after wave 30" : "Return between waves to travel");
                        continue;
                    }
                    loadWorld(battle.multiplayer() ? GameType.COOP : GameType.SOLO, arrival);
                    battle.run.notice(battle.run.area() + "  /  Waygate crossed");
                    battle.celebration = 2;
                    sound.play(Cue.CLEAR);
                    save.write(battle);
                    return true;
                }
                LandmarkShops.Site site = shops.nearest(fighter.pos);
                if (site == null) {
                    fighter.run.notice("Move closer to a marked landmark");
                    continue;
                }
                shop = site.shop;
            } else continue;
            controls.pad(fighter.index).selectedUpgrade = 0;
            battle.openShop(fighter, shop);
            return true;
        }
        return false;
    }

    private boolean updatePlayer(Fighter fighter, float dt) {
        int i = fighter.index;
        Player player = players[i];
        RunState run = fighter.run;
        if (run.stunTime > 0) {
            player.stop();
            return false;
        }
        MirrorOpponent cpu = i == 1 ? battle.mirror : null;
        Gamepad device = controls.pad(i);
        if (fighter.ramming()) {
            player.ram(fighter.bastion.direction, dt);
            if (cpu == null && !controls.held(i, Ability.BOLT)
                    && !device.held(Action.STRIKE) && !device.held(Action.STRIKE_ALT)) {
                fighter.bastion.finishRam();
            }
            return false;
        }
        if (cpu != null) cpu.update(battle, player.casting() || player.jumping());
        boolean holdBeam = cpu != null ? cpu.holdBeam : controls.held(i, Ability.BEAM);
        player.channel(run.channelTime > 0 && holdBeam, fighter.rayDirection);
        Vector2 movement = device.active ? device.move : null;
        Vector2 aim = device.aim;
        if (cpu != null) {
            movement = cpu.move;
            aim = cpu.aim;
        } else if (i == 1 && !device.connected()) {
            controls.arrowKeys(battle, fighter);
            movement = controls.arrows;
            aim = controls.autoAim;
        }
        GroundAim placement = cpu == null ? fighter.placement : null;
        boolean targeting = placement != null && placement.aiming;
        // Mouse activity can change the active device while the controller button is still down.
        if (targeting && device.held(Action.BEAM)) {
            holdBeam = true;
            movement = device.move;
        }
        Ability input = cpu != null ? cpu.spell : controls.requestedSpell(i, run.hero);
        boolean canAim = placement != null && holdBeam && !run.intermission
                && run.cooldown(Ability.BEAM) == 0 && run.mana >= run.cost(Ability.BEAM);
        boolean steer = targeting || (canAim && input == Ability.BEAM && !player.casting() && !player.jumping());
        player.update(dt, camera, movement, aim, run.speedMultiplier(), !battle.twoHumans(),
                steer ? placement.input : null);
        // Only deliberate controller aim steers Sunray. The move stick still supplies ordinary fallback aim.
        Vector2 beamAim = cpu == null && device.active && !device.aiming ? Vector2.Zero : player.getAim();
        fighter.moveHero(player.getX(), player.getY(), player.dashing(), beamAim, holdBeam);
        boolean heal = cpu != null ? cpu.heal : controls.pressed(i, Action.HEAL);
        boolean restore = cpu != null ? cpu.restore : controls.pressed(i, Action.MANA);
        boolean drank = (heal || restore) && run.drink(heal);
        if (drank) {
            sound.play(Cue.POTION);
            if (run.tutorial && run.lesson == 6 && !heal) run.lesson++;
        }
        boolean locked = player.casting() || player.jumping();
        Ability spell = targeting ? Ability.BEAM : fighter.nextSpell(input, locked, dt);
        if (spell == Ability.BEAM && holdBeam && (targeting || canAim)) {
            // A buffered press can become ready on the last frame of another action.
            if (!steer) placement.input.setZero();
            else if (movement == device.move) placement.input.scl(PLACEMENT_SENSITIVITY);
            placement.steer(player.getAim(), dt);
            if (!placement.center.equals(fighter.pos)) player.face(placement.center);
        } else if (!targeting && !locked && (cpu != null ? cpu.jump : controls.pressed(i, Action.JUMP))) {
            player.jump(run.has(Upgrade.LEAP));
            if (run.tutorial && run.lesson == 5) run.lesson++;
            sound.play(Cue.JUMP);
        } else if (spell != null && (!run.intermission || spell == Ability.DASH)) {
            if (targeting && !placement.center.equals(fighter.pos)) player.face(placement.center);
            boolean continuingStrike = !targeting && spell == Ability.BEAM && (player.striking()
                    || (cpu == null && run.cooldown(Ability.BOLT) > 0 && controls.held(i, Ability.BOLT)));
            if (fighter.cast(spell, player.getAim(), continuingStrike)) {
                player.cast(spell, spell == Ability.BEAM ? fighter.rayDirection : player.getAim(),
                        run.has(Upgrade.QUICK_BEAM));
            } else if (targeting) placement.cancel();
        }
        fighter.dodging = player.evading();
        return drank;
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
                controls.layout.bind(Gamepad.ACTIONS[selectedBinding], chosen);
                capturingButton = false;
            }
            return;
        }

        if (pressed(Keys.ESCAPE) || pad.pressed(Button.B) || clicked == Gamepad.ACTIONS.length + 1) {
            mappingOpen = false;
        } else if (pressed(Keys.FORWARD_DEL) || pressed(Keys.BACKSPACE)
                || pad.pressed(Button.Y) || clicked == Gamepad.ACTIONS.length) {
            controls.layout.resetBindings();
        } else if (clicked >= 0) {
            selectedBinding = clicked;
            capturingButton = true;
        } else if (pressed(Keys.ENTER) || pad.pressed(Button.A)) {
            capturingButton = true;
        } else {
            int rows = GroveHud.MAPPING_ROWS;
            int row = selectedBinding % rows;
            int column = selectedBinding / rows;
            int count = Math.min(rows, Gamepad.ACTIONS.length - column * rows);
            if (pressed(Keys.UP) || pad.pressed(Button.UP)) row = (row + count - 1) % count;
            if (pressed(Keys.DOWN) || pad.pressed(Button.DOWN)) row = (row + 1) % count;
            if (pressed(Keys.LEFT) || pad.pressed(Button.LEFT)) column = 0;
            if (pressed(Keys.RIGHT) || pad.pressed(Button.RIGHT)) column = 1;
            selectedBinding = Math.min(column * rows + row, Gamepad.ACTIONS.length - 1);
        }
    }

    private boolean selectDifficulty(RunState run) {
        Difficulty selected = null;
        if (pressed(Keys.LEFT) || pad.pressed(Button.LEFT)) selected = run.difficulty.step(-1);
        else if (pressed(Keys.RIGHT) || pad.pressed(Button.RIGHT)) selected = run.difficulty.step(1);
        else if (Gdx.input.isButtonJustPressed(Buttons.LEFT)) selected = hud.hoveredDifficulty();
        if (selected == null) return false;
        if (selected != run.difficulty) {
            run.difficulty = selected;
            save.setNewGameDifficulty(selected);
        }
        return true;
    }

    private void startMenu(boolean confirm) {
        boolean click = Gdx.input.isButtonJustPressed(Buttons.LEFT);
        int card = click ? hud.hoveredSoloHero() : -1;
        if (card >= 0 || pressed(Keys.Q) || pressed(Keys.UP) || pressed(Keys.DOWN)
                || pad.pressed(Button.UP) || pad.pressed(Button.DOWN)) {
            boolean previous = pressed(Keys.UP) || pad.pressed(Button.UP);
            Hero selected = card >= 0 ? Hero.ALL[card] : previous ? battle.run.hero.previous() : battle.run.hero.next();
            if (selected != battle.run.hero) {
                battle.run.hero = selected;
                save.setNewSoloHero(selected);
                sound.play(Cue.COIN);
            }
            return;
        }
        int clicked = click ? hud.hoveredMenuOption() : -1;
        if (pressed(Keys.V) || pad.pressed(Button.B) || (click && hud.overMirrorDuel())) {
            battle.series = new DuelSeries(battle.run.hero, battle.run.hero.next());
            battle.run.mode = Mode.DUEL_SETUP;
            battle.run.noticeTime = 0;
        } else if (pressed(Keys.NUM_2) || pad.pressed(Button.L) || clicked == 3) {
            battle.run.mode = Mode.LOCAL;
            battle.run.noticeTime = 0;
        } else if (pressed(Keys.T) || pad.pressed(Button.Y) || pad.pressed(Button.ZR) || clicked == 1) {
            loadWorld(GameType.TUTORIAL, null);
            battle.startTutorial();
        } else if (pressed(Keys.L) || pad.pressed(Button.X) || pad.pressed(Button.ZL) || clicked == 2) {
            GroveSave.Checkpoint saved = save.read(false);
            if (saved == null) {
                battle.run.notice("No saved run available");
                return;
            }
            loadWorld(GameType.SOLO, saved);
            if (!battle.run.intermission) battle.startWave();
        } else if (confirm || clicked == 0) {
            // Build both the combat kit and the animated sprite from the selected hero.
            loadWorld(GameType.SOLO, null);
            beginWave();
        }
    }

    private void duelSetup(boolean confirm) {
        boolean click = Gdx.input.isButtonJustPressed(Buttons.LEFT);
        int hero = click ? hud.hoveredHero() : -1;
        if (pressed(Keys.Q) || pad.pressed(Button.L)) hero = 0;
        if (pressed(Keys.J) || pad.pressed(Button.R)) hero = 1;
        if (hero >= 0) {
            Hero[] heroes = battle.series.heroes;
            heroes[hero] = heroes[hero].next();
            sound.play(Cue.COIN);
            return;
        }
        int option = click ? hud.hoveredMenuOption() : -1;
        if (pressed(Keys.ESCAPE) || pad.pressed(Button.B) || option == 1) {
            battle.series = null;
            battle.run.mode = Mode.READY;
        } else if (confirm || option == 0) {
            loadWorld(GameType.MIRROR, null);
        }
    }

    private void duelUpgrade(boolean confirm) {
        DuelSeries series = battle.series;
        if (series.choices.isEmpty()) {
            if (confirm) {
                battle.series = new DuelSeries(series.heroes[0], series.heroes[1]);
                loadWorld(GameType.MIRROR, null);
            }
            return;
        }
        int hover = hud.hoveredUpgrade();
        if (!pad.active && hover >= 0 && (Gdx.input.getDeltaX() != 0 || Gdx.input.getDeltaY() != 0)) {
            pad.selectedUpgrade = hover;
        }
        int row = pad.selectedUpgrade / 2, column = pad.selectedUpgrade % 2;
        if (pressed(Keys.LEFT)) column = 0;
        if (pressed(Keys.RIGHT)) column = 1;
        if (pressed(Keys.UP)) row = 0;
        if (pressed(Keys.DOWN)) row = 1;
        pad.selectedUpgrade = row * 2 + column;
        int choice = confirm ? pad.selectedUpgrade : -1;
        if (Gdx.input.isButtonJustPressed(Buttons.LEFT)) choice = hover;
        for (int i = 0; i < series.choices.size(); i++) {
            if (pressed(Keys.NUM_1 + i)) choice = i;
        }
        if (series.choose(choice)) loadWorld(GameType.MIRROR, null);
    }

    private void localMenu(boolean confirm) {
        boolean click = Gdx.input.isButtonJustPressed(Buttons.LEFT);
        if (controls.chooseHeroes(click ? hud.hoveredHero() : -1)) {
            sound.play(Cue.COIN);
            return;
        }
        int clicked = click ? hud.hoveredMenuOption() : -1;
        if (pressed(Keys.ESCAPE) || pad.pressed(Button.B) || clicked == 3) {
            battle.run.mode = Mode.READY;
        } else if (pressed(Keys.V) || pad.pressed(Button.Y) || clicked == 1) {
            loadWorld(GameType.VERSUS, null);
        } else if (pressed(Keys.L) || pad.pressed(Button.X) || clicked == 2) {
            GroveSave.Checkpoint saved = save.read(true);
            if (saved == null) return;
            loadWorld(GameType.COOP, saved);
            if (!battle.run.intermission) battle.startWave();
        } else if (confirm || clicked == 0) {
            loadWorld(GameType.COOP, null);
            beginWave();
        }
    }

    private void beginWave() {
        battle.startWave();
        save.write(battle);
    }

    private void nextStage() {
        int location = battle.run.nextStage().location;
        for (Player player : players) player.relocate(map, location == 1 ? "spawn" : "stage-" + location);
        if (battle.multiplayer()) positionPair();
        else syncPositions();
        sharedView.zoom = 1;
        beginWave();
    }

    private static boolean pressed(int key) {
        return Gdx.input.isKeyJustPressed(key);
    }

    private void shop(float dt) {
        RunState run = battle.fighters[battle.shopper].run;
        List<Upgrade> stock = run.shop.stock(run.hero);
        Gamepad pad = controls.pad(battle.shopper);
        boolean keyboard = !battle.multiplayer() || !pad.connected();
        run.noticeTime = Math.max(0, run.noticeTime - dt);
        if (pressed(Keys.ESCAPE) || (keyboard && (pressed(Keys.ENTER) || pressed(battle.shopper == 0 ? Keys.B : Keys.P)))
                || pad.pressed(Button.B) || pad.pressed(Button.MINUS) || pad.pressed(Button.PLUS)) {
            battle.closeShop();
            return;
        }
        if (keyboard && (pressed(Keys.RIGHT) || pressed(Keys.LEFT))) {
            int shift = pressed(Keys.RIGHT) ? run.shop.pageSize() : -run.shop.pageSize();
            int target = run.shop.pageStart(pad.selectedUpgrade) + shift;
            if (target >= 0 && target < stock.size()) pad.selectedUpgrade = target;
            return;
        }
        int choice = keyboard && Gdx.input.isButtonJustPressed(Buttons.LEFT) ? hud.hoveredUpgrade() : -1;
        if (pad.pressed(Button.A)) choice = pad.selectedUpgrade;
        for (int i = 0; i < run.shop.visibleCount(run.hero, pad.selectedUpgrade); i++) {
            if (keyboard && pressed(i == 9 ? Keys.NUM_0 : Keys.NUM_1 + i)) choice = run.shop.pageStart(pad.selectedUpgrade) + i;
        }
        if (choice < 0 || choice >= stock.size()) return;
        Upgrade upgrade = stock.get(choice);
        if (run.buy(upgrade)) {
            sound.play(Cue.BUY);
            if (upgrade.isSkin()) players[battle.shopper].equip(run.robe, run.staff);
            run.notice(upgrade.label(run.hero) + (upgrade.isSkin() ? " equipped!" :
                    upgrade.maxLevel == 1 ? " unlocked!" : " upgraded to " + run.level(upgrade)));
            if (run.intermission) save.write(battle);
        } else if (run.equipped(upgrade)) {
            run.notice("Already equipped");
        } else if (run.level(upgrade) == upgrade.maxLevel && !upgrade.isSkin()) {
            run.notice("Fully upgraded");
        } else {
            run.notice(run.shop.format == Shop.Format.SIGILS ? "Earn a sigil every five waves" : "Need more gold");
        }
    }

    @Override
    public void pause() {
        applicationPaused = true;
        stopRumble();
        pauseBattle();
    }

    @Override
    public void resume() {
        applicationPaused = false;
    }

    private void pauseBattle() {
        if (battle != null && (battle.run.mode == Mode.PLAYING || battle.run.mode == Mode.READY || battle.run.mode == Mode.REST)) {
            battle.cancelGroundAims();
            beforePause = battle.run.mode;
            sound.channel(false);
            stopRumble();
            if (battle.run.intermission) save.write(battle);
            battle.run.mode = Mode.PAUSED;
        }
    }

    private void stopRumble() {
        if (battle == null) return;
        for (Fighter fighter : battle.fighters) fighter.rumble.stop();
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
            if (battle != null) frameCamera(0);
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
        stopRumble();
        if (hud != null) hud.dispose();
        if (mapRenderer != null) mapRenderer.dispose();
        if (map != null) map.dispose();
        for (Player player : players) player.dispose();
    }

}
