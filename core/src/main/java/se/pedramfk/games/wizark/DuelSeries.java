package se.pedramfk.games.wizark;

import com.badlogic.gdx.math.MathUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static se.pedramfk.games.wizark.Upgrade.*;

/** Only hero selections, scores and earned ranks survive a round of Mirror Duel. */
final class DuelSeries {
    private static final int CARDS = 4;

    final Hero[] heroes;
    private final List<Upgrade> playerPicks = new ArrayList<>(), cpuPicks = new ArrayList<>();
    final List<Upgrade> choices = new ArrayList<>(CARDS);
    Upgrade cpuPick;
    int wins, losses;

    DuelSeries(Hero player, Hero cpu) {
        heroes = new Hero[]{player, cpu};
    }

    int round() {
        return playerPicks.size() + 1;
    }

    RunState build(int index) {
        RunState run = index == 0 ? new RunState() : RunState.partner();
        run.duel = true;
        run.hero = heroes[index];
        for (Upgrade item : index == 0 ? playerPicks : cpuPicks) run.grantDuelUpgrade(item);
        run.healthPotions = run.manaPotions = 1 + run.effect(SATCHEL);
        return run;
    }

    static boolean heroSpecific(Hero hero, Upgrade item) {
        return item.availableTo(hero) && (item.shop == Shop.FOUNTAIN || item == REPULSE);
    }

    static boolean canPick(RunState run, Upgrade item) {
        if (item.isSkin() || item == PHOENIX || item == LEAP) return false;
        if (item == SUSTAIN && !run.has(CHANNEL)) return false;
        return item.availableTo(run.hero) && run.level(item) < item.maxLevel;
    }

    private static List<Upgrade> deal(RunState run, List<Upgrade> deck) {
        List<Upgrade> hand = new ArrayList<>(CARDS);
        for (Upgrade item : deck) {
            if (heroSpecific(run.hero, item) && canPick(run, item)) {
                hand.add(item);
                break;
            }
        }
        for (Upgrade item : deck) {
            if (canPick(run, item) && !hand.contains(item)) hand.add(item);
            if (hand.size() == CARDS) break;
        }
        return hand;
    }

    void finishRound(RunState player, RunState cpu) {
        if (player.health > 0) wins++;
        else if (cpu.health > 0) losses++;

        // A shared shuffle keeps identical builds on the same cards.
        List<Upgrade> deck = Arrays.asList(Upgrade.values());
        Collections.shuffle(deck, MathUtils.random);
        List<Upgrade> playerHand = deal(player, deck);
        List<Upgrade> cpuHand = deal(cpu, deck);
        if (playerHand.size() < CARDS || cpuHand.size() < CARDS) return;
        choices.addAll(playerHand);
        cpuPick = cpuHand.get(MathUtils.random(CARDS - 1));
    }

    boolean choose(int index) {
        if (index < 0 || index >= choices.size()) return false;
        playerPicks.add(choices.get(index));
        cpuPicks.add(cpuPick);
        choices.clear();
        cpuPick = null;
        return true;
    }
}
