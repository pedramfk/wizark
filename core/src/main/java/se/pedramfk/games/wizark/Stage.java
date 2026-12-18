package se.pedramfk.games.wizark;

import com.badlogic.gdx.graphics.Color;
import se.pedramfk.games.wizark.GroveArt.Icon;

import static se.pedramfk.games.wizark.GroveArt.Icon.*;

/** Locations are the five clearings marked in the grove. Each pack ends with one boss. */
enum Stage {
    MEADOW(1, "South Meadow", "ffffff", "Briar King", "Step clear of the thorn circles", BRIAR_KING, 210,
            5, BRIAR),
    WOODS(2, "Owlwood", "98c6d6", "Storm Owl", "Slip between the feather volleys", STORM_OWL, 325,
            8, WISP, BRIAR, WISP, BRIAR, RAM, BRIAR, WISP, RAM),
    SUN(3, "Sun Hollow", "ffd09e", "Sun Scorpion", "Sidestep charges and venom pools", SUN_SCORPION, 455,
            10, RAM, BLOOM, BRIAR, BLOOM, RAM, WISP, RAM, BRIAR, BLOOM, RAM),
    FROST(4, "Frost Court", "b2deff", "Frost Queen", "Dodge the ice cross or be slowed", FROST_QUEEN, 630,
            12, MOTH, WISP, RAM, MOTH, BLOOM, WISP, RAM, MOTH, BLOOM, WISP, MOTH, RAM),
    GATE(5, "Starfall Gate", "b896e0", "The Warden", "Jump the rings. Dodge the eruptions.", WARDEN, 900,
            14, BRIAR, RAM, WISP, MOTH, BLOOM, RAM, MOTH, BRIAR, WISP, BLOOM, RAM, MOTH, WISP, RAM),

    KEEP(3, "Broken Keep", "ffdeb3", "Evil Wallchy", "Dodge inside the temporary walls", WALLCHY, 830,
            12, RAM, WISP, BRIAR, RAM, BLOOM, BRIAR),
    FEN(2, "Singing Fen", "bee4ab", "Swampy", "Slam the swarm to make room", SWAMPY, 910,
            13, BLOOM, BRIAR, BRIAR, MOTH, BLOOM, WISP),
    VEIL(1, "Crimson Veil", "f9adbe", "Morlo", "Escape the red ring to stop the drain", MORLO, 1040,
            14, MOTH, RAM, WISP, MOTH, BRIAR, BLOOM),
    FORGE(5, "Brass Forge", "ffc697", "Torro", "Sidestep the turrets' arrow trails", TORRO, 1120,
            14, WISP, RAM, BLOOM, MOTH, RAM, WISP, RAM),
    BELFRY(4, "Lost Belfry", "b5e3f2", "Bellmaw", "Jump over the expanding sound waves", BELLMAW, 1390,
            15, RAM, MOTH, BRIAR, WISP, RAM, BLOOM),

    MIRAGE(2, "Foxfire", "fdb8da", "Hexfox", "Watch for blinks and foxfire", HEXFOX, 1250,
            14, MOTH, MOTH, BRIAR, BLOOM, WISP, RAM),
    ORBIT(5, "Ashfall", "dac5ff", "Astralis", "Move across the falling star trail", ASTRALIS, 1420,
            15, WISP, BRIAR, RAM, BLOOM, MOTH, BRIAR),
    THICKET(1, "Thorn Crown", "cee59e", "Briar King", "Dodge the thorns and seed volleys", BRIAR_KING, 1510,
            15, BRIAR, WISP, BRIAR, RAM, BLOOM, BRIAR, MOTH),
    GUST(4, "High Winds", "9bd4ff", "Storm Owl", "Feathers now come with ice traps", STORM_OWL, 1560,
            15, MOTH, BRIAR, WISP, MOTH, RAM, WISP),
    DUNES(3, "Ember Sands", "ffb886", "Sun Scorpion", "Dash out of the trail of fire", SUN_SCORPION, 1870,
            16, RAM, BLOOM, RAM, WISP, MOTH, RAM, BRIAR),

    TUNDRA(4, "Winter Moon", "bed7ff", "Frost Queen", "Jump the blast between ice crosses", FROST_QUEEN, 1700,
            15, MOTH, WISP, BRIAR, BLOOM, RAM, MOTH),
    BASTION(5, "Last Bastion", "d3bccd", "Evil Wallchy", "Move to a corner before the thorns", WALLCHY, 1790,
            16, RAM, BRIAR, WISP, BLOOM, BRIAR, MOTH),
    MIRE(2, "Deep Mire", "a6d9bb", "Swampy", "Watch for charging reinforcements", SWAMPY, 1850,
            16, BLOOM, WISP, RAM, BLOOM, MOTH, BRIAR),
    FANG(1, "Red Harvest", "ffb7a5", "Morlo", "Outrun the drain and dodge the fan", MORLO, 2000,
            16, MOTH, MOTH, RAM, WISP, BLOOM, BRIAR),
    RAMPART(3, "High Rampart", "ffe3a3", "Torro", "Keep moving between the turrets", TORRO, 2350,
            17, RAM, WISP, MOTH, BRIAR, RAM, BLOOM, WISP),

    TOLL(2, "Hollow Toll", "c8efb5", "Bellmaw", "Jump the rings and dodge the embers", BELLMAW, 2210,
            16, BRIAR, BLOOM, MOTH, RAM, WISP, RAM),
    PHANTOM(4, "Moonlit Mist", "e1b5fb", "Hexfox", "Mind the fire left at each portal", HEXFOX, 2350,
            17, WISP, MOTH, BRIAR, RAM, BLOOM, MOTH),
    SUPERNOVA(3, "Sunshower", "ffbd9d", "Astralis", "Look for the crossing star trails", ASTRALIS, 2480,
            17, BLOOM, BRIAR, WISP, RAM, MOTH, WISP),
    HEDGE(1, "Blackthorn", "bed6ab", "Briar King", "Jump the rings between root traps", BRIAR_KING, 2590,
            18, BRIAR, RAM, MOTH, BLOOM, BRIAR, WISP),
    VIGIL(5, "Night Watch", "a5a3f2", "The Warden", "Jump the blasts between eruptions", WARDEN, 3050,
            18, WISP, RAM, MOTH, BRIAR, BLOOM, RAM, WISP),

    SIEGE(3, "Castle Siege", "ffdaa7", "Evil Wallchy", "Avoid the turrets inside the keep", WALLCHY, 2820,
            18, RAM, BLOOM, RAM, BRIAR, WISP, MOTH),
    FLOOD(2, "Flood Tide", "98d5bd", "Swampy", "Jump the shock waves under the swarm", SWAMPY, 2880,
            18, BLOOM, MOTH, WISP, BRIAR, BLOOM, RAM),
    HUNGER(1, "Blood Moon", "ffaabe", "Morlo", "Keep clear of the growing drain", MORLO, 3050,
            19, MOTH, WISP, RAM, BRIAR, BLOOM, WISP),
    VOLLEY(4, "Iron Storm", "b2d8fa", "Torro", "Move between arrows and star trails", TORRO, 3220,
            19, RAM, WISP, MOTH, BLOOM, BRIAR, RAM),
    TOTALITY(5, "Totality", "c59ef0", "Eclipse", "Jump the pulse and dodge the stars", ECLIPSE, 3900,
            20, RAM, MOTH, WISP, BRIAR, BLOOM, MOTH, RAM, BLOOM, WISP, BRIAR);

    final int location;
    final String title, bossName, hint;
    final Color light;
    final Icon boss;
    final int bossHP;
    final Icon[] pack;

    Stage(int location, String title, String light, String bossName, String hint, Icon boss, int bossHP,
          int count, Icon... sequence) {
        this.location = location;
        this.title = title;
        this.light = Color.valueOf(light);
        this.bossName = bossName;
        this.hint = hint;
        this.boss = boss;
        this.bossHP = bossHP;
        pack = new Icon[count];
        for (int i = 0; i < count; i++) pack[i] = sequence[i % sequence.length];
    }
}
