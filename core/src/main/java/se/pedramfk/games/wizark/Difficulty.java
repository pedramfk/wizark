package se.pedramfk.games.wizark;

/** Campaign multipliers, expressed as percentages of the normal wave's stats. */
enum Difficulty {
    EASY("Easy", 80, 75, 90),
    NORMAL("Normal", 100, 100, 100),
    HARD("Hard", 120, 125, 110);

    static final Difficulty[] ALL = values();
    final String label;
    final int healthPercent, damagePercent, speedPercent;

    Difficulty(String label, int healthPercent, int damagePercent, int speedPercent) {
        this.label = label;
        this.healthPercent = healthPercent;
        this.damagePercent = damagePercent;
        this.speedPercent = speedPercent;
    }

    Difficulty step(int direction) {
        return ALL[Math.floorMod(ordinal() + direction, ALL.length)];
    }

    int health(int base) {
        return Math.max(1, Math.round(base * (healthPercent / 100f)));
    }

    float damage(float base) {
        return base * (damagePercent / 100f);
    }

    float speed(float base) {
        return base * (speedPercent / 100f);
    }
}
