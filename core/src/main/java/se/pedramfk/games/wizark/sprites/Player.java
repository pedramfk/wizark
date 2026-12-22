package se.pedramfk.games.wizark.sprites;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.maps.MapLayer;
import com.badlogic.gdx.maps.MapObject;
import com.badlogic.gdx.maps.objects.PointMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;

import se.pedramfk.games.wizark.Ability;
import se.pedramfk.games.wizark.Hero;
import se.pedramfk.games.wizark.Upgrade;

import java.util.ArrayList;
import java.util.List;


public final class Player {

    static final int FRAME_SIZE = 96;
    private static final float ACTION_FRAME_DURATION = 0.055f;
    // The following frames contain a baked-in horizontal ray that cannot follow free aim.
    private static final int BEAM_POSE = 2;
    private final Vector2[] beamTips = new Vector2[8];
    private static final float PLAYER_SPEED = 148f;
    private static final float DASH_SPEED = 520f;
    private static final int DASH_MOVE_START_FRAME = 2;
    private static final int DASH_MOVE_END_FRAME = 6;
    static final float PLAYER_PIVOT_FROM_BOTTOM = 35f;
    private static final float[] JUMP_SHADOW_WIDTHS = {24f, 24f, 20f, 18f, 16f, 20f, 24f, 24f};
    private static final String[] DIRECTIONS = {"E", "NE", "N", "NW", "W", "SW", "S", "SE"};

    private final List<Texture> textures = new ArrayList<Texture>();
    private final TextureRegion[][] idleFrames = new TextureRegion[8][8];
    private final TextureRegion[][] runFrames = new TextureRegion[8][8];
    private final TextureRegion[][] jumpFrames = new TextureRegion[8][8];
    private final Texture jumpShadow;
    private final Hero hero;
    private final TextureRegion[][] strikeFrames = new TextureRegion[8][8];
    private final TextureRegion[][] dashFrames = new TextureRegion[8][8];
    private final TextureRegion[][] beamFrames = new TextureRegion[8][8];
    private final TextureRegion[][] slamFrames = new TextureRegion[8][8];
    private final float[] idleFrameDurations = WizardPalette.durations("idle");
    private final float[] runFrameDurations = WizardPalette.durations("run");
    private final float[] jumpFrameDurations = WizardPalette.durations("jump");
    private final Vector2 position = new Vector2();
    private final Vector2 moveTarget = new Vector2();
    private final Vector2 movement = new Vector2();
    private final Vector2 aim = new Vector2(0, -1);
    private final Vector2 dashDirection = new Vector2();
    private final Vector3 mouseWorld = new Vector3();
    private final CollisionMap collisions;
    private final float mapWidth;
    private final float mapHeight;

    private int facing = 6;
    private float locomotionTime;
    private float actionTime;
    private float jumpDuration;
    private boolean movingToTarget;
    private boolean moving;
    private boolean vaultAvailable, channeling, mobileBeam;
    private final Vector2 fallOffset = new Vector2();
    private Upgrade robe = Upgrade.CLOAK, staff = Upgrade.STAFF;
    private TextureRegion[][] activeActionFrames;

    public Player(TiledMap map, CollisionMap collisions) {
        this(map, collisions, Upgrade.CLOAK, Upgrade.STAFF);
    }

    public Player(TiledMap map, CollisionMap collisions, Upgrade robe, Upgrade staff) {
        this(map, collisions, robe, staff, Hero.WIZARD);
    }

    public Player(TiledMap map, CollisionMap collisions, Upgrade robe, Upgrade staff, Hero hero) {
        this.hero = hero;
        mapWidth = collisions.width;
        mapHeight = collisions.height;
        this.robe = robe;
        this.staff = staff;

        jumpShadow = createJumpShadow();
        loadOutfit();
        for (int i = 0; i < DIRECTIONS.length; i++) {
            beamTips[i] = WizardPalette.wandTip("beam", DIRECTIONS[i], BEAM_POSE, new Vector2());
        }
        for (float duration : jumpFrameDurations) jumpDuration += duration;

        this.collisions = collisions;
        reset(map);
    }

    public void equip(Upgrade robe, Upgrade staff) {
        if (this.robe == robe && this.staff == staff) return;
        this.robe = robe;
        this.staff = staff;
        for (Texture texture : textures) texture.dispose();
        textures.clear();
        loadOutfit();
    }

    private void loadOutfit() {
        WizardPalette palette = new WizardPalette(robe, staff, hero);
        loadFrames(palette, "idle", idleFrames);
        loadFrames(palette, "run", runFrames);
        loadFrames(palette, "jump", jumpFrames);
        loadFrames(palette, "strike", strikeFrames);
        loadFrames(palette, "dash", dashFrames);
        loadFrames(palette, "beam", beamFrames);
        loadFrames(palette, "slam", slamFrames);
    }

    public void reset(TiledMap map) {
        position.set(mapWidth * 0.5f, mapHeight * 0.5f);
        relocate(map, "spawn");
    }

    public void stop() {
        moving = movingToTarget = false;
        channeling = vaultAvailable = false;
        fallOffset.setZero();
        activeActionFrames = null;
        locomotionTime = actionTime = 0;
    }

    public void relocate(TiledMap map, String marker) {
        stop();
        facing = 6;
        aim.set(0, -1);
        MapLayer markers = map.getLayers().get("Gameplay markers");
        if (markers != null) {
            for (MapObject object : markers.getObjects()) {
                if (marker.equalsIgnoreCase(object.getName()) && object instanceof PointMapObject) {
                    position.set(((PointMapObject) object).getPoint());
                    break;
                }
            }
        }
        collisions.clamp(position);
    }

    public void face(Vector2 target) {
        aim.set(target).sub(position).nor();
        setFacing(aim.x, aim.y);
    }

    public void restorePosition(Vector2 saved) {
        if (collisions.walkable(saved.x, saved.y)) position.set(saved);
    }

    public void update(float delta, OrthographicCamera camera, Vector2 stickMove, Vector2 stickAim,
                       float speedMultiplier, boolean useArrows) {
        update(delta, camera, stickMove, stickAim, speedMultiplier, useArrows, null);
    }

    public void update(float delta, OrthographicCamera camera, Vector2 stickMove, Vector2 stickAim,
                       float speedMultiplier, boolean useArrows, Vector2 targetingInput) {

        boolean wasMoving = moving;

        fallOffset.setLength(Math.max(0, fallOffset.len() - delta * 340f));

        moving = false;

        if (stickMove != null) {
            movingToTarget = false;
            if (!stickAim.isZero()) aim.set(stickAim);
        } else {
            mouseWorld.set(Gdx.input.getX(), Gdx.input.getY(), 0f);
            camera.unproject(mouseWorld);
            movement.set(mouseWorld.x - position.x, mouseWorld.y - position.y - 16f);
            if (movement.len2() > 4f) aim.set(movement).nor();
        }

        if (channeling) {
            activeActionFrames = beamFrames;
            actionTime = BEAM_POSE * ACTION_FRAME_DURATION;
            return;
        }

        if (activeActionFrames != null) {
            float previousActionTime = actionTime;
            actionTime += delta;
            if (activeActionFrames == dashFrames) {
                moveDuringDash(previousActionTime, actionTime);
            }
            float duration = activeActionFrames == jumpFrames
                    ? jumpDuration : activeActionFrames[facing].length * frameDuration();
            if (actionTime >= duration) {
                activeActionFrames = null;
            }
        }

        if (rooted()) {
            locomotionTime = 0;
            return;
        }

        if (stickMove != null) {
            movement.set(stickMove);
        } else {
            movement.set(0f, 0f);
            if ((useArrows && Gdx.input.isKeyPressed(Input.Keys.LEFT)) || Gdx.input.isKeyPressed(Input.Keys.A)) movement.x -= 1f;
            if ((useArrows && Gdx.input.isKeyPressed(Input.Keys.RIGHT)) || Gdx.input.isKeyPressed(Input.Keys.D)) movement.x += 1f;
            if ((useArrows && Gdx.input.isKeyPressed(Input.Keys.DOWN)) || Gdx.input.isKeyPressed(Input.Keys.S)) movement.y -= 1f;
            if ((useArrows && Gdx.input.isKeyPressed(Input.Keys.UP)) || Gdx.input.isKeyPressed(Input.Keys.W)) movement.y += 1f;
            movement.nor();

            if (Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
                moveTarget.set(mouseWorld.x, mouseWorld.y);
                collisions.clamp(moveTarget);
                movingToTarget = true;
            }
        }

        if (targetingInput != null) {
            // Steer the spell with the unscaled movement input, including analog stick tilt.
            movingToTarget = false;
            targetingInput.set(movement);
            locomotionTime += delta;
            return;
        }

        float distance = PLAYER_SPEED * speedMultiplier * delta;
        float fromX = position.x, fromY = position.y;
        int castFacing = facing;
        if (movement.len2() > 0f) {
            movingToTarget = false;
            setFacing(movement.x, movement.y);
            moving = move(movement.scl(distance));
        } else if (movingToTarget) {
            movement.set(moveTarget).sub(position).limit(distance);
            if (!movement.isZero()) {
                setFacing(movement.x, movement.y);
            }
            moving = move(movement);
            movingToTarget = moving && !position.epsilonEquals(moveTarget, 0.001f);
        } else {
            setFacing(aim.x, aim.y);
        }
        // Use the movement that survived collisions, including sliding along walls.
        movement.set(position.x - fromX, position.y - fromY);
        if (activeActionFrames == beamFrames) facing = castFacing;
        else if (striking()) setFacing(aim.x, aim.y);
        else if (moving) setFacing(movement.x, movement.y);

        if (wasMoving == moving) {
            locomotionTime += delta;
        } else {
            locomotionTime = 0f;
        }

    }

    public void draw(SpriteBatch batch) {
        TextureRegion[][] frames;
        int frame;
        if (activeActionFrames == jumpFrames) {
            frames = jumpFrames;
            frame = getFrameAtTime(actionTime, jumpFrameDurations);
            // The jump frames already contain the rise and fall around the ground pivot.
            float width = JUMP_SHADOW_WIDTHS[frame];
            batch.draw(jumpShadow, position.x - width * 0.5f, position.y - 4f, width, 8f);
        } else if (activeActionFrames != null) {
            frames = activeActionFrames;
            frame = Math.min((int) (actionTime / frameDuration()), frames[facing].length - 1);
            if (frames == beamFrames && frame > BEAM_POSE && frame < 7) frame = BEAM_POSE;
        } else if (moving) {
            frames = runFrames;
            frame = getFrameAtTime(locomotionTime, runFrameDurations);
        } else {
            frames = idleFrames;
            frame = getFrameAtTime(locomotionTime, idleFrameDurations);
        }
        batch.draw(frames[facing][frame], position.x + fallOffset.x - FRAME_SIZE * 0.5f,
                position.y + fallOffset.y - PLAYER_PIVOT_FROM_BOTTOM, FRAME_SIZE, FRAME_SIZE);
    }

    public float getX() {
        return position.x;
    }

    public Vector2 getAim() {
        return aim;
    }

    public Vector2 beamTip() {
        return beamTips[facing];
    }

    public boolean jumping() {
        return activeActionFrames == jumpFrames;
    }

    public boolean striking() {
        return activeActionFrames == strikeFrames;
    }

    public boolean evading() {
        return activeActionFrames == dashFrames || (jumping() && actionTime >= 0.16f && actionTime < 0.52f);
    }

    public boolean casting() {
        return activeActionFrames != null && !jumping() && activeActionFrames != strikeFrames;
    }

    // Keep the cast animation and input lock while a Quick Beam tap moves freely.
    private boolean rooted() {
        return casting() && (activeActionFrames != beamFrames || !mobileBeam || channeling);
    }

    private boolean move(Vector2 delta) {
        float startX = position.x, startY = position.y;
        if (vaultAvailable && jumping() && evading() && collisions.jumpDown(position, delta)) {
            vaultAvailable = false;
            fallOffset.set(startX - position.x, startY - position.y);
            return true;
        }
        return collisions.move(position, delta);
    }

    public void jump(boolean vault) {
        vaultAvailable = vault;
        startAction(jumpFrames);
    }

    public void channel(boolean active, Vector2 direction) {
        if (active) setFacing(direction.x, direction.y);
        if (channeling && !active) activeActionFrames = null;
        channeling = active;
    }

    public boolean dashing() {
        return activeActionFrames == dashFrames;
    }

    public void ram(Vector2 direction, float dt) {
        movingToTarget = false;
        activeActionFrames = null;
        moving = true;
        locomotionTime += dt * 2;
        setFacing(direction.x, direction.y);
    }

    public void cast(Ability spell, Vector2 direction, boolean quickBeam) {
        setFacing(direction.x, direction.y);
        mobileBeam = quickBeam && hero == Hero.WIZARD;
        switch (spell.animation) {
            case STRIKE: startAction(strikeFrames); break;
            case DASH: startAction(dashFrames); break;
            case SLAM: startAction(slamFrames); break;
            case BEAM: startAction(beamFrames); break;
        }
    }

    private float frameDuration() {
        return activeActionFrames == strikeFrames ? 0.03f : ACTION_FRAME_DURATION;
    }

    public float getY() {
        return position.y;
    }

    public void updateCamera(OrthographicCamera camera) {
        camera.zoom = 1;
        float halfWidth = camera.viewportWidth * 0.5f;
        float halfHeight = camera.viewportHeight * 0.5f;
        // Permit a little space beyond the boundary when the HUD would cover the wizard.
        float x = mapWidth <= camera.viewportWidth ? mapWidth * 0.5f
                : Math.max(halfWidth, Math.min(mapWidth - halfWidth, position.x));
        float y = mapHeight <= camera.viewportHeight ? mapHeight * 0.5f
                : Math.max(halfHeight, Math.min(mapHeight - halfHeight, position.y));
        y = Math.max(position.y - halfHeight + 136, Math.min(position.y + halfHeight - 92, y));
        camera.position.set(x + fallOffset.x, y + fallOffset.y, 0f);
        camera.update();
    }

    public void dispose() {
        jumpShadow.dispose();
        for (Texture texture : textures) {
            texture.dispose();
        }
    }

    private Texture createJumpShadow() {
        Pixmap shadow = new Pixmap(25, 25, Pixmap.Format.RGBA8888);
        shadow.setColor(0.06f, 0.08f, 0.16f, 0.22f);
        shadow.fillCircle(12, 12, 12);
        shadow.fillCircle(12, 12, 9);
        Texture texture = new Texture(shadow);
        shadow.dispose();
        return texture;
    }

    private void loadFrames(WizardPalette palette, String action, TextureRegion[][] frames) {
        for (int direction = 0; direction < DIRECTIONS.length; direction++) {
            Texture texture = palette.load(action, DIRECTIONS[direction]);
            texture.setFilter(TextureFilter.Nearest, TextureFilter.Nearest);
            textures.add(texture);
            for (int frame = 0; frame < frames[direction].length; frame++) {
                frames[direction][frame] = new TextureRegion(texture, frame * FRAME_SIZE, 0, FRAME_SIZE, FRAME_SIZE);
            }
        }
    }

    private void startAction(TextureRegion[][] frames) {
        activeActionFrames = frames;
        actionTime = 0f;
        if (frames == dashFrames) {
            dashDirection.set(moving ? movement : aim).nor();
            setFacing(dashDirection.x, dashDirection.y);
            actionTime = DASH_MOVE_START_FRAME * ACTION_FRAME_DURATION;
        }
        if (rooted()) {
            movingToTarget = false;
            moving = false;
        }
    }

    private void moveDuringDash(float previousActionTime, float currentActionTime) {
        float moveStart = DASH_MOVE_START_FRAME * ACTION_FRAME_DURATION;
        float moveEnd = DASH_MOVE_END_FRAME * ACTION_FRAME_DURATION;
        float activeStart = Math.max(previousActionTime, moveStart);
        float activeEnd = Math.min(currentActionTime, moveEnd);
        if (activeEnd > activeStart) {
            float speed = hero == Hero.BASTION ? DASH_SPEED * 0.7f : DASH_SPEED;
            collisions.move(position, movement.set(dashDirection).scl(speed * (activeEnd - activeStart)));
        }
    }

    private void setFacing(float x, float y) {
        int index = Math.round((float) (Math.atan2(y, x) / (Math.PI / 4.0)));
        facing = (index % DIRECTIONS.length + DIRECTIONS.length) % DIRECTIONS.length;
    }

    static int getFrameAtTime(float time, float[] durations) {
        float cycleDuration = 0f;
        for (float duration : durations) {
            cycleDuration += duration;
        }

        float frameTime = time % cycleDuration;
        for (int frame = 0; frame < durations.length; frame++) {
            if (frameTime < durations[frame]) {
                return frame;
            }
            frameTime -= durations[frame];
        }
        return durations.length - 1;
    }

}
