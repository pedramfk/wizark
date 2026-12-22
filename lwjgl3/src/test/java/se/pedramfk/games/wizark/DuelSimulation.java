package se.pedramfk.games.wizark;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Graphics;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TmxMapLoader;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.GdxNativesLoader;
import se.pedramfk.games.wizark.sprites.CollisionMap;
import se.pedramfk.games.wizark.sprites.GrovePaths;
import se.pedramfk.games.wizark.sprites.Player;

import java.lang.reflect.Proxy;
import java.util.Locale;
import java.util.Random;

import static se.pedramfk.games.wizark.Ability.*;
import static se.pedramfk.games.wizark.Upgrade.*;

/** Offline experiment. Both sides use the same controller, never the menu difficulty AI. */
public final class DuelSimulation {
    private static final float DT = 1f / 60;
    private static final int LIMIT = 60 * 75;
    private final TiledMap map = new TmxMapLoader().load("tiles/maps/tutorial-1.tmx");
    private final CollisionMap terrain = new CollisionMap(map,
            map.getProperties().get("width", Integer.class) * map.getProperties().get("tilewidth", Integer.class),
            map.getProperties().get("height", Integer.class) * map.getProperties().get("tileheight", Integer.class));
    private final GrovePaths paths = new GrovePaths(terrain);
    private final GroveSound sound = new GroveSound();
    private final GroveTreasure treasure = new GroveTreasure(map);
    private final int barrels = treasure.state.barrels.size();
    private final Player[][] players = new Player[2][Hero.ALL.length];

    private DuelSimulation() {
        treasure.prepareDuel();
        terrain.refreshProps();
    }

    // Load the arena and sprite animation data without creating a graphics context.
    private static void init() {
        GdxNativesLoader.load();
        Gdx.graphics = (Graphics) Proxy.newProxyInstance(Graphics.class.getClassLoader(), new Class<?>[]{Graphics.class},
                (proxy, method, args) -> false);
        Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(), new Class<?>[]{Files.class},
                (proxy, method, args) -> new FileHandle((String) args[0]));
        Gdx.gl = Gdx.gl20 = (GL20) Proxy.newProxyInstance(GL20.class.getClassLoader(), new Class<?>[]{GL20.class},
                (proxy, method, args) -> method.getReturnType() == int.class ? 1 : null);
    }

    private static final class Pilot {
        private static final int VELOCITY_FRAMES = 9;
        final Fighter self, rival;
        final Player body;
        final RunState run;
        final Random random;
        final int lag;
        final float spacing, accuracy, lead;
        final Vector2 aim = new Vector2(), move = new Vector2(), velocity = new Vector2();
        final Vector2[] seen = new Vector2[64];
        final boolean[] danger = new boolean[64], exposed = new boolean[64], seed = new boolean[64];
        int turn, side, decision, evade, hold;
        Ability action;
        boolean jump;

        Pilot(Battle battle, int index, Player body, long seedValue) {
            self = battle.fighters[index];
            rival = battle.other(self);
            run = self.run;
            this.body = body;
            random = new Random(seedValue);
            lag = 11 + random.nextInt(9);
            spacing = 95 + random.nextInt(3) * 90;
            accuracy = 2 + random.nextFloat() * 4;
            lead = 0.45f + random.nextFloat() * 0.55f;
            side = random.nextBoolean() ? 1 : -1;
            aim.set(rival.pos).sub(self.pos).nor();
            for (int i = 0; i < seen.length; i++) seen[i] = rival.pos.cpy();
        }

        void observe(Battle battle, int frame) {
            int i = frame % seen.length;
            seen[i].set(rival.pos);
            exposed[i] = !rival.dodging && rival.run.invulnerable < 0.15f;
            seed[i] = self.druid != null && self.druid.covers(rival.pos, 11);
            danger[i] = rival.tempest != null && rival.tempest.active()
                    && rival.tempest.center.dst(self.pos) < rival.tempest.radius() + 10;
            for (Battle.Shot shot : battle.shots) {
                if (shot.owner != rival) continue;
                float dx = self.pos.x - shot.pos.x, dy = self.pos.y - shot.pos.y;
                float t = (dx * shot.velocity.x + dy * shot.velocity.y) / shot.velocity.len2();
                if (t > 0 && t < 0.52f && Vector2.len(dx - t * shot.velocity.x, dy - t * shot.velocity.y) < 34) {
                    danger[i] = true;
                }
            }
        }

        boolean ready(Ability a) {
            return run.mana >= run.cost(a) && run.cooldown(a) <= 0;
        }

        void decide(Battle battle, int frame) {
            // Read only the opponent and hazard snapshot from before the reaction delay.
            int i = (frame - lag) % seen.length;
            Vector2 target = seen[i];
            float distance = target.dst(self.pos);
            int previous = (i + seen.length - VELOCITY_FRAMES) % seen.length;
            velocity.set(target).sub(seen[previous]).scl(1 / (VELOCITY_FRAMES * DT)).limit(155);
            aim.set(target).sub(self.pos).nor();
            if (frame >= turn || !terrainAhead(battle)) {
                side *= -1;
                turn = frame + 32 + random.nextInt(82);
            }
            move.set(-aim.y * side, aim.x * side).mulAdd(aim, (distance - spacing) / 60).nor();
            for (Battle.Drop drop : battle.drops) {
                boolean need = drop.kind == GroveArt.Icon.HEALTH ? run.health < run.maxHealth * 0.75f : run.mana < 38;
                if (need && drop.pos.dst(self.pos) < 195) move.set(drop.pos).sub(self.pos).nor();
            }
            if (run.health < run.maxHealth * 0.58f && run.healDelay == 0 && run.healthPotions > 0) run.drink(true);
            if (run.mana < 32 && run.manaDelay == 0 && run.manaPotions > 0) run.drink(false);
            if (!body.casting() && !body.jumping() && run.channelTime <= 0) {
                float reach = self.tempest != null ? self.tempest.reach() : self.pyre != null ? self.pyre.range()
                        : Battle.BEAM_LENGTH + run.effect(REACH);
                if (danger[i] && frame >= evade && random.nextFloat() < 0.55f) {
                    if (run.rootTime == 0 && ready(DASH)) action = DASH;
                    else jump = true;
                    evade = frame + 60 + random.nextInt(58);
                } else if (exposed[i]) {
                    if (ready(SLAM) && (seed[i] || distance < self.slamRadius() + (self.tempest == null ? 0 : 64))) {
                        action = SLAM;
                    } else if (distance <= reach && ready(BEAM)) {
                        action = BEAM;
                        if (run.hero == Hero.WIZARD && run.has(CHANNEL) && distance < Battle.BEAM_LENGTH
                                && run.mana >= run.cost(BEAM) + 35 && random.nextBoolean()) {
                            hold = frame + Math.round((BEAM.windup(run) + run.channelDuration()) / DT);
                        }
                    } else if (ready(DASH) && run.rootTime == 0 && distance < 110 && (self.tempest != null || run.has(RAMMING))) {
                        move.set(aim);
                        action = DASH;
                    } else if (ready(BOLT)) action = BOLT;
                }
            }
            float travel = action == BOLT ? distance / (self.tempest == null ? 420 : 460) : 0.16f;
            aim.set(target).sub(self.pos).mulAdd(velocity, lead * (lag * DT + travel)).nor()
                    .rotateDeg((float) random.nextGaussian() * accuracy);
        }

        boolean terrainAhead(Battle battle) {
            return battle.collisions.walkable(self.pos.x + move.x * 36, self.pos.y + move.y * 36);
        }

        void step(Battle battle, int frame) {
            if (self.ramming()) {
                body.ram(self.bastion.direction, DT);
                return;
            }
            if (run.stunTime > 0) {
                body.stop();
                hold = 0;
                return;
            }
            action = null;
            jump = false;
            if (frame >= lag && frame >= decision) {
                decision = frame + 5 + random.nextInt(5);
                decide(battle, frame);
            }
            boolean held = frame < hold;
            body.channel(run.channelTime > 0 && held, self.rayDirection);
            body.update(DT, null, move, aim, run.speedMultiplier(), false);
            self.moveHero(body.getX(), body.getY(), body.dashing(), aim, held);
            if (jump) body.jump(false);
            else if (action != null && self.cast(action, aim, action == BEAM && body.striking())) {
                body.cast(action, action == BEAM ? self.rayDirection : aim, run.has(QUICK_BEAM));
            }
            self.dodging = body.evading();
        }
    }

    private DuelSeries draft(Hero a, Hero b, String build, long seed) {
        MathUtils.random.setSeed(seed);
        DuelSeries series = new DuelSeries(a, b);
        if (build.equals("max")) return series;
        int rounds = Integer.parseInt(build);
        if (rounds < 0) throw new IllegalArgumentException("Expected a nonnegative upgrade count");
        for (int i = 0; i < rounds; i++) {
            series.finishRound(series.build(0), series.build(1));
            if (series.choices.isEmpty()) throw new IllegalArgumentException("Draft exhausted");
            series.choose(MathUtils.random(series.choices.size() - 1));
        }
        return series;
    }

    private Battle match(Hero a, Hero b, String build, long seed) {
        if (treasure.state.barrels.size() != barrels) {
            treasure.reset();
            treasure.prepareDuel();
            terrain.refreshProps();
        }
        DuelSeries series = draft(a, b, build, seed);
        RunState first = series.build(0), second = series.build(1);
        if (build.equals("max")) {
            for (RunState run : new RunState[]{first, second}) {
                run.grantDuelUpgrade(CHANNEL);
                for (Upgrade item : Upgrade.values()) while (DuelSeries.canPick(run, item)) run.grantDuelUpgrade(item);
                run.healthPotions = run.manaPotions = 1 + run.effect(SATCHEL);
            }
        }
        MathUtils.random.setSeed(seed ^ 0x13572468L);
        Battle battle = new Battle(terrain, paths, sound, 0, 0, first, second, true);
        battle.series = series;
        battle.countdown = 0;
        battle.treasure = treasure;
        Pilot[] pilots = new Pilot[2];
        for (Fighter f : battle.fighters) {
            int i = f.index, hero = f.run.hero.ordinal();
            Player player = players[i][hero];
            if (player == null) players[i][hero] = player = new Player(map, terrain, f.run.robe, f.run.staff, f.run.hero);
            player.reset(map);
            f.pos.set(player.getX() + (i == 0 ? -152 : 152), player.getY());
            if (!terrain.walkable(f.pos.x, f.pos.y)) throw new IllegalStateException("Blocked start");
            player.restorePosition(f.pos);
        }
        for (int i = 0; i < 2; i++) {
            pilots[i] = new Pilot(battle, i, players[i][battle.fighters[i].run.hero.ordinal()], seed + i * 1234567L);
        }
        for (int frame = 0; frame < LIMIT; frame++) {
            for (Pilot pilot : pilots) pilot.observe(battle, frame);
            for (Pilot pilot : pilots) pilot.step(battle, frame);
            Wizark.separatePlayers(battle, pilots[0].body, pilots[1].body, DT);
            battle.update(DT);
            if (first.mode == RunState.Mode.WON) break;
            for (Pilot pilot : pilots) {
                if (pilot.body.getX() != pilot.self.pos.x || pilot.body.getY() != pilot.self.pos.y) {
                    pilot.body.restorePosition(pilot.self.pos);
                }
            }
        }
        return battle;
    }

    private void run(int pairs, long seed, String build) {
        double[] scores = new double[Hero.ALL.length];
        int ties = 0, timeouts = 0, quick = 0;
        int[] samples = new int[Upgrade.values().length];
        double[] points = new double[samples.length];
        double seconds = 0;
        for (Hero a : Hero.ALL) for (Hero b : Hero.ALL) {
            if (a.ordinal() >= b.ordinal()) continue;
            double score = 0;
            for (int n = 0; n < pairs; n++) for (int side = 0; side < 2; side++) {
                Battle battle = match(side == 0 ? a : b, side == 0 ? b : a, build, seed + 104729L * n);
                RunState left = battle.fighters[side].run, right = battle.fighters[1 - side].run;
                if (left.health > 0 && right.health > 0) timeouts++;
                if (left.health == 0 && right.health == 0) ties++;
                double result = (left.health > 0) == (right.health > 0) ? 0.5 : left.health > 0 ? 1 : 0;
                score += result;
                if (battle.run.time < 5) quick++;
                for (Upgrade item : Upgrade.values()) {
                    if (item.isSkin() || left.level(item) == right.level(item)) continue;
                    samples[item.ordinal()]++;
                    points[item.ordinal()] += left.level(item) > right.level(item) ? result : 1 - result;
                }
                seconds += battle.run.time;
            }
            scores[a.ordinal()] += score;
            scores[b.ordinal()] += 2 * pairs - score;
            System.out.printf(Locale.ROOT, "%s %s vs %s %.1f%%%n", build, a, b, 50 * score / pairs);
        }
        System.out.printf(Locale.ROOT, "%s heroes", build);
        int fightsPerHero = (Hero.ALL.length - 1) * 2 * pairs;
        int total = fightsPerHero * Hero.ALL.length / 2;
        for (Hero hero : Hero.ALL) {
            System.out.printf(Locale.ROOT, " %s %.1f%%", hero, 100 * scores[hero.ordinal()] / fightsPerHero);
        }
        System.out.printf(Locale.ROOT, " | %.1fs, %d under 5s, %d ties, %d timeouts in %d duels%n",
                seconds / total, quick, ties, timeouts, total);
        if (!build.equals("max") && !build.equals("0")) {
            System.out.print("Higher rank side (score %, sample count):");
            for (Upgrade item : Upgrade.values()) {
                int i = item.ordinal();
                if (samples[i] > 0) System.out.printf(Locale.ROOT, " %s %.1f/%d", item, 100 * points[i] / samples[i], samples[i]);
            }
            System.out.println();
        }
    }

    public static void main(String[] args) {
        init();
        int pairs = args.length > 0 ? Integer.parseInt(args[0]) : 50;
        if (pairs < 1) throw new IllegalArgumentException("Expected at least one pair");
        long seed = args.length > 1 ? Long.parseLong(args[1]) : 7319;
        String[] builds = (args.length > 2 ? args[2] : "0,6,18,max").split(",");
        DuelSimulation sim = new DuelSimulation();
        for (String build : builds) sim.run(pairs, seed, build);
        for (Player[] row : sim.players) for (Player player : row) if (player != null) player.dispose();
        sim.map.dispose();
    }
}
