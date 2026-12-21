package se.pedramfk.games.wizark;

import com.badlogic.gdx.maps.tiled.objects.TiledMapTileMapObject;
import com.badlogic.gdx.math.Vector2;

import java.util.ArrayList;
import java.util.List;
import java.util.EnumSet;

/**
 * Match interaction points and signs to the bottom center of the rendered buildings.
 */
final class LandmarkShops {

    private static final float REACH = 80;
    final List<Site> sites = new ArrayList<>();
    final EnumSet<Shop> legend = EnumSet.noneOf(Shop.class);
    Vector2 gate;

    static final class Site {
        final Shop shop;
        final Vector2 position;
        final float height;

        Site(Shop shop, TiledMapTileMapObject object) {
            this.shop = shop;
            float width = object.getTextureRegion().getRegionWidth() * object.getScaleX();
            position = new Vector2(object.getX() + width / 2, object.getY());
            height = object.getTextureRegion().getRegionHeight() * object.getScaleY();
        }
    }

    LandmarkShops(List<TiledMapTileMapObject> landmarks) {

        for (TiledMapTileMapObject object : landmarks) {

            String name = object.getName();
            if ("waygate".equals(name)) {
                float width = object.getTextureRegion().getRegionWidth() * object.getScaleX();
                gate = new Vector2(object.getX() + width / 2, object.getY());
            }

            Shop shop = Shop.forLandmark(name);
            if (shop != null) {
                sites.add(new Site(shop, object));
                legend.add(shop);
            }
        }
    }

    boolean atGate(Vector2 hero) {
        return gate != null && gate.dst2(hero) <= REACH * REACH;
    }

    Site nearest(Vector2 hero) {
        float best = REACH * REACH;
        Site result = null;
        for (Site site : sites) {
            float distance = site.position.dst2(hero);
            if (distance <= best) {
                best = distance;
                result = site;
            }
        }
        return result;
    }
}
