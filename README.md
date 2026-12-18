# Wizark

Defend five parts of the grove. Clear each wave of enemies to summon its boss, then use the break to explore and improve your spells. Each attempt starts with a fresh wizard.

![](assets/tiles/bridge-over-stream.png)

## Play

Use JDK 17 or newer for Gradle. From the project root, run `./gradlew lwjgl3:run` on macOS or Linux, or `gradlew.bat lwjgl3:run` on Windows.

| Control | Action |
| --- | --- |
| Enter | Begin, leave a shop, end a break early, or replay |
| WASD, arrows, or left click | Move |
| Hold Q or right mouse | Fire free bolts toward the cursor while moving |
| Shift | Dash in the direction you are moving. When stationary, dash toward the cursor |
| Space | Jump over attacks while airborne |
| E | Stun enemies and clear nearby embers |
| R | Fire a piercing beam through a line of enemies |
| 1 / 2 | Drink a health or mana potion |
| F | Trade near the cottage, bazaar, or either well |
| B | Open supplies anywhere or leave a shop. Click an upgrade or use 1–4 to buy |
| Esc | Pause and show controls, resume, or leave the shop |
| M | Toggle sound |

### Nintendo Switch Pro Controller over USB

Connect the controller with a USB data cable before launch or while playing. Press **A** to start. The HUD follows the last input device used. If the active controller disconnects during combat, the game pauses.

| Switch control | Action |
| --- | --- |
| Left stick | Move at variable speed |
| Right stick | Aim independently. With the stick centered, aim follows movement or keeps the last direction while standing still |
| Hold ZR or Y | Fire bolts |
| ZL or X | Dash along your movement or, while stationary, in the aim direction |
| B | Jump |
| L / R | Slam / piercing beam |
| D-pad left / right | Drink a health / mana potion |
| Minus | Open supplies anywhere or leave a shop |
| D-pad or left stick in shop | Select an upgrade |
| A | Start, trade at a nearby landmark, buy the highlighted upgrade, or replay |
| B in shop | Leave the shop |
| D-pad up during a break | Start the next wave early |
| Plus | Pause, show controls, or resume |
| D-pad down outside the shop | Toggle sound |

If the controller prompts do not appear, press Plus and check that the computer detects the controller. A charge-only cable cannot carry gamepad input.

## Five stages

| Stage | Boss | How to survive |
| --- | --- | --- |
| South Meadow | Briar King | Leave each thorn circle before the inner ring reaches the red boundary. |
| Owlwood | Storm Owl | Slip between the fast feathers and watch for a second, slower fan. |
| Sun Hollow | Sun Scorpion | Sidestep the charge and steer clear of lingering venom. |
| Frost Court | Frost Queen | The ice cross rotates between attacks. Save your dash in case the ice slows you. |
| Starfall Gate | The Warden | Jump the ember rings or clear nearby shots with Slam. Watch for eruptions underfoot. |

Bosses enrage at half health. Beating one collects the remaining drops and awards bonus gold. Before each new stage you recover 20 HP and all your mana, then get 35 seconds to explore at increased speed. Follow your mint marker to the gold shops on the map. Opening a shop pauses the timer or the battle. The next wave brings you directly to its starting point.

## Upgrades

Supplies offer four levels each of Power, Heart, Focus, and Haste. Each landmark sells four unique upgrades that last for the rest of the run. You can also venture out to the shops during a wave.

| Landmark | Upgrades |
| --- | --- |
| Cottage | Aegis blocks one hit every 14 seconds. Lifebloom heals on kills. Oakskin reduces incoming damage. Phoenix revives you once per stage. |
| Bazaar | Prism doubles beam width and boosts its damage by 75%. Fork adds two bolts. Deadeye doubles every fourth volley. Reaper finishes weakened enemies faster. |
| Either well | Bloodlust boosts speed on kills. Echo repeats Slam where it landed. Flow shortens cooldowns on kills. Windstep makes dashing free and halves its cooldown. |

## Tactics

- Chain four kills with less than four seconds between each to refill mana and fire triple shots for five seconds.
- At 30% health or less, your wizard and health bar pulse together. Heal with 1 or D-pad left.
- Watch the rams' charge lanes, dodge the moths' three-shot volleys, and lead blooms' venom pools away from escape routes.
- Walk near loot to pull it in. Clearing a wave collects leftover drops. Look for a key and a treasure chest across the eastern bridge.

## Development

Run `./gradlew core:test` for combat and pathfinding tests. To regenerate the original sound effects, run `python3 tools/generate_sounds.py`.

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
