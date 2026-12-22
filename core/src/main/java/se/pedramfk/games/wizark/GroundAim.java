package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.Vector2;

/** Hold to position a ground spell with movement input. The spell commits on release. */
abstract class GroundAim {
    private static final float TARGET_SPEED = 420;
    final Fighter caster;
    final Battle battle;
    final RunState run;
    final Vector2 center = new Vector2(), input = new Vector2();
    boolean aiming;

    GroundAim(Fighter caster, Battle battle) {
        this.caster = caster;
        this.battle = battle;
        run = caster.run;
    }

    abstract float reach();
    abstract float radius();

    boolean visible() { return aiming; }

    void initialTarget(Vector2 direction) {
        center.set(caster.pos);
    }

    void steer(Vector2 direction, float dt) {
        if (!aiming) {
            initialTarget(direction);
            aiming = true;
        }
        center.mulAdd(input, TARGET_SPEED * dt);
        center.sub(caster.pos).limit(reach()).add(caster.pos);
        battle.collisions.clamp(center);
    }

    void cancel() {
        aiming = false;
        input.setZero();
    }
}
