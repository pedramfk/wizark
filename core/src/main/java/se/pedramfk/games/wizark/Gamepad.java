package se.pedramfk.games.wizark;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.controllers.Controller;
import com.badlogic.gdx.controllers.ControllerMapping;
import com.badlogic.gdx.controllers.Controllers;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.GdxRuntimeException;

import java.util.EnumMap;
import java.util.EnumSet;

import static se.pedramfk.games.wizark.Gamepad.Button.*;

/** A single snapshot per frame, shared by gameplay and menus. */
final class Gamepad {
    enum Button {
        A("A"), B("B"), X("X"), Y("Y"), L("L"), R("R"), ZL("ZL"), ZR("ZR"),
        PLUS("+"), MINUS("-"), LEFT("D-L"), RIGHT("D-R"), DOWN("D-Dn"), UP("D-Up"), L3("L3"), R3("R3");

        final String label;

        Button(String label) {
            this.label = label;
        }
    }

    enum Action {
        STRIKE("Strike", ZR), DASH("Dash", ZL), SLAM("Slam", L), BEAM("Beam", R),
        JUMP("Jump", B), STRIKE_ALT("Strike (alternate)", Y), DASH_ALT("Dash (alternate)", X),
        HEAL("Health potion", LEFT), MANA("Mana potion", RIGHT), TRADE("Trade", A),
        SUPPLIES("Open supplies", MINUS), NEXT_WAVE("Start next wave", UP), PAUSE("Pause", PLUS), MUTE("Toggle sound", DOWN);

        final String label;
        final Button defaultButton;

        Action(String label, Button defaultButton) {
            this.label = label;
            this.defaultButton = defaultButton;
        }
    }

    static final Action[] ACTIONS = Action.values();

    private static final float DEAD_ZONE = 0.20f;
    // The desktop Jamepad mapping exposes the SDL triggers only as axes.
    private static final int ZL_AXIS = 4, ZR_AXIS = 5;

    final Vector2 move = new Vector2();
    final Vector2 aim = new Vector2();
    private final EnumSet<Button> held = EnumSet.noneOf(Button.class);
    private final EnumSet<Button> previous = EnumSet.noneOf(Button.class);
    private final EnumMap<Action, Button> bindings = new EnumMap<>(Action.class);
    private Preferences preferences;
    private Controller controller;
    private boolean unavailable;
    private int stickX, stickY;
    boolean active, disconnected;
    int selectedUpgrade;

    private int shopSize = 4;

    Gamepad() {
        resetBindings();
    }

    void loadBindings(Preferences preferences) {
        this.preferences = preferences;
        try {
            EnumMap<Action, Button> loaded = new EnumMap<>(Action.class);
            EnumSet<Button> used = EnumSet.noneOf(Button.class);
            for (Action action : ACTIONS) {
                Button button = Button.valueOf(preferences.getString(action.name(), action.defaultButton.name()));
                if (!used.add(button)) return;
                loaded.put(action, button);
            }
            bindings.putAll(loaded);
        } catch (IllegalArgumentException ignored) {
            // Retain defaults when settings contain an unknown button.
        }
    }

    private void saveBindings() {
        if (preferences == null) return;
        for (Action action : ACTIONS) preferences.putString(action.name(), bindings.get(action).name());
        preferences.flush();
    }

    void resetBindings() {
        for (Action action : ACTIONS) bindings.put(action, action.defaultButton);
        saveBindings();
    }

    void bind(Action selected, Button button) {
        Button old = bindings.get(selected);
        for (Action action : ACTIONS) {
            if (bindings.get(action) == button) {
                bindings.put(action, old);
                break;
            }
        }
        bindings.put(selected, button);
        saveBindings();
    }

    String label(Action action) {
        return bindings.get(action).label;
    }

    String labels(Action action, Action alternate) {
        return label(action) + " / " + label(alternate);
    }

    boolean connected() {
        return controller != null;
    }

    Button newlyPressedButton() {
        for (Button button : held) {
            if (!previous.contains(button)) return button;
        }
        return null;
    }

    void poll(int choices) {
        shopSize = choices;
        Controller current = null;
        if (!unavailable) {
            try {
                Array<Controller> pads = Controllers.getControllers();
                current = Controllers.getCurrent();
                if (current == null && pads.size > 0) current = pads.first();
            } catch (GdxRuntimeException | LinkageError error) {
                unavailable = true;
                Gdx.app.error("Wizark", "Gamepad unavailable. Keyboard and mouse are still enabled.", error);
            }
        }
        Input input = Gdx.input;
        boolean desktopInput = input.isKeyJustPressed(Input.Keys.ANY_KEY)
                || input.isButtonJustPressed(Input.Buttons.LEFT) || input.isButtonJustPressed(Input.Buttons.RIGHT)
                || input.getDeltaX() != 0 || input.getDeltaY() != 0;
        read(current, desktopInput, choices > 0);
    }

    void read(Controller pad, boolean desktopInput, boolean shopping) {
        boolean changed = controller != pad;
        disconnected = changed && active && controller != null && pad == null;
        controller = pad;
        previous.clear();
        if (!changed) previous.addAll(held);
        held.clear();
        move.setZero();
        aim.setZero();
        if (changed) stickX = stickY = 0;
        if (pad == null) {
            active = false;
            return;
        }

        ControllerMapping m = pad.getMapping();
        stick(move, m.axisLeftX, m.axisLeftY);
        stick(aim, m.axisRightX, m.axisRightY);
        button(Button.A, m.buttonA);
        button(Button.B, m.buttonB);
        button(Button.Y, m.buttonY);
        button(Button.X, m.buttonX);
        button(Button.L, m.buttonL1);
        button(Button.R, m.buttonR1);
        button(Button.L3, m.buttonLeftStick);
        button(Button.R3, m.buttonRightStick);
        button(Button.PLUS, m.buttonStart);
        button(Button.MINUS, m.buttonBack);
        button(Button.LEFT, m.buttonDpadLeft);
        button(Button.RIGHT, m.buttonDpadRight);
        button(Button.DOWN, m.buttonDpadDown);
        button(Button.UP, m.buttonDpadUp);
        if (trigger(m.buttonL2, ZL_AXIS)) held.add(Button.ZL);
        if (trigger(m.buttonR2, ZR_AXIS)) held.add(Button.ZR);

        if (!previous.containsAll(held)) active = true;
        else if (desktopInput) active = false;
        else if (changed || !move.isZero() || !aim.isZero() || !held.isEmpty()) active = true;

        // A held stick must not keep selecting cards or move selection when a wave ends.
        int x = direction(move.x, stickX);
        int y = direction(move.y, stickY);
        if (shopping && active) {
            int row = selectedUpgrade / 2;
            int column = selectedUpgrade % 2;
            if (pressed(Button.LEFT) || (x < 0 && stickX >= 0)) column = 0;
            if (pressed(Button.RIGHT) || (x > 0 && stickX <= 0)) column = 1;
            if (pressed(Button.UP) || (y > 0 && stickY <= 0)) row = Math.max(0, row - 1);
            if (pressed(Button.DOWN) || (y < 0 && stickY >= 0)) row = Math.min((shopSize - 1) / 2, row + 1);
            selectedUpgrade = Math.min(row * 2 + column, shopSize - 1);
        }
        stickX = x;
        stickY = y;
        if (aim.isZero()) aim.set(move);
        aim.nor();
    }

    private int direction(float value, int last) {
        if (Math.abs(value) < 0.25f) return 0;
        return Math.abs(value) < 0.55f ? last : (value > 0 ? 1 : -1);
    }

    private void stick(Vector2 out, int x, int y) {
        if (x < 0 || y < 0 || Math.max(x, y) >= controller.getAxisCount()) return;
        out.set(controller.getAxis(x), -controller.getAxis(y));
        float length = out.len();
        if (length <= DEAD_ZONE) out.setZero();
        else out.scl((Math.min(length, 1f) - DEAD_ZONE) / ((1 - DEAD_ZONE) * length));
    }

    private boolean trigger(int button, int axis) {
        if (button >= 0) return controller.getButton(button);
        return controller.getAxisCount() > axis && controller.getAxis(axis) > 0.5f;
    }

    private void button(Button button, int index) {
        if (index >= 0 && controller.getButton(index)) held.add(button);
    }

    boolean down(Button button) {
        return active && held.contains(button);
    }

    boolean pressed(Button button) {
        return down(button) && !previous.contains(button);
    }

    boolean down(Action action) {
        return down(bindings.get(action));
    }

    boolean pressed(Action action) {
        return pressed(bindings.get(action));
    }
}
