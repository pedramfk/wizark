package se.pedramfk.games.wizark;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.controllers.Controller;
import com.badlogic.gdx.controllers.Controllers;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.GdxRuntimeException;
import se.pedramfk.games.wizark.Gamepad.Action;
import se.pedramfk.games.wizark.RunState.Mode;

/** Pin each USB device to one wizard. Only solo play follows the last input device. */
final class LocalControls {
    final Gamepad layout = new Gamepad();
    private final Gamepad[] pads = {layout, new Gamepad(layout)};
    final Hero[] heroes = {Hero.WIZARD, Hero.WIZARD};
    private final Array<Controller> empty = new Array<>();
    private boolean unavailable, local;
    Gamepad menu = layout;
    boolean disconnected;
    final Vector2 arrows = new Vector2(), autoAim = new Vector2();

    void poll(boolean multiplayer, int choices) {
        Array<Controller> devices = empty;
        if (!unavailable) {
            try {
                devices = Controllers.getControllers();
            } catch (GdxRuntimeException | LinkageError error) {
                unavailable = true;
                Gdx.app.error("Wizark", "Gamepad unavailable. Keyboard and mouse are still enabled.", error);
            }
        }
        Input input = Gdx.input;
        boolean desktop = input.isKeyJustPressed(Keys.ANY_KEY)
                || input.isButtonJustPressed(Input.Buttons.LEFT) || input.isButtonJustPressed(Input.Buttons.RIGHT)
                || input.getDeltaX() != 0 || input.getDeltaY() != 0;
        read(devices, multiplayer, desktop, choices);
    }

    void updateRumble(Battle battle, float dt) {
        Mode mode = battle.run.mode;
        boolean result = mode == Mode.LOST || (mode == Mode.WON && battle.versus);
        for (Fighter fighter : battle.fighters) {
            if (battle.mirror != null && fighter.index == 1) continue;
            if (mode != Mode.PLAYING && mode != Mode.REST && !result) {
                fighter.rumble.stop();
                continue;
            }
            Gamepad input = pad(fighter.index);
            Controller device = input.active ? input.controller : null;
            if (result && !battle.twoHumans()) {
                // Menu input can change here. Keep defeat feedback on the pad that played the run.
                device = fighter.rumble.controller();
                if (device != pads[0].controller && device != pads[1].controller) device = null;
            }
            float sustained = 0;
            // Let the knockout pulse fade while the player reads the upgrade cards.
            if (!fighter.alive() && battle.series == null) sustained = 0.72f;
            else if (mode == Mode.PLAYING && fighter.run.channelTime > 0) {
                sustained = 0.20f + 0.06f * fighter.run.level(Upgrade.CHANNEL);
            }
            fighter.rumble.update(device, dt, sustained);
        }
    }

    void read(Array<Controller> devices, boolean multiplayer, boolean desktop, int choices) {
        local = multiplayer;
        // With one controller, leave WASD and the mouse for P1. While playing,
        // never move the remaining device if SDL compacts or reorders its list.
        Controller a = pads[0].controller, b = pads[1].controller;
        if (!devices.contains(a, true)) a = null;
        if (!devices.contains(b, true)) b = null;
        if (!local && devices.size == 1 && a != null) {
            Gamepad swap = pads[0];
            pads[0] = pads[1];
            pads[1] = swap;
            b = a;
            a = null;
        }
        for (int i = 0; i < devices.size; i++) {
            Controller device = devices.get(i);
            if (device == a || device == b) continue;
            if (a == null && (devices.size > 1 || b != null)) a = device;
            else if (b == null) b = device;
        }
        disconnected = false;
        Gamepad buttonSource = null;
        for (int i = 0; i < 2; i++) {
            Gamepad pad = pads[i];
            pad.read(i == 0 ? a : b, !local && desktop, choices);
            if (pad.disconnected && (local || menu == pad)) disconnected = true;
            if (local) pad.active = pad.connected();
            if (pad.newlyPressedButton() != null) buttonSource = pad;
            if (!local && pad.active && (!menu.active || movingStick(i))) menu = pad;
        }
        // A stick held by the other player must not swallow a menu press.
        if (buttonSource != null) menu = buttonSource;
        if (!menu.connected()) menu = pads[0].connected() ? pads[0] : pads[1];
    }

    void startLocalPlay() {
        local = true;
        for (Gamepad pad : pads) pad.active = pad.connected();
    }

    Gamepad pad(int index) {
        return local ? pads[index] : menu;
    }

    boolean movingStick(int index) {
        return !pads[index].move.isZero() || !pads[index].aim.isZero();
    }

    String heroShortcut(int index) {
        return pads[index].connected() ? "R" : (index == 0 ? "Q" : "J");
    }

    boolean chooseHeroes(int clicked) {
        boolean changed = false;
        for (int i = 0; i < pads.length; i++) {
            if (clicked == i || pads[i].pressed(Gamepad.Button.R)
                    || Gdx.input.isKeyJustPressed(i == 0 ? Keys.Q : Keys.J)) {
                heroes[i] = heroes[i].next();
                changed = true;
            }
        }
        return changed;
    }

    String device(int index) {
        if (pads[index].connected()) return "Controller";
        return index == 0 ? "WASD + mouse" : "Arrows + auto-aim";
    }

    boolean pressed(int index, Action action) {
        if (pad(index).pressed(action)) return true;
        if (local && pad(index).connected()) return false;
        if (index == 0 && action == Action.STRIKE && Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT)) return true;
        if (index == 0 && action == Action.DASH && Gdx.input.isKeyJustPressed(Keys.SHIFT_RIGHT)) return true;
        int key = keyboard(index, action);
        return key != Keys.UNKNOWN && Gdx.input.isKeyJustPressed(key);
    }

    boolean down(int index, Action action) {
        if (pad(index).down(action)) return true;
        if (local && pad(index).connected()) return false;
        if (index == 0 && action == Action.STRIKE && Gdx.input.isButtonPressed(Input.Buttons.RIGHT)) return true;
        int key = keyboard(index, action);
        return key != Keys.UNKNOWN && Gdx.input.isKeyPressed(key);
    }

    String label(int index, Action action) {
        if (pad(index).active) return pad(index).label(action);
        if (index == 0 && keyboard(index, action) == Keys.SHIFT_LEFT) return "Shift";
        return Keys.toString(keyboard(index, action));
    }

    private static int keyboard(int index, Action action) {
        boolean second = index == 1;
        for (Ability spell : Ability.ALL) {
            if (spell.action == action) return second ? spell.partnerKey : spell.primaryKey;
        }
        switch (action) {
            case JUMP: return second ? Keys.O : Keys.SPACE;
            case HEAL: return second ? Keys.NUM_8 : Keys.NUM_1;
            case MANA: return second ? Keys.NUM_9 : Keys.NUM_2;
            case TRADE: return second ? Keys.L : Keys.F;
            case SUPPLIES: return second ? Keys.P : Keys.B;
            case NEXT_WAVE: return Keys.ENTER;
            default: return Keys.UNKNOWN;
        }
    }

    Ability requestedSpell(int index, Hero hero) {
        Ability held = null;
        for (Ability spell : Ability.ALL) {
            if (spell.repeats(hero)) {
                if (held(index, spell)) held = spell;
            } else if (pressed(index, spell.action) || (spell.alternate != null && pressed(index, spell.alternate))) {
                return spell;
            }
        }
        return held;
    }

    boolean held(int index, Ability spell) {
        return down(index, spell.action) || (spell.alternate != null && down(index, spell.alternate));
    }

    void arrowKeys(Battle battle, Fighter player) {
        arrows.setZero();
        if (Gdx.input.isKeyPressed(Keys.LEFT)) arrows.x--;
        if (Gdx.input.isKeyPressed(Keys.RIGHT)) arrows.x++;
        if (Gdx.input.isKeyPressed(Keys.UP)) arrows.y++;
        if (Gdx.input.isKeyPressed(Keys.DOWN)) arrows.y--;
        arrows.nor();
        Vector2 target = battle.versus ? battle.other(player).pos : null;
        for (Battle.Foe foe : battle.foes) {
            if (foe.summon > 0 || foe.health <= 0) continue;
            if (target == null || player.pos.dst2(foe.pos) < player.pos.dst2(target)) target = foe.pos;
        }
        if (target == null || target.equals(player.pos)) autoAim.set(arrows);
        else autoAim.set(target).sub(player.pos).nor();
    }
}
