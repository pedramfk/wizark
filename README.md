# Wizark

Defend five parts of the grove through 30 waves. Clear each group of enemies to summon its boss, then use the break to explore and improve your spells. After Eclipse falls, you can continue into harder waves for as long as you like.

![](assets/tiles/bridge-over-stream.png)

## Play

Use JDK 17 or newer for Gradle. From the project root, run `./gradlew lwjgl3:run` on macOS or Linux, or `gradlew.bat lwjgl3:run` on Windows.

On the title screen, choose **New game** with Enter or A, **Tutorial** with T or Y, **Load game** with L or X, or **Two players** with 2 or the L shoulder button. Solo and co-op have separate local saves. Each records the start of a wave and progress during breaks. Starting wave 1 replaces the save for that mode. In the tutorial, press Enter or D-pad up anytime to begin wave 1.

### Solo hero

Click a portrait, press **Q**, or use **up/down** on the keyboard or D-pad. **New game** and **Tutorial** use your selection. Leaving practice starts wave 1 with the same hero. The game remembers your choice separately from multiplayer. **Load game** restores the hero shown beside the saved wave.

| Hero | Strike | Dash | Area spell | Aimed spell |
| --- | --- | --- | --- | --- |
| Wizard | Strike | Dash | Slam | Beam |
| Tempest | Arc | Surge | Nova | Storm |
| Pyre | Spark | Stoke | Forge | Blaze |
| Druid | Thorn | Sow | Bloom | Vine |
| Bastion | Ram | Dash | Tremor | Tower |

**Bastion** starts with 130 HP, takes 20% less damage and dashes at 70% speed. Tremor deals 65% of Slam's damage and slows enemies in the impact zone for two seconds.

- **Ram** — Aim and hold Strike to charge up to 170 pixels. Each opponent in your path takes damage once, gets pushed sideways and slows for 1.4 seconds. Release early to stop beside a target. Releasing, hitting a wall or reaching the distance limit triggers a blast that damages and stuns nearby opponents. Ram has a 1.6-second base cooldown and deals 14 damage on contact. Its blast deals 18 damage in the campaign or 14 in duels before upgrades.
- **Tower** — Hold the aimed spell and move the marker with the left stick or WASD, just like Storm. Player two can use I and the arrow keys. You stand still while placing. Release on clear ground to build for 42 MP. A red marker means the spot is blocked. Releasing there costs nothing.
- A tower starts with 55 HP and automatically shoots the nearest enemy in range. Melee enemies can turn to attack it, and it can intercept hostile shots. Each Bastion can keep two towers. Building a third replaces the oldest. Towers disappear when destroyed, when their builder falls or when the wave ends.

**Pyre** builds one heat for each Spark hit and each Stoke dash. The sparks above your hat track up to three heat. Aim Blaze to spend it all on a wider, stronger cone. Blaze works at zero heat too. Forge stuns nearby enemies and leaves a circle that burns twice, so try casting it before dashing away.

**Druid** plants a seed wherever Thorn hits and at the start of each Sow dash. Vine roots targets in a line and plants seeds beneath them. Roots last 1.2 seconds, halved against bosses and duel rivals. Cast Bloom to stun nearby enemies and burst all seeds, even at a distance. A seed hit heals you for 4 HP once per cast. You can keep three seeds for seven seconds each. Planting near an existing seed replaces it.

### Mirror Duel

Click **Mirror Duel**, press **V**, or press **B** on your controller. Click the portraits to change your hero and the CPU's hero independently, or use **Q / J** on the keyboard or **L / R** on a controller. You can both play the same hero. Choose the difficulty and press **Enter / A** to start.

Both fighters start each series with no upgrades. Bastion starts with 130 HP and the other heroes start with 120 HP. Each round restores full health and mana, resets cooldowns and gives each fighter one potion of each type. Each Satchel rank adds one of each starting potion and raises both carrying limits by one. The CPU opens with basic strikes and slows down after firing. On Easy and Normal, sidestepping makes its aim lag behind you. On Hard, it can anticipate movement.

**Arena pickups** appear in random reachable locations, starting 4–7 seconds into combat and then every 6–10 seconds when space is available. Red restores up to 30 HP and blue restores up to 60 MP. If the matching bar is full, the pickup goes into potion storage if there is room. Either fighter can collect them. Only one of each type can be on the ground at a time, and they expire after 18 seconds.

After each round, you and the CPU each pick one free upgrade from four random cards your own hero can use. All compatible ability upgrades except Phoenix and Vault (Leap) are available. Wizard needs Sunray before Sustain can appear. At least one card is hero-specific whenever possible. You can match the CPU's pick if it appears in your hand.

**Duel effects** apply equally to both fighters. Lifebloom, Bloodlust and Flow trigger on damaging hits. Lifebloom and Flow can trigger once every two seconds. Reaper boosts damage against a rival at 30% HP or less. Impact stuns once per dash, Quake boosts damage and briefly stuns, and Frost Beam and its variants slow the rival. Dodging or blocking prevents these effects.

**Duel balance** differs from the campaign shop values below. Each Power rank adds 2 damage and each Heart adds 18 HP. Prism and the hero's spell mastery grant 12% per rank to the affected hits. Flare adds 14% per rank to quick beams. These bonuses add together. When a single aimed spell hit exceeds 75% of the target's maximum HP, only a third of the excess counts. Quake adds 14 pixels of radius per rank. Pyre starts with one heat per Fuel rank. Aegis becomes ready 1.5 seconds into combat.

Click a card, press **1–4**, or select with the arrows, stick or D-pad and confirm with **Enter / A** to start the next round. The score and upgrades last for the series. When either fighter has fewer than four choices left, **Enter / A** starts a fresh series. Use **H / Minus** from the results or pause screen to leave and reset. Both campaign saves stay untouched.

### Difficulty

Choose a difficulty on the title screen or in **Two players** before starting a new campaign. Click a setting or use the left and right arrow keys or D-pad. Wizark remembers your choice for new games. Loading a checkpoint restores that run’s difficulty, shown beside the wave number and in the pause menu. Older saves use Normal.

| Difficulty | Enemy HP | Incoming enemy damage | Enemy movement speed |
| --- | ---: | ---: | ---: |
| Easy | 80% | 75% | 90% |
| Normal | 100% | 100% | 100% |
| Hard | 120% | 125% | 110% |

These percentages apply to regular enemies, summoned minions and bosses, including in co-op and endless waves. Damage scaling also applies to Ember Vault eruptions. Charge distances, attack warnings, barrel damage, tutorial practice and versus matches stay the same.

### Two players on one computer

Connect two Nintendo Switch Pro Controllers over USB. Open **Two players** and move either left stick to highlight its player. Each controller moves, aims and casts independently using the saved button layout. Either player can pause. Unplugging a controller pauses the match and keeps the other player's controller assigned.

| Two players menu | Keyboard | Switch |
| --- | --- | --- |
| Change hero | Q for P1, J for P2 | R shoulder on your controller |
| New co-op | Enter | A |
| Versus | V | Y |
| Load co-op | L | X |
| Back | Esc | B |

Choose any of the five heroes independently before starting co-op or versus. You can also click a portrait. Both players can choose the same hero. Loading co-op restores both heroes from the save. Older saves use Wizard.

| Wizard | Tempest | How Tempest plays |
| --- | --- | --- |
| Strike | Arc | A faster, slightly weaker bolt jumps to one nearby enemy in co-op. |
| Dash | Surge | Shock foes along your path once. The base cooldown is 2.4 seconds instead of 1.8. |
| Slam | Nova | Stun enemies and clear shots in a smaller circle ahead of you. Aim toward incoming fire. |
| Beam | Storm | Hold to move the targeting ring. Release to call down three lightning strikes at the marked spot, or up to six with Downpour. |

**Aiming Storm** — Hold **R** and move the ring with the **left stick**. Tilt gently for fine adjustments. Center the stick to keep the ring in place. Tempest stands still while aiming. Release **R** to spend mana and start the cooldown. On keyboard, hold **R** and use **WASD**, or hold **I** and use the arrows for player two.

All five heroes use the same controls and base mana costs. In solo and co-op, Tempest’s Storm benefits from Beam upgrades at the Bazaar and Spire. Sentinel offers Deluge for extra Storm damage in the Sunray slot. Hail adds a slow in the Frost Beam slot. Nova benefits from Slam upgrades.

**Co-op** covers all 30 waves and endless play. Both heroes earn gold and sigils, then spend them separately. Only the player who opens a shop can buy from it. Potions go to the player who picks them up. Spells pass through teammates, but exploding barrels can hurt both of you. Stand inside a fallen teammate's ring for 1.6 seconds to revive them. Clearing a wave revives them too. The run ends when both heroes fall.

**Versus** starts both heroes with 100 MP and the same potions. Bastion starts with 130 HP and the other heroes start with 120 HP. Slam clears incoming bolts, and you can jump or dash to evade a hit. After a knockout, press A or Enter for a rematch, or Minus or H for the title. Duels leave both campaign saves untouched.

The shared camera zooms out as you separate. P1 has a mint marker and P2 has a gold marker. With one controller, P1 uses WASD and the mouse and P2 uses the controller. With no controllers, P1 keeps WASD and the mouse and P2 uses the following keys. Press Esc to see both players' current controls.

| P2 on a shared keyboard | Action |
| --- | --- |
| Arrow keys | Move. Aim automatically follows the nearest opponent |
| J / K | Strike / dash |
| U / I / O | Slam / beam / jump |
| 8 / 9 | Health / mana potion |
| L / P | Trade / supplies |

### Keyboard and mouse

| Control | Action |
| --- | --- |
| Enter | Begin, leave a shop, end a break early, or continue after victory |
| H | Return to the title from pause or victory |
| WASD, arrows, or left click | Move |
| Hold Q or right mouse | Fire strikes toward the cursor, starting at 7 MP each. Bastion charges until you release or reach the limit |
| Shift | Dash in the direction you are moving. When stationary, dash toward the cursor |
| Space | Jump over attacks while airborne |
| E | Cast your area spell and clear nearby embers |
| R | Wizard fires Beam or holds for Sunray. Hold to aim Storm or Tower and release to cast. Pyre casts Blaze and Druid casts Vine |
| 1 / 2 | Drink a health or mana potion |
| F | Trade near a landmark or travel through an open Waygate |
| B | Open supplies anywhere or leave a shop. Click a card or press its number to buy |
| Esc | Pause and show controls, resume, or leave the shop |
| M | Toggle sound |
| V while paused | Toggle camera shake |

### Nintendo Switch Pro Controller

Connect the controller via USB or bluetooth before launch or while playing. Press **A** to start. The HUD follows the last input device used. If the active controller disconnects during combat, the game pauses.

Open **Button mapping** from the title or pause screen with **R** on the controller, **C** on the keyboard, or a click. Select an action and press the button, trigger, or stick click you want to use. The two actions swap if that button is already assigned. Changes save automatically across runs. Press **Y** or **Delete** in the mapping screen to restore defaults. Menus keep their standard controls.

| Default Switch control | Action |
| --- | --- |
| Left stick | Move at variable speed |
| Right stick | Aim independently. With the stick centered, aim follows movement or keeps the last direction while standing still |
| Hold ZR or Y | Fire bolts or charge with Bastion. Release to end Ram |
| ZL or X | Dash along your movement or, while stationary, in the aim direction |
| B | Jump |
| L / R | Area spell / aimed spell. For Storm or Tower, hold R and aim with the left stick, then release |
| D-pad left / right | Drink a health / mana potion |
| Minus | Open supplies, leave a shop, or return to the title from pause or victory |
| D-pad or left stick in shop | Select an upgrade |
| A | Start, trade at a nearby landmark, buy the highlighted upgrade, or continue after victory |
| B in shop | Leave the shop |
| D-pad up during a break | Start the next wave early |
| Plus | Pause, show controls, or resume |
| D-pad down outside the shop | Toggle sound |
| Y while paused | Toggle camera shake |

If the controller prompts do not appear, press Plus and check that the computer detects the controller. A charge-only cable cannot carry gamepad input.

## The campaign

| Stage | Boss | How to survive |
| --- | --- | --- |
| South Meadow | Briar King | Leave each thorn circle before the inner ring reaches the red boundary. |
| Owlwood | Storm Owl | Slip between the fast feathers and watch for a second, slower fan. |
| Sun Hollow | Sun Scorpion | Sidestep the charge and steer clear of lingering venom. |
| Frost Court | Frost Queen | The ice cross rotates between attacks. Save your dash in case the ice slows you. |
| Starfall Gate | The Warden | Jump the ember rings or clear nearby shots with Slam. Watch for eruptions underfoot. |

Waves 6–12 introduce Evil Wallchy's temporary walls, Swampy's reinforcements, Morlo's draining aura, Torro's arrow turrets, Bellmaw's shock waves, Hexfox's blinks and Astralis's falling stars. Later rematches combine attacks before the final fight with Eclipse. After wave 30, choose whether to continue after each victory. Take as long as you like between waves. Use the Waygate with F or A to travel between Starlight Grove and Ember Vault. Your build travels with you, and each map keeps its own treasure and barrels.

### Fighting bosses at range

When you pull away, watch for a red path with gold dots. The end ring marks where the boss will stop. The route locks in as soon as it appears, so step across it before the gold ring closes. A stun or root interrupts the move. Enraged bosses give less warning and recover sooner. Hexfox keeps its usual blink.

| Boss | How it closes the gap |
| --- | --- |
| Briar King | Pulls forward twice. Use the pause between pulls to dodge. |
| Storm Owl | Banks out to one side and swoops past you. |
| Sun Scorpion | Charges straight through your position. Step sideways. |
| Frost Queen | Skates in an S-curve and stops at casting distance. |
| The Warden | Leaps onto the marked spot. Move clear of the landing ring. |
| Evil Wallchy | Cuts a corner in two long strides. Watch for the turn. |
| Swampy | Hops three times, alternating sides. |
| Morlo | Accelerates into drain range. Save a dash for the red aura. |
| Torro | Zigzags twice before stopping to fire. |
| Bellmaw | Advances in three bursts with a pause between beats. |
| Astralis | Spirals inward and finishes on the far side. |
| Eclipse | Draws back, rushes through you and hooks around. |

Bosses enrage at half health. Beating one collects leftover coins and awards bonus gold. Before each new wave you recover 20 HP and all your mana, then get 35 seconds to explore at increased speed. Opening a shop pauses the timer or battle. The next wave brings you directly to its starting point.

## Upgrades

Power has six ranks. Heart, Focus and Haste each have four. Prices rise with each rank. You can also venture out to the landmarks during a wave.

A mint checkmark means you own every rank or outfit in a shop. In co-op, the minimap and distant signs show a check when everyone who can shop there has finished. The trade prompt and shop menu show individual progress.

| Landmark | Upgrades |
| --- | --- |
| Cottage | Three ranks each of Aegis, Lifebloom, Oakskin and Phoenix improve shield recharge, healing, armor and revival health. |
| Bazaar | Upgrade beam width and damage, add side bolts, strengthen every fourth strike or finish weakened enemies faster. Each has three ranks. |
| Either well | Bloodlust grants 15%, 30% or 50% speed for four seconds on kills. Echo, Flow and Windstep also have three ranks. |
| Fountain (Wizard) | Reach adds 60, 90 or 120 pixels of range and Flare adds 15%, 25% or 35% damage to quick beams. Quick Beam lets you move while casting them and cuts their cooldown by 20%, 35% or 50%. Sustain adds 0.4, 0.8 or 1.2 seconds to Sunray. |
| Fountain (Tempest) | Downpour extends Storm to 4, 5 or 6 strikes, 0.36 seconds apart. Thunder adds 10%, 20% or 30% damage per strike. Burn ignites enemies within 11, 21 or 31 pixels of Surge’s path. Surge’s direct hit radius stays at 11 pixels. Horizon adds 25, 40 or 55 pixels of casting range. |
| Spire | Satchel lets you carry 4, 5 or 6 of each potion. Conduit cuts the initial Beam cost to 36, 30 or 24 MP. Frost Beam slows enemies for two seconds, with half the slow against bosses. Afterglow grants 150, 250 or 350 ms of immunity after Dash or Surge. A gold ring shows when you’re protected. |
| Fountain (Pyre) | Fuel raises heat capacity to 4, 5 or 6. Wildfire extends Blaze by 30, 60 or 90 pixels. Coals gives Forge 3, 4 or 5 burns. Kindle adds 2, 4 or 6 Spark damage. |
| Fountain (Druid) | Pollen adds 12, 24 or 36 pixels to seed burst radius. Harvest adds 2, 4 or 6 HP to Bloom healing. Tangle extends Vine roots by 200, 400 or 600 ms. Barbs adds 2, 4 or 6 Thorn damage. |
| Fountain (Bastion) | Momentum adds 45, 90 or 135 pixels to Ram distance. Aftershock adds 8, 16 or 24 pixels to the finishing blast radius. Masonry adds 20, 40 or 60 tower HP. Artillery adds 3, 6 or 9 damage per shot. |
| Camp tent | Buy robes and staff skins independently. Re-equip owned items for free during the run. |
| Sentinel | Spend sigils on Sunray, Quake, Impact, Comet or Vault. Tempest gets Deluge and Repulse in the Sunray and Impact slots. You earn a sigil every five victories. Unspent sigils carry over. |

Tap Beam to fire a quick beam. Reach, Flare and Quick Beam work independently, even before you unlock Sunray at Sentinel. Once unlocked, holding Beam channels Sunray and roots you for up to 2.4 seconds, or 3.6 seconds with full Sustain. It costs 42 MP before Conduit to cast and another 35 MP per second while held. Release to stop.

Quake strengthens the initial area attack. Impact stuns enemies along Dash, Stoke or Sow. Pyre and Druid get Inferno and Bramble in place of Sunray to strengthen Blaze and Vine. Comet increases strike radius and mana cost. With Vault, jump and move from the high side of a bank toward clear lower ground. Water and obstacles block the landing.

Tempest’s **Burn** follows the target and deals damage every half-second. The first tick deals 3, 4 or 5 damage depending on rank. Each tick deals one less until the fire goes out. Another Surge from the same caster refreshes the burn. Existing Bind and Sleet ranks carry over to Burn.

Tempest’s **Repulse** gives each direct and chained Arc hit a 20%, 35% or 50% chance to push the target back an extra 12 pixels. Bosses and duel opponents move half as far. Roots and committed attack paths prevent the extra push. Existing Tempest saves keep their Impact ranks as Repulse.

## Tactics

- Chain four kills with less than four seconds between each to recover 15 MP and fire triple shots for five seconds.
- Pause between volleys to recover mana faster. Pick up blue potions during the fight. Each restores 60 MP. You start with room for three of each potion and can double that capacity at the Spire.
- At 30% health or less, your wizard and health bar pulse together. Heal with 1 or D-pad left.
- Watch the rams' charge lanes, dodge the moths' three-shot volleys, and lead blooms' venom pools away from escape routes.
- Shoot red-banded barrels from outside their blast radius. They can hurt both you and enemies.
- A fresh key and chest appear on the minimap at the start of each wave. Take the key to the chest during the fight or the following break for a random health, mana or gold reward.

## Development

Run `./gradlew core:test` for gameplay, catalog and save tests. To regenerate the original sound effects, run `python3 tools/generate_sounds.py`.

Run `./gradlew :lwjgl3:simulateDuels --args="100 80747 0,6,18,max"` to simulate all ten hero matchups without a game window. See the [duel balance experiment](docs/duel-balance.md) for results and limitations.

### Adding shops, upgrades and abilities

**Shops.** In [Shop.java](core/src/main/java/se/pedramfk/games/wizark/Shop.java), declare a title, Tiled object name, short minimap marker and hex color. For example, `SPIRE("Spire", "spire", "Sp", "fff4d8")` uses the default gold pricing. Use the longer constructor for a custom sign height, sigil purchases or an outfit preview. Place a tile object named `spire` on the map’s `Landmarks` layer. One definition can serve several buildings. The interaction point, sign, minimap and legend use that definition.

**Upgrades.** Add an entry to [Upgrade.java](core/src/main/java/se/pedramfk/games/wizark/Upgrade.java). This is the Spire’s Beam discount.

```java
CONDUIT(SPIRE, Icon.MANA, "Conduit", "Beam costs # MP", 100, 36, 30, 24),
```

- The first number is the initial price. The rest are the total effects at each rank. Change the values or append a rank here. Omit the effects for a one-time unlock.
- `#` displays the next total, `{gain}` displays the change from the previous rank, and `{beam}` displays the current Beam binding.
- Change the first argument to move an upgrade. Declaration order sets card order. Shops paginate after six cards, or ten at Camp. Keep robes and staffs in alternating pairs for the two Camp columns.
- For an ongoing effect, read `run.effect(Upgrade.CONDUIT)` where it applies. Unowned upgrades return zero, so Beam checks `run.has(Upgrade.CONDUIT)` before replacing its base cost. For an immediate change, override `purchased(run)` as Heart does. The new rank is already set.

**Abilities.** Add a controller action with a free default button in [Gamepad.java](core/src/main/java/se/pedramfk/games/wizark/Gamepad.java). Add a spell in [Ability.java](core/src/main/java/se/pedramfk/games/wizark/Ability.java) in hotbar order. Supply mana, cooldown in seconds, action, optional alternate action, both players’ keys, optional mastery, animation and tutorial step. Use `null` for unused optional fields and `-1` to skip tutorial progression. Implement `start` and delegate combat mechanics to [Fighter.java](core/src/main/java/se/pedramfk/games/wizark/Fighter.java). For a delayed hit, override `windup` and `release` like Slam. Override `repeats` for held fire. Add custom instructions in GroveHud if the spell needs a tutorial step.

**Saves.** Keep enum names stable when changing labels, moving cards or reordering spells. [Loadout.java](core/src/main/java/se/pedramfk/games/wizark/Loadout.java) saves ranks and cooldowns by name. Its legacy lists describe the original array positions and must stay in their historical order. New entries need no migration. [CatalogTest.java](core/src/test/java/se/pedramfk/games/wizark/CatalogTest.java) checks shop coverage, controls, rank values and save migration.

## Platforms

- `core`: Main module with the application logic shared by all platforms.
- `lwjgl3`: Primary desktop platform using LWJGL3; was called 'desktop' in older docs.

## Gradle

This project uses [Gradle](https://gradle.org/) to manage dependencies.
The Gradle wrapper was included, so you can run Gradle tasks using `gradlew.bat` or `./gradlew` commands.
Useful Gradle tasks and flags:

- `--continue`: when using this flag, errors will not stop the tasks from running.
- `--daemon`: thanks to this flag, Gradle daemon will be used to run chosen tasks.
- `--offline`: when using this flag, cached dependency archives will be used.
- `--refresh-dependencies`: this flag forces validation of all dependencies. Useful for snapshot versions.
- `build`: builds sources and archives of every project.
- `cleanEclipse`: removes Eclipse project data.
- `cleanIdea`: removes IntelliJ project data.
- `clean`: removes `build` folders, which store compiled classes and built archives.
- `eclipse`: generates Eclipse project data.
- `idea`: generates IntelliJ project data.
- `lwjgl3:jar`: builds application's runnable jar, which can be found at `lwjgl3/build/libs`.
- `lwjgl3:run`: starts the application.
- `test`: runs unit tests (if any).

Note that most tasks that are not specific to a single project can be run with `name:` prefix, where the `name` should be replaced with the ID of a specific project.
For example, `core:clean` removes `build` folder only from the `core` project.

## UPDATES
- More waves:
  - Add 25 more waves.
  - After these now 30 waves, the player can choose to stay and continue with another wave.
  - Add more fun bosses to play against.
    - Here are 4 Boss ideas, but come up with more:
      - Evil Wallchy: Creates temporary walls to box you in for a short period of time.
      - Swampy: Spawns enemies around you.
      - Morlo: Has lifesteal that steals HP and slows the player down when in range.
      - Torro: Puts up temporary turrets that shoots arrows at the player.
- Allow special upgrades of abilities via Sentinel landmark after each 5 waves:
  - Beaming:
    - Beam a continuous lazer.
    - Recharges after a while.
    - Have to stand still.
    - Can control direction.
  - Slam:
    - Larger impact radius.
    - More damage.
    - Stunning enemies in impact radius for a short period of time.
  - Dash:
    - Dashing towards an enemy will stun them for a short period of time.
  - Strike:
    - Increase strike radius.
  - Jump:
    - Jump down from a bank tile layer.
    - Cannot jump into water.
    - Cannot jump over obstacles (such as walls).
- Shop at camp tent landmark to buy skins:
  - Clothes
  - Weapon skins
- Exploding barrels:
  - Barrels can explode when player attacks them.
  - Explosions will have a smaller impact zone.
  - Everyone within impact zone will take some damage.
- Random spawn of key and chest
  - Spawn key and chest randomly at the start of each wave.
  - Random amount of mana, hp, or gold.
- Save progress:
  - Save player progress between game sessions.
  - Enable loading previously saved game or starting a new.
- Tutorial round:
  - Have an optional tutorial round when starting a new game.
  - Go through controls.
  - Use enemies for target practice.
  - Player can leave tutorial round whenever they want and go to level 1.
  - Use the tilemap for the tutorial: assets/tiles/maps/tutorial-1.tmx
- Balance game:
  - Strike:
    - Strike should cost a little mana, just enough to not spam.
  - Dash:
    - Dash should cost some mana.
  - Spawn more mana potions instead so player will have to dynamically make decisions on whether to continue to fight or run for mana.
  - Make it still fun to play.
- Beam upgrade:
  - When attacking with the beam upgrade (holding the button), the change of aiming direction should be slower.
  - Play some appropriate thick metallic sound when using this attack.
  - When only pressing it once, the regular beam attack should go off with its current sound.
- Ability upgrades:
  - When buyinng ability upgrades, make sure each have an approriate number of level upgrades, like it is now with Sentinel.
  - For example: Bloodlust can start at 15 %, then 30 %, and finally 50 %.
- Everythimg should cost more (power ups, mana, skins, etc. ...), the game does not feel balanced at all.
- The strike attack is maxed out early on and does not drain the mana at all.
- Enable support for playing with another person:
  - Play against each other.
  - Play together against enemies.
  - Both players must be visible on camera.
  - Support for connecting and using 2 Nintendo Switch controllers.
- Enable support for playing with another person:
  - Should only be sufficient to have the executable JAR file.
  - Play against each other on localhost.
  - Play together against enemies on localhost.

## TODO
- Make compatible with multiple controllers (ps 5, switch)
- Main story + side missions + multiplayer (select pöayee)
- Swamps that slows you down and cancels dash
