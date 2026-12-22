package se.pedramfk.games.wizark.sprites;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.IntIntMap;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import se.pedramfk.games.wizark.Hero;
import se.pedramfk.games.wizark.Upgrade;

import static se.pedramfk.games.wizark.sprites.Player.FRAME_SIZE;

/** Recolor the animation strips and bake in effects once per outfit. */
final class WizardPalette {
    private static final String ROOT = "sprites/wizard/v2/";
    private static final JsonValue FRAMES = new JsonReader().parse(Gdx.files.internal(ROOT + "wizard.json")).get("frames");
    private static final int[] CLOTH = {0x2c2d48, 0x393e61, 0x505981, 0x68759c, 0x8c9bbb};
    private static final int[] SCARF = {0x502838, 0x763244, 0xa74651, 0xc85a58, 0xde7865};
    private static final int[] CRYSTAL = {0x2c4354, 0x48818b, 0x67aaa2, 0x8bcdb7, 0xb9e5cd, 0xf2f9e6,
            0xaa5451, 0xcb7355, 0xe79860, 0xf3bd7b, 0xf9dda1, 0xfff3d5};

    private final IntIntMap colors = new IntIntMap();
    private final Upgrade robe, staff;
    private final Hero hero;

    WizardPalette(Upgrade robe, Upgrade staff, Hero hero) {
        this.hero = hero;
        if (hero == Hero.TEMPEST) {
            dye(CLOTH, 0x28174b, 0x47337d, 0x6356b6, 0x9286fa, 0xd9cfff);
            dye(SCARF, 0x133854, 0x185c89, 0x2698b5, 0x5be2ef, 0xccffff);
        } else if (hero == Hero.PYRE) {
            dye(CLOTH, 0x321732, 0x632035, 0xa62c2a, 0xe94f28, 0xff9750);
            dye(SCARF, 0x803720, 0xcf651b, 0xff9f21, 0xffda4b, 0xfff8b8);
            dye(CRYSTAL, 0x8c1f24, 0xc9332d, 0xf45c21, 0xff9d24, 0xffde55, 0xfffcc5);
        } else if (hero == Hero.BASTION) {
            dye(CLOTH, 0x182338, 0x304665, 0x506989, 0x8cacca, 0xd1e4eb);
            dye(SCARF, 0x553320, 0x9b551f, 0xd78824, 0xffc749, 0xffeba2);
            dye(CRYSTAL, 0x703219, 0xb45421, 0xe58927, 0xffb534, 0xffe786, 0xfffee1);
        } else if (hero == Hero.DRUID) {
            dye(CLOTH, 0x102e32, 0x175047, 0x287649, 0x61aa48, 0xa6d558);
            dye(SCARF, 0x532c24, 0x86412b, 0xb67736, 0xedb449, 0xffef96);
            dye(CRYSTAL, 0x143934, 0x136b48, 0x21a763, 0x84e356, 0xcaff75, 0xf5ffd8);
        }
        this.robe = robe;
        this.staff = staff;
        switch (robe) {
            case JADE: dye(CLOTH, 0x11383f, 0x145057, 0x187769, 0x32a489, 0x81edbc); break;
            case ROSE: dye(CLOTH, 0x471933, 0x712645, 0xaa3052, 0xd9536b, 0xff9f9e); break;
            case AURORA:
                dye(CLOTH, 0x29185a, 0x43289b, 0x7044dd, 0xaf82fd, 0x96fff6);
                dye(SCARF, 0x102e5d, 0x164f74, 0x148b9f, 0x27dbc7, 0xafffee);
                break;
            case CINDER:
                dye(CLOTH, 0x46152d, 0x84253b, 0xcd3824, 0xff8622, 0xffef81);
                dye(SCARF, 0x411939, 0x7f2942, 0xd45921, 0xffb835, 0xfff999);
                break;
        }
        switch (staff) {
            case SOLAR: dye(CRYSTAL, 0x873409, 0xbe5016, 0xf68013, 0xffc42c, 0xffed81, 0xfffee1); break;
            case VOID: dye(CRYSTAL, 0x431869, 0x7432b8, 0x9c40ee, 0xc36bff, 0xf2b2ff, 0xffebfe); break;
            case GLACIER: dye(CRYSTAL, 0x123989, 0x0b65ed, 0x2eaeff, 0x75edff, 0xc9f9ff, 0xffffff); break;
            case NOVA: dye(CRYSTAL, 0x681450, 0xc71b79, 0xff3191, 0xff7ac4, 0xffcdef, 0xfff9d5); break;
        }
    }

    private void dye(int[] source, int... target) {
        for (int i = 0; i < source.length; i++) colors.put(source[i], target[i % target.length]);
    }

    static float[] durations(String action) {
        float[] durations = new float[8];
        for (int i = 0; i < durations.length; i++) {
            durations[i] = FRAMES.get(action + "_S_0" + i + ".png").getFloat("duration") / 1000f;
        }
        return durations;
    }

    static Vector2 wandTip(String action, String direction, int frame, Vector2 out) {
        JsonValue tip = FRAMES.get(action + "_" + direction + "_0" + frame + ".png").get("wandTip");
        return out.set(tip.getInt("x") - FRAME_SIZE / 2f, FRAME_SIZE - Player.PLAYER_PIVOT_FROM_BOTTOM - tip.getInt("y"));
    }

    Texture load(String action, String direction) {
        String name = action + "_" + direction;
        String path = ROOT + "strips/" + action + "/" + name + ".png";
        if (colors.size == 0) return new Texture(path);
        Pixmap strip = new Pixmap(Gdx.files.internal(path));
        try {
            strip.setBlending(Pixmap.Blending.None);
            for (int frame = 0; frame < strip.getWidth() / FRAME_SIZE; frame++) {
                int left = frame * FRAME_SIZE;
                int hat = FRAME_SIZE;
                for (int y = 0; y < strip.getHeight(); y++) {
                    for (int x = left; x < left + FRAME_SIZE; x++) {
                        int pixel = strip.getPixel(x, y);
                        if ((pixel & 255) == 0) continue;
                        int color = pixel >>> 8;
                        if (color == 0x8c9bbb || color == 0x68759c) hat = Math.min(hat, y);
                        int dyed = colors.get(color, color);
                        if (dyed != color) strip.drawPixel(x, y, (dyed << 8) | (pixel & 255));
                    }
                }
                if (staff == Upgrade.GLACIER || staff == Upgrade.NOVA) {
                    JsonValue tip = FRAMES.get(name + "_0" + frame + ".png").get("wandTip");
                    boolean casting = !action.equals("idle") && !action.equals("jump") && !action.equals("run");
                    staffEffect(strip, left + tip.getInt("x"), tip.getInt("y"), frame, casting);
                }
                if (hat < FRAME_SIZE) {
                    int center = left + FRAME_SIZE / 2;
                    robeEffect(strip, center, hat, frame);
                    if (hero == Hero.TEMPEST) stormCrown(strip, center, hat, frame);
                    if (hero == Hero.PYRE) flames(strip, center, hat, frame);
                    if (hero == Hero.DRUID) antlers(strip, center, hat, frame);
                    if (hero == Hero.BASTION) battlements(strip, center, hat);
                }
            }
            return new Texture(strip);
        } finally {
            strip.dispose();
        }
    }

    private void battlements(Pixmap strip, int x, int hat) {
        // Steel merlons and a gold keystone track the hat across all directions.
        strip.setColor(0x152139ff);
        strip.fillRectangle(x - 13, hat + 3, 27, 9);
        for (int i = -1; i <= 1; i++) {
            int left = x + 10 * i - 3;
            strip.setColor(0x152139ff);
            strip.fillRectangle(left, hat - 3, 7, 8);
            strip.setColor(0x94b6d2ff);
            strip.fillRectangle(left + 1, hat - 2, 5, 6);
            strip.setColor(0xe4f6ffff);
            strip.fillRectangle(left + 1, hat - 2, 5, 2);
        }
        strip.setColor(0x597698ff);
        strip.fillRectangle(x - 12, hat + 4, 25, 4);
        strip.setColor(0xffbf3dff);
        strip.fillRectangle(x - 12, hat + 8, 25, 2);
        strip.fillCircle(x, hat + 7, 3);
        strip.drawPixel(x, hat + 6, 0xffffe2ff);
    }

    private void flames(Pixmap strip, int x, int hat, int frame) {
        for (int i = -1; i <= 1; i++) {
            int height = 11 + (i == 0 ? 5 : 0) + (frame + i * 2 + 8) % 4;
            for (int j = 0; j < height; j++) {
                int cx = x + i * (7 + j / 3) + Math.round(2 * MathUtils.sin(j * 0.48f + frame * 0.78f));
                int y = hat + 10 - j, w = 3 - j * 4 / height;
                strip.setColor(0x9e252aff);
                strip.drawLine(cx - w - 1, y, cx + w + 1, y);
                strip.setColor(j < 6 ? 0xffce33ff : 0xff7125ff);
                strip.drawLine(cx - w, y, cx + w, y);
                if (w >= 2) strip.drawPixel(cx, y, 0xfffaadff);
            }
            star(strip, x + 12 * i, hat - 8, frame + 3 * i + 8, 0xffcb43ff);
        }
    }

    private void antlers(Pixmap strip, int x, int hat, int frame) {
        for (int side = -1; side <= 1; side += 2) {
            for (int j = 0; j < 3; j++) {
                int px = x + side * (7 + 5 * j), py = hat + 12 - j * 5;
                for (int k = -1; k <= 1; k++) {
                    strip.setColor(k == 0 ? 0xffd58cff : 0x643a29ff);
                    strip.drawLine(px + k, py, px + k + side * 5, py - 5);
                    strip.drawLine(px + k, py, px + k, py - 7);
                }
                strip.setColor(0x165833ff);
                strip.fillCircle(px - side, py - 8, 3);
                strip.setColor(0x91de4eff);
                strip.fillCircle(px - side, py - 9, 2);
                strip.drawPixel(px - side, py - 10, 0xe2ff91ff);
            }
            star(strip, x + side * 22, hat - 5, frame + (side < 0 ? 4 : 0), 0xbcff55ff);
        }
    }

    // Anchor the swept lightning fins to the hat on every frame, including jumps.
    private void stormCrown(Pixmap strip, int x, int hat, int frame) {
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 13; i++) {
                int px = x + side * (6 + i);
                int py = hat + 10 - i - (i > 6 ? 3 : 0);
                int width = i < 7 ? 5 : 12 - i;
                strip.setColor(0x211c4bff);
                strip.drawLine(px, py - 1, px, py + width + 1);
                strip.setColor(0x4762d5ff);
                strip.drawLine(px, py, px, py + width);
                strip.drawPixel(px, py, 0xe9ffffff);
                if (width > 1) strip.drawPixel(px, py + 1, 0x50f1ffff);
            }
            star(strip, x + side * 17, hat - 3, frame + (side < 0 ? 4 : 0), 0x69edffff);
        }
        for (int i = -3; i <= 3; i++) {
            int w = (3 - Math.abs(i)) * 2 / 3;
            strip.setColor(0xffc552ff);
            strip.drawLine(x - w, hat + 7 + i, x + w, hat + 7 + i);
        }
        strip.setColor(0xffffeaff);
        strip.drawLine(x, hat + 6, x, hat + 8);
    }

    private void staffEffect(Pixmap strip, int x, int y, int frame, boolean casting) {
        if (staff == Upgrade.GLACIER) {
            for (int side = -1; side <= 1; side += 2) {
                int age = (frame + (side < 0 ? 4 : 0)) % 8;
                int sx = x + side * 4;
                int sy = y - Math.abs(age - 4) / 2;
                if (!casting) {
                    strip.drawPixel(sx - side, sy + 2, 0x145cb6ff);
                    strip.drawPixel(sx - side, sy + 1, 0x1685ffff);
                    strip.drawPixel(sx, sy + 1, 0x1685ffff);
                    strip.drawPixel(sx, sy, 0x46c9ffff);
                    strip.drawPixel(sx + side, sy, 0x46c9ffff);
                    strip.drawPixel(sx, sy - 1, 0xb0f9ffff);
                    strip.drawPixel(sx + side, sy - 1, 0x46c9ffff);
                    strip.drawPixel(sx + side, sy - 2, 0xb0f9ffff);
                }
                star(strip, x + side * 8, y + age - 6, age + 1, 0x77edffff);
            }
        } else {
            // The near arc crosses the crystal. Keep spell animations in front of it.
            for (int i = 0; i < 48; i++) {
                float angle = i * 7.5f;
                int dx = Math.round(7 * MathUtils.cosDeg(angle));
                int py = y + Math.round(2 * MathUtils.sinDeg(angle) - 0.4f * dx);
                if (i < 24 && Math.abs(dx) <= 5 && !casting) strip.drawPixel(x + dx, py, 0xffd0e7ff);
                else dot(strip, x + dx, py, 0xff4aaddc);
                if (i % 24 == frame * 6 % 24) star(strip, x + dx, py, 3, 0xffb3e1ff);
            }
        }
    }

    private void robeEffect(Pixmap strip, int x, int hat, int frame) {
        if (robe == Upgrade.AURORA) {
            star(strip, x - 12, hat + 4, frame, 0x86fffaff);
            star(strip, x + 17, hat + 5, frame + 3, 0xf5abffff);
            star(strip, x + 20, hat + 21, frame + 6, 0x86fffaff);
            star(strip, x - 17, hat + 31, frame + 1, 0xf5abffff);
        } else if (robe == Upgrade.CINDER) {
            for (int i = 0; i < 6; i++) {
                int age = (frame + i * 3) % 8;
                int side = i % 2 == 0 ? -1 : 1;
                int px = x + side * (14 + i + age % 3);
                int py = hat + 35 - age * 4;
                dot(strip, px, py, age < 5 ? 0xffed6bff : 0xffbd37ff);
                dot(strip, px, py - 1, 0xff8126ff);
                if (age < 5) {
                    dot(strip, px - 1, py, 0xf84719ff);
                    dot(strip, px + 1, py, 0xf84719ff);
                    dot(strip, px + side, py - 2, 0xff8126ff);
                }
            }
        }
    }

    private static void star(Pixmap strip, int x, int y, int frame, int color) {
        int size = 3 - Math.abs(4 - frame % 8);
        if (size < 0) return;
        dot(strip, x, y, 0xfffbeaff);
        for (int d = 1; d <= size; d++) {
            dot(strip, x, y - d, color);
            dot(strip, x, y + d, color);
            if (d < size || size == 1) {
                dot(strip, x - d, y, color);
                dot(strip, x + d, y, color);
            }
        }
    }

    private static void dot(Pixmap strip, int x, int y, int color) {
        if (y >= 0 && y < strip.getHeight() && (strip.getPixel(x, y) & 255) == 0) strip.drawPixel(x, y, color);
    }
}
