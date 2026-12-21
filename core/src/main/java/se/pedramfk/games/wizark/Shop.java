package se.pedramfk.games.wizark;

import com.badlogic.gdx.graphics.Color;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A landmark's Tiled object name, map marker, sign position and trading rules. */
enum Shop {

    SUPPLIES("Supplies", null, "", "ffffff"),
    BAZAAR("Bazaar", "bazaar", "B", "ffda85"),
    COTTAGE("Cottage", "cottage", "C", "f06970"),
    WELL("Well", "well", "W", "5dbaf3", 0.61f, Format.GOLD),
    CAMP("Camp", "camp_tent", "T", "83f7d1", 0.9f, Format.OUTFITS),
    SENTINEL("Sentinel", "sentinel", "S", "c59aff", 0.9f, Format.SIGILS),
    SPIRE("Spire", "spire", "Sp", "fff4d8"),
    FOUNTAIN("Fountain", "fountain", "F", "79edff", 0.75f, Format.GOLD);

    enum Format { GOLD, SIGILS, OUTFITS }

    final String title, landmark, marker;
    final Color markerColor;
    final float signHeight;
    final Format format;

    Shop(String title, String landmark, String marker, String color) {
        this(title, landmark, marker, color, 0.9f, Format.GOLD);
    }

    Shop(String title, String landmark, String marker, String color, float signHeight, Format format) {
        this.title = title;
        this.landmark = landmark;
        this.marker = marker;
        this.markerColor = Color.valueOf(color);
        this.signHeight = signHeight;
        this.format = format;
    }

    static Shop forLandmark(String name) {
        for (Shop shop : values()) {
            if (shop.landmark != null && shop.landmark.equals(name)) return shop;
        }
        return null;
    }

    // Build on first use, after both enums have finished initializing.
    private List<Upgrade> stock;

    List<Upgrade> stock() {
        if (stock == null) {
            List<Upgrade> items = new ArrayList<>();
            for (Upgrade item : Upgrade.values()) if (item.shop == this) items.add(item);
            stock = Collections.unmodifiableList(items);
        }
        return stock;
    }

    boolean availableTo(Hero hero) {
        return this != FOUNTAIN || hero == Hero.WIZARD;
    }

    boolean complete(RunState run) {
        for (Upgrade item : stock()) {
            if (run.level(item) < item.maxLevel) return false;
        }
        return true;
    }

    int pageSize() {
        return format == Format.OUTFITS ? 10 : 6;
    }

    int pageStart(int selected) {
        return selected / pageSize() * pageSize();
    }

    int visibleCount(int selected) {
        return Math.min(pageSize(), stock().size() - pageStart(selected));
    }

    int funds(RunState run) {
        return format == Format.SIGILS ? run.sigils : run.coins;
    }

    boolean pay(RunState run, int price) {
        if (funds(run) < price) return false;
        if (format == Format.SIGILS) run.sigils -= price;
        else run.coins -= price;
        return true;
    }
    
}
