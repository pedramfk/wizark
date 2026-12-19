package se.pedramfk.games.wizark;

import com.badlogic.gdx.maps.tiled.objects.TiledMapTileMapObject;
import com.badlogic.gdx.math.Vector2;
import se.pedramfk.games.wizark.RunState.Shop;

import java.util.ArrayList;
import java.util.List;

/** Match interaction points and signs to the bottom center of the rendered buildings. */
final class LandmarkShops {
    private static final float REACH = 80;
    final List<Site> sites = new ArrayList<>();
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
            if ("well".equals(name)) sites.add(new Site(Shop.WELL, object));
            if ("cottage".equals(name)) sites.add(new Site(Shop.COTTAGE, object));
            if ("bazaar".equals(name)) sites.add(new Site(Shop.BAZAAR, object));
            if ("camp_tent".equals(name)) sites.add(new Site(Shop.CAMP, object));
            if ("sentinel".equals(name)) sites.add(new Site(Shop.SENTINEL, object));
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
