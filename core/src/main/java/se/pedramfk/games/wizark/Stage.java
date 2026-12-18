package se.pedramfk.games.wizark;

import com.badlogic.gdx.graphics.Color;
import se.pedramfk.games.wizark.GroveArt.Icon;

import static se.pedramfk.games.wizark.GroveArt.Icon.*;

/** Each stage ends with a boss after the last group of enemies falls. */
enum Stage {
    MEADOW("South Meadow", "ffffff", "Briar King", "Step clear of the thorn circles", BRIAR_KING, 230,
            BRIAR, BRIAR, BRIAR, BRIAR, BRIAR),
    WOODS("Owlwood", "98c6d6", "Storm Owl", "Slip between the feather volleys", STORM_OWL, 410,
            WISP, BRIAR, WISP, BRIAR, RAM, BRIAR, WISP, RAM),
    SUN("Sun Hollow", "ffd09e", "Sun Scorpion", "Sidestep charges and venom pools", SUN_SCORPION, 660,
            RAM, BLOOM, BRIAR, BLOOM, RAM, WISP, RAM, BRIAR, BLOOM, RAM),
    FROST("Frost Court", "b2deff", "Frost Queen", "Dodge the ice cross or be slowed", FROST_QUEEN, 920,
            MOTH, WISP, RAM, MOTH, BLOOM, WISP, RAM, MOTH, BLOOM, WISP, MOTH, RAM),
    GATE("Starfall Gate", "b896e0", "The Warden", "Jump the rings. Dodge the eruptions.", WARDEN, 1550,
            BRIAR, RAM, WISP, MOTH, BLOOM, RAM, MOTH, BRIAR, WISP, BLOOM, RAM, MOTH, WISP, RAM);

    final String title, bossName, hint;
    final Color light;
    final Icon boss;
    final int bossHP;
    final Icon[] pack;

    Stage(String title, String light, String bossName, String hint, Icon boss, int bossHP, Icon... pack) {
        this.title = title;
        this.light = Color.valueOf(light);
        this.bossName = bossName;
        this.hint = hint;
        this.boss = boss;
        this.bossHP = bossHP;
        this.pack = pack;
    }
}
