package se.pedramfk.games.wizark;

import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.controllers.Controller;
import com.badlogic.gdx.controllers.ControllerMapping;
import com.badlogic.gdx.utils.Array;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.*;
import static se.pedramfk.games.wizark.Gamepad.Action.*;
import static se.pedramfk.games.wizark.Gamepad.Button.*;

public class GamepadTest {
    private final Gamepad pad = new Gamepad();
    private final float[] axes = new float[6];
    private final boolean[] buttons = new boolean[15];
    // SDL stick axes, face buttons, minus/plus, shoulders and D-pad.
    private final ControllerMapping mapping = new ControllerMapping(
            0, 1, 2, 3, 0, 1, 2, 3, 4, 6, 9, -1, 10, -1, 7, 8, 11, 12, 13, 14) {};
    private final Controller usb = device(axes, buttons);

    private Controller device(float[] axes, boolean[] buttons) {
        return (Controller) Proxy.newProxyInstance(Controller.class.getClassLoader(),
            new Class<?>[]{Controller.class}, (proxy, method, args) -> {
                switch (method.getName()) {
                    case "getName": return "Nintendo Switch Pro Controller";
                    case "getMapping": return mapping;
                    case "getAxisCount": return axes.length;
                    case "getAxis": return axes[(int) args[0]];
                    case "getButton": return buttons[(int) args[0]];
                    default: throw new AssertionError(method);
                }
            });
    }

    @Test public void twoPadsKeepIndependentSticksTriggerEdgesAndBindingsWhenReordered() {
        LocalControls controls = new LocalControls();
        float[] otherAxes = new float[6];
        boolean[] otherButtons = new boolean[15];
        Controller other = device(otherAxes, otherButtons);
        Array<Controller> devices = Array.with(usb, other);
        controls.layout.bind(JUMP, ZL);
        axes[0] = axes[5] = 1;
        otherAxes[0] = -1;
        otherAxes[3] = otherAxes[4] = 1;
        controls.read(devices, true, true, 0);
        Gamepad first = controls.pad(0), second = controls.pad(1);
        assertEquals(1, first.move.x, 0);
        assertEquals(-1, second.move.x, 0);
        assertEquals(-1, second.aim.y, 0);
        assertTrue(first.pressed(STRIKE));
        assertFalse(second.down(STRIKE));
        assertFalse(first.pressed(JUMP));
        assertTrue(second.pressed(JUMP));

        devices.reverse();
        otherButtons[mapping.buttonStart] = true;
        controls.read(devices, true, false, 0);
        assertSame(usb, first.controller);
        assertSame(other, second.controller);
        assertTrue(first.down(STRIKE));
        assertFalse(first.pressed(STRIKE));
        assertFalse(second.pressed(JUMP));
        assertTrue(second.pressed(PAUSE));
        assertFalse(first.pressed(PAUSE));
        assertFalse(controls.disconnected);

        devices.removeValue(usb, true);
        controls.read(devices, true, false, 0);
        assertTrue(controls.disconnected);
        assertFalse(first.down(STRIKE));
        assertSame(other, second.controller);
        assertFalse(second.pressed(PAUSE));
        devices.add(usb);
        controls.read(devices, true, false, 0);
        assertSame(usb, first.controller);
        assertSame(other, second.controller);
        assertFalse(controls.disconnected);
    }

    @Test public void lonePadBelongsToPlayerTwoAndKeyboardActivityCannotDisableIt() {
        LocalControls controls = new LocalControls();
        Array<Controller> devices = Array.with(usb);
        controls.read(devices, false, false, 0);
        assertSame(usb, controls.pad(0).controller);
        axes[5] = 1;
        controls.read(devices, true, true, 0);
        controls.read(devices, true, true, 0);
        assertFalse(controls.pad(0).connected());
        assertTrue(controls.pad(1).down(STRIKE));
        Controller other = device(new float[6], new boolean[15]);
        devices.add(other);
        controls.read(devices, true, true, 0);
        assertSame(usb, controls.pad(1).controller);
        assertSame(other, controls.pad(0).controller);
    }

    @Test public void sticksFilterDriftAndAllowIndependentMovementAndAim() {
        axes[0] = axes[1] = 0.1f;
        axes[2] = 0.18f;
        pad.read(usb, false, false);
        assertTrue(pad.move.isZero());
        assertTrue(pad.aim.isZero());

        axes[0] = 0.6f;
        axes[1] = 0;
        pad.read(usb, false, false);
        assertEquals(0.5f, pad.move.x, 0.001f);
        assertEquals(1, pad.aim.x, 0.001f);

        axes[0] = 1;
        axes[1] = 1;
        axes[2] = 0;
        axes[3] = -0.75f;
        pad.read(usb, false, false);
        assertEquals(1, pad.move.len(), 0.001f);
        assertTrue(pad.move.y < 0);
        assertEquals(1, pad.aim.y, 0.001f);
    }

    @Test public void triggersAndFaceButtonsSupportContinuousFireAndSingleDash() {
        axes[4] = axes[5] = 1;
        pad.read(usb, false, false);
        assertTrue(pad.pressed(DASH));
        assertTrue(pad.down(STRIKE));
        pad.read(usb, false, false);
        assertFalse(pad.pressed(DASH));
        assertTrue(pad.down(STRIKE));

        axes[4] = axes[5] = 0;
        pad.read(usb, false, false);
        assertFalse(pad.down(STRIKE));
        buttons[mapping.buttonX] = buttons[mapping.buttonY] = true;
        pad.read(usb, false, false);
        assertTrue(pad.pressed(DASH_ALT));
        assertTrue(pad.down(STRIKE_ALT));
    }

    @Test public void heldMovementDoesNotChangeShopSelectionAndHoldingAOnlyBuysOnce() {
        axes[0] = 1;
        pad.read(usb, false, false);
        pad.read(usb, false, true);
        assertEquals(0, pad.selectedUpgrade);
        axes[0] = 0;
        buttons[mapping.buttonDpadRight] = true;
        pad.read(usb, false, true);
        assertEquals(1, pad.selectedUpgrade);
        axes[1] = 1;
        pad.read(usb, false, true);
        assertEquals(3, pad.selectedUpgrade);
        buttons[mapping.buttonA] = true;
        pad.read(usb, false, true);
        assertTrue(pad.pressed(A));
        pad.read(usb, false, true);
        assertFalse(pad.pressed(A));
    }

    @Test public void keyboardAndControllerCanTakeTurnsAndUnplugClearsInput() {
        pad.read(usb, false, false);
        assertTrue(pad.active);
        pad.read(usb, true, false);
        axes[1] = 0.03f;
        pad.read(usb, false, false);
        assertFalse(pad.active);
        buttons[mapping.buttonStart] = true;
        axes[5] = 1;
        pad.read(usb, false, false);
        assertTrue(pad.active);
        assertTrue(pad.pressed(PLUS));
        pad.read(null, false, false);
        assertTrue(pad.disconnected);
        assertFalse(pad.down(STRIKE));
        assertFalse(pad.active);
        pad.read(null, false, false);
        assertFalse(pad.disconnected);
        pad.read(usb, false, false);
        assertTrue(pad.pressed(PLUS));
    }

    @Test public void unusedNavigationPressesStayFixedWhenGameplayButtonsSwap() {
        pad.bind(BEAM, A);
        assertEquals("A", pad.label(BEAM));
        assertEquals("R", pad.label(TRADE));

        pad.read(usb, false, false);
        buttons[mapping.buttonA] = true;
        pad.read(usb, false, false);
        assertEquals(A, pad.newlyPressedButton());
        assertTrue(pad.pressed(BEAM));
        assertTrue(pad.pressed(A));
        assertFalse(pad.down(TRADE));
        pad.read(usb, false, false);
        assertNull(pad.newlyPressedButton());
        assertFalse(pad.pressed(BEAM));
        assertTrue(pad.down(BEAM));
    }

    @Test public void mappingsSurviveReloadAndResetDefaults() {
        Map<String, String> saved = new HashMap<>();
        Preferences preferences = (Preferences) Proxy.newProxyInstance(Preferences.class.getClassLoader(),
                new Class<?>[]{Preferences.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getString": return saved.getOrDefault(args[0], (String) args[1]);
                        case "putString": saved.put((String) args[0], (String) args[1]); return proxy;
                        case "flush": return null;
                        default: throw new AssertionError(method);
                    }
                });
        pad.loadBindings(preferences);
        pad.bind(JUMP, ZL);

        Gamepad reloaded = new Gamepad();
        reloaded.loadBindings(preferences);
        axes[4] = 1;
        reloaded.read(usb, false, false);
        assertTrue(reloaded.pressed(JUMP));
        assertFalse(reloaded.down(DASH));
        assertEquals("B", reloaded.label(DASH));

        // Simulate adding Dash to a layout in which Jump already uses ZL.
        saved.remove(DASH.name());
        Gamepad extended = new Gamepad();
        extended.loadBindings(preferences);
        assertEquals("ZL", extended.label(JUMP));
        assertNotEquals("ZL", extended.label(DASH));

        reloaded.resetBindings();
        Gamepad reset = new Gamepad();
        reset.loadBindings(preferences);
        assertEquals("B", reset.label(JUMP));
        assertEquals("ZL", reset.label(DASH));
    }
}
