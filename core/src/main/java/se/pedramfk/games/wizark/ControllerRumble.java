package se.pedramfk.games.wizark;

import com.badlogic.gdx.controllers.Controller;
import com.badlogic.gdx.math.MathUtils;


final class ControllerRumble {

    private static final float SUSTAIN_SECONDS = 0.45f;
    private static final float RENEW_SECONDS = 0.10f;

    private float pendingStrength, pendingTime;
    private float pulseStrength, pulseTime;
    private float outputStrength, outputTime;
    private Controller controller;
    private boolean supported;

    void hitTaken(int damage, int maxHealth) {
        float severity = Math.min(1, 2.5f * damage / maxHealth);
        pulse(MathUtils.lerp(0.19f, 0.92f, severity), MathUtils.lerp(0.09f, 0.34f, severity));
    }

    void hitDealt(int damage) {
        float severity = Math.min(1, damage / 90f);
        pulse(MathUtils.lerp(0.08f, 0.34f, severity), MathUtils.lerp(0.06f, 0.16f, severity));
    }

    void pulse(float strength, float seconds) {
        if (strength < pendingStrength) return;
        if (strength > pendingStrength) pendingTime = 0;
        pendingStrength = strength;
        pendingTime = Math.max(pendingTime, seconds);
    }

    Controller controller() {
        return controller;
    }

    void update(Controller device, float dt, float sustainedStrength) {
        if (device != controller) {
            silence();
            pulseStrength = pulseTime = 0;
            controller = device;
            supported = controller != null && controller.canVibrate();
        }
        pulseTime = Math.max(0, pulseTime - dt);
        outputTime = Math.max(0, outputTime - dt);
        if (pendingTime > 0 && (pulseTime == 0 || pendingStrength >= pulseStrength)) {
            pulseTime = pendingStrength == pulseStrength ? Math.max(pulseTime, pendingTime) : pendingTime;
            pulseStrength = pendingStrength;
        }
        pendingStrength = pendingTime = 0;
        if (!supported) return;

        float transientStrength = pulseTime > 0 ? pulseStrength : 0;
        float strength = Math.max(transientStrength, sustainedStrength);
        if (strength == 0) {
            silence();
            return;
        }
        float duration = sustainedStrength >= transientStrength ? SUSTAIN_SECONDS : pulseTime;
        if (strength != outputStrength || (outputTime < RENEW_SECONDS && duration > outputTime + 0.005f)) {
            controller.startVibration(Math.max(1, MathUtils.ceil(duration * 1000)), strength);
            outputStrength = strength;
            outputTime = duration;
        }
    }

    void stop() {
        silence();
        pendingStrength = pendingTime = pulseStrength = pulseTime = 0;
    }

    private void silence() {
        if (outputStrength > 0) controller.cancelVibration();
        outputStrength = outputTime = 0;
    }

}
