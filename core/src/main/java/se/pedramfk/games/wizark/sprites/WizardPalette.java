package se.pedramfk.games.wizark.sprites;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import se.pedramfk.games.wizark.RunState.Upgrade;

/** Recolor only cloth, crystal and spell pixels in the original animation strips. */
final class WizardPalette {
    private static final int[] CLOTH = {0x2c2d48, 0x393e61, 0x505981, 0x68759c, 0x8c9bbb};
    private static final int[] JADE = {0x11383f, 0x145057, 0x187769, 0x32a489, 0x81edbc};
    private static final int[] ROSE = {0x471933, 0x712645, 0xaa3052, 0xd9536b, 0xff9f9e};
    private static final int[] CRYSTAL = {0x2c4354, 0x48818b, 0x67aaa2, 0x8bcdb7, 0xb9e5cd, 0xf2f9e6,
            0xaa5451, 0xcb7355, 0xe79860, 0xf3bd7b, 0xf9dda1, 0xfff3d5};
    private static final int[] SOLAR = {0x873409, 0xbe5016, 0xf68013, 0xffc42c, 0xffed81, 0xfffee1};
    private static final int[] VOID = {0x431869, 0x7432b8, 0x9c40ee, 0xc36bff, 0xf2b2ff, 0xffebfe};

    static Texture load(String path, Upgrade robe, Upgrade staff) {
        if (robe == Upgrade.CLOAK && staff == Upgrade.STAFF) return new Texture(path);
        Pixmap strip = new Pixmap(Gdx.files.internal(path));
        strip.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < strip.getHeight(); y++) {
            for (int x = 0; x < strip.getWidth(); x++) {
                int pixel = strip.getPixel(x, y);
                if ((pixel & 255) == 0) continue;
                int color = pixel >>> 8;
                if (robe != Upgrade.CLOAK) color = replace(color, CLOTH, robe == Upgrade.JADE ? JADE : ROSE);
                if (staff != Upgrade.STAFF) color = replace(color, CRYSTAL, staff == Upgrade.SOLAR ? SOLAR : VOID);
                strip.drawPixel(x, y, (color << 8) | (pixel & 255));
            }
        }
        Texture texture = new Texture(strip);
        strip.dispose();
        return texture;
    }

    private static int replace(int color, int[] source, int[] target) {
        for (int i = 0; i < source.length; i++) {
            if (source[i] == color) return target[i % target.length];
        }
        return color;
    }
}
