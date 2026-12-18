package se.pedramfk.games.wizark;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.controllers.Controller;
import com.badlogic.gdx.controllers.ControllerMapping;
import com.badlogic.gdx.controllers.Controllers;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.GdxRuntimeException;

import java.util.EnumSet;

/** A single snapshot per frame, shared by gameplay and menus. */
final class Gamepad {
    enum Button { A, B, FIRE, DASH, SLAM, BEAM, PLUS, MINUS, LEFT, RIGHT, DOWN, UP }

    private static final float DEAD_ZONE = 0.20f;
    // The desktop Jamepad mapping exposes the SDL triggers only as axes.
    private static final int ZL_AXIS = 4, ZR_AXIS = 5;

    final Vector2 move = new Vector2();
    final Vector2 aim = new Vector2();
    private final EnumSet<Button> held = EnumSet.noneOf(Button.class);
    private final EnumSet<Button> previous = EnumSet.noneOf(Button.class);
    private Controller controller;
    private boolean unavailable;
    private int stickX, stickY;
    boolean active, disconnected;
    int selectedUpgrade;

    private int shopSize = 4;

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
        button(Button.FIRE, m.buttonY);
        button(Button.DASH, m.buttonX);
        button(Button.SLAM, m.buttonL1);
        button(Button.BEAM, m.buttonR1);
        button(Button.PLUS, m.buttonStart);
        button(Button.MINUS, m.buttonBack);
        button(Button.LEFT, m.buttonDpadLeft);
        button(Button.RIGHT, m.buttonDpadRight);
        button(Button.DOWN, m.buttonDpadDown);
        button(Button.UP, m.buttonDpadUp);
        if (trigger(m.buttonL2, ZL_AXIS)) held.add(Button.DASH);
        if (trigger(m.buttonR2, ZR_AXIS)) held.add(Button.FIRE);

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
}
