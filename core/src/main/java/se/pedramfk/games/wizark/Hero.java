package se.pedramfk.games.wizark;

/** Both heroes use the same four input slots, saved timers and upgrade ranks. */
public enum Hero {
    WIZARD("Wizard", "Piercing spells and close defense"),
    TEMPEST("Tempest", "Chain lightning and area control");

    final String label, style;

    Hero(String label, String style) {
        this.label = label;
        this.style = style;
    }

    Hero next() {
        return this == WIZARD ? TEMPEST : WIZARD;
    }

    String spellNames() {
        StringBuilder names = new StringBuilder();
        for (Ability spell : Ability.ALL) {
            if (names.length() > 0) names.append("   ");
            names.append(spell.title(this));
        }
        return names.toString();
    }
}
