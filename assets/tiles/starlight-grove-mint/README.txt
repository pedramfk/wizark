STARLIGHT GROVE
An overhead adventure tileset for the eight-direction wizard

QUICK START

1. Extract the entire ZIP into one folder.
2. Open map-maker.html in a desktop browser. Choose Forest village or Ember
   vault. Change the seed or press Shuffle map to generate a variation.
3. Save a PNG for a flat background, a TMX for Tiled, or a JSON map for code.
   Keep every exported TMX in the same folder as both TSX files and PNG sheets.

The generator runs offline. Each layout is 38 × 26 tiles, or 1216 × 832 px.
Seed 42 recreates the two included examples. Seeds change routes, terrain,
room dimensions and dressing within the two layouts. The wizard is only a
scale reference in the preview. Exports keep the spawn marker in the data
and omit the character from the map art. Markers in Tiled are on the hidden
Gameplay markers layer. Turn on Collision in the generator to inspect the
provided blocking rectangles and markers.

IMPORTING THE ART

Use nearest-neighbor sampling, zero spacing and zero margins. All coordinates
are in pixels from the top left. Use the same pixel scale as the matching
wizard sheet. Its 96 × 96 frame includes space for spells. Set the wizard's
foot pivot to (48, 61), with the character about 45 pixels tall.

terrain.png           768 × 640     24 columns, 20 rows of 32 × 32 tiles
landmarks.png         768 × 384      6 columns, 3 rows of 128 × 128 sprites
starlight-grove.png   768 × 1024    Both sheets stacked for a single texture

When slicing the combined sheet, the first 640 pixels use 32 × 32 cells.
Start the 128 × 128 grid at (0, 640). Each landmark uses four by four ground
cells. Place its bottom center at the object's map coordinates. For the
easiest import, use the split sheets above or load a supplied TMX in Tiled.

ART INDEX

The 480 terrain-sheet slots include connecting alternatives and animation
frames. The 18 large objects have their own sheet and collision shapes.

Terrain sheet rows, counted from 1
 01–02   48 floor variants. Meadow, woodland, dirt, sand, water, deep water,
         cobbles, basalt, lava, snow, ice and timber.
 03–04   Dirt trails
 05–06   Water with shorelines
 07–08   Cobblestone paving
 09–10   Grassy cliffs
 11–12   Lava with rock edges
 13–14   Dark woodland ground
 15–16   Wooden fences, masonry walls and hedges
 17      Bridges, stairs, dungeon walls, doors, pit, plate, grate and warp
 18–19   Props, chests, pickups, hazards, plants, shadow and checkpoint
 20      Ripples, bubbles, waterfall, splash, wisps and torch. Four frames each.

Landmark sheet rows
 01      Oak, fir, flowering tree, dead tree, waygate, grotto
 02      Sentinel, well, cottage, spire, bazaar, fountain
 03      Runestone, crystal, rocks, giant mushroom, tent, column

MAP LOGIC

Lay down a full ground layer first. Terrain borders have transparent cutouts
that reveal the floor below. Each terrain family has 47 neighbor patterns
plus one alternative interior. Mix in matching floor variants for big areas.
For a bridge, remove the underlying solid water or lava tile in the crossing
and place the bridge there. Bridges cover a full cell.

tiles.json contains local IDs, names, source rectangles for the separate
textures, combined rectangles for the stacked texture, animation times in
milliseconds, placement modes, and suggested bounds. It also has lookup
arrays for all six terrain overlays and the three barrier types.

For each neighboring tile of the same terrain, add the corresponding bit
value to obtain a mask. N = 1, E = 2, S = 4, W = 8, NE = 16, SE = 32,
SW = 64, NW = 128. Read lookup.water[mask] for the zero-based local tile ID.
The lookup already ignores diagonal neighbors unless both touching sides
connect. Use only the four cardinal bits for fence, wall and hedge.

Example for a water bend connected to north and east, with land to the
northeast, use mask 3. If the northeast cell is also water, use 19.

Tiled uses global IDs. Empty cells use 0. Ground IDs are local ID + 1 and
landmarks are local ID + 481. The included TSX files define the tiles,
terrain and barrier sets, animations and suggested collision rectangles.
The generator's JSON is a simple game-specific format. Its layers use the
same global IDs in row-major order. Draw layers in order, then sort scenery
and moving characters by their bottom Y coordinate.

The world.js module exposes generate(bank, seed, theme), tmx(map),
collisionBoxes(map, bank) and routes(map, bank). Theme values are 'grove'
and 'crypt'. The bank is parsed tiles.json. No external packages are needed.

Example in Node.js, run from the extracted folder

  const fs = require('node:fs')
  const bank = require('./tiles.json')
  const Grove = require('./world.js')
  const map = Grove.generate(bank, 734, 'grove')
  fs.writeFileSync('new-map.tmx', Grove.tmx(map))
  console.log(Grove.routes(map, bank))

render.js provides the canvas drawing function used by the local generator.
The two example PNGs contain the map art only.

COLLISION AND GAMEPLAY

Bounds are [x, y, width, height] in the source tile. collisionBoxes returns
world rectangles with the object name appended. The default route check uses
a 12 × 8 px foot box on a four-pixel sampling grid. It treats water, cliffs,
lava, solid props and hazards as obstacles. Adjust those rules for your
game's swimming, jumping or damage systems. A negative route length indicates
an unreachable marker. Trees block around their roots. Portals have a
central opening. Pickups, traps, healing, teleportation and door behavior
are left to your game logic.

PASTEL EDITION

The palette folder contains a PNG color grid with one pixel per swatch,
a GPL palette and grouped sRGB hex values in JSON. The color study prompt
is in art-direction.txt.
