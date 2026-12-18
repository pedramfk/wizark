WIZARD  /  EIGHT DIRECTIONS

Extract the entire ZIP, then open viewer.html in a browser to inspect clips
offline. Select any thumbnail to pause on a frame. Use the Effects checkbox
to see the wizard alone. The viewer repeats each clip for inspection.

USING THE SPRITES

All PNGs have transparent backgrounds. Use nearest-neighbor filtering and
96 × 96 px tiles. Set the margin and spacing to zero. The ground pivot is
(48, 61) measured from the top left of each tile, with Y increasing downward.
A standing character is about 45 pixels tall. The extra space lets the
wizard jump and cast spells without crossing a tile boundary.

For one fixed standing pose, take the first frame from the desired idle row.
Loop idle for breathing and blinking. Loop run for continuous movement.
Play each other action once, then return to idle or run. Move the character
in your engine. The run and dash stay anchored, and the jump includes its
vertical rise and landing. Use the ground pivot to place a separate shadow.

FILES

wizard.png         Full 1536 × 2688 sheet, 16 columns by 28 rows.
wizard.json        Frame rectangles, timing in milliseconds, pivot, events,
                   wand tip positions and animation ranges.
actions/           Seven 768 × 768 sheets, one per action.
strips/            56 separate 768 × 96 strips, one per action and facing.
layers/            Three transparent sheets aligned with the full atlas.
viewer.html        Offline animation and frame viewer.

Each action sheet has eight frames per row. Read frames left to right.
The row order from top to bottom is S, SE, E, NE, N, NW, W, SW.
South faces the viewer. North faces away.

FULL SHEET

Action               Rows (1–28)     Playback           Key frame (1–8)
Standing still       01–04           Loop               1 for a still pose
Run                  05–08           Loop               1 and 5 footfalls
Jump                 09–12           Play once          5 apex, 7 landing
Dash                 13–16           Play once          3–6 fast movement
Wand strike          17–20           Play once          5 contact
Beam                 21–24           Play once          4–7 emission
Ground stun          25–28           Play once          5 ground impact

For each four-row block, read the first eight columns as one clip and the
last eight as the next clip.

Block row            Columns 1–8     Columns 9–16
1                    S               SE
2                    E               NE
3                    N               NW
4                    W               SW

LAYERS AND GAME EVENTS

Draw fx-back.png, wizard-body.png and fx-front.png in that order. Together
they reproduce the full sheet. Use wizard-body.png on its own if your game
creates its own effects. The GIF adds a backdrop, labels and ground shadows
for readability. These are absent from the source PNGs.

JSON frame names use zero-based suffixes 00 through 07. The frameTags
ranges are zero-based and inclusive, in row-major order. All frame-local
coordinates use the same top-left origin. The normalized pivot also uses
the top-left origin. If your engine uses bottom-left pivots, use (0.5,
0.36458333). The wandTip and beamEnd values are tile-local pixel positions.
The visible shockwave is described by its center and two radii, rx and ry.

The beam has a finite length inside its frame. For a longer beam, draw your
own ray from wandTip using the character-only layer. The hit and stun_impact
markers are suggested moments to run your game's damage and stun logic.
