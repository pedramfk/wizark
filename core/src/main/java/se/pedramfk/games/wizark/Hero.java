package se.pedramfk.games.wizark;

/** Spell names and control hints follow the four input slots in Ability. */
public enum Hero {
    WIZARD("Wizard", "Piercing spells and close defense",
            "Strike", "Hold to fire", "Dash", "Dash along movement",
            "Slam", "Slam and stun", "Beam", "Piercing beam"),
    TEMPEST("Tempest", "Chain lightning and area control",
            "Arc", "Arc chains once", "Surge", "Surge through foes",
            "Nova", "Nova stuns ahead", "Storm", "Hold, aim, release Storm"),
    PYRE("Pyre", "Build heat and unleash a fire cone",
            "Spark", "Spark hits build heat", "Stoke", "Stoke adds heat",
            "Forge", "Forge burns the ground", "Blaze", "Blaze spends all heat"),
    DRUID("Druid", "Plant seeds and burst them to heal",
            "Thorn", "Thorn hits plant seeds", "Sow", "Sow leaves a seed",
            "Bloom", "Bloom bursts seeds to heal", "Vine", "Vine roots and plants"),
    BASTION("Bastion", "Armored ram and sentry towers",
            "Ram", "Hold to ram, release to stun", "Dash", "Short, heavy dash",
            "Tremor", "Slow nearby enemies", "Tower", "Hold, aim, release Tower");

    static final Hero[] ALL = values();
    final String label, style;
    private final String[] spells, hints;

    Hero(String label, String style, String strike, String strikeHint, String dash, String dashHint,
         String slam, String slamHint, String beam, String beamHint) {
        this.label = label;
        this.style = style;
        spells = new String[]{strike, dash, slam, beam};
        hints = new String[]{strikeHint, dashHint, slamHint, beamHint};
    }

    Hero next() {
        return ALL[(ordinal() + 1) % ALL.length];
    }

    Hero previous() {
        return ALL[(ordinal() + ALL.length - 1) % ALL.length];
    }

    int baseHealth(boolean versus) {
        if (this == BASTION) return 130;
        return versus ? 120 : 100;
    }

    String spell(Ability ability) {
        return spells[ability.ordinal()];
    }

    String hint(Ability ability) {
        return hints[ability.ordinal()];
    }

    String spellNames() {
        return String.join("   ", spells);
    }
}
