# How to make a theme

A theme is a folder with one text file, `theme.json`, and any pictures and icons it wants to change. No code, no restart.

1. In the game's folder, open `config/chunkatlas/` and make the folder `themes/mine/` in it.
2. Put this in `themes/mine/theme.json`:

<!-- example: written by tools/ThemeKeys.java -->
```json
{
  "name": "My theme",
  "parent": "simple",
  "colours": { "accent": "#FFB13D" },
  "numbers": { "margin": 6 },
  "pieces": {
    "menu": { "texture": "menu.png", "size": [16, 16], "cut": [3, 3, 3, 3], "tile": true }
  }
}
```
<!-- end of example -->

3. In the game, open the map, Settings, General, and choose "My theme" in the row "Theme".
4. Change something and save the file. With the map or the settings open, the game shows it within two seconds.

You only write what differs. Everything else comes from the theme named in `parent` (`vanilla`, `bedrock`, `modern`, `floating`, `paper`, or another of yours; `base` is the game's plain values, with nothing in it). `floating` is the theme of a player who has chosen none; it builds on `vanilla` for its panels and buttons.

**Change a colour.** `"#FFB13D"`, or `"#80FFB13D"` with two digits more in front for how solid it is (`00` clear, `FF` solid).

**Change a picture.** A piece is a box, a button, a frame. Give it a `.png` in your folder, the picture's `size`, and the `cut`: how many pixels on the left, top, right and bottom are its corners and edges. The corners stay as they are; the rest stretches, or repeats with `"tile": true`. Or use one of the game's own pictures, so it follows the player's resource pack: `"menu": { "sprite": "minecraft:popup/background" }`. With a `texture` of yours beside it, yours is used where the game has no such picture. Without a picture a piece is a `fill` with an `edge`. Also there: `text` (the colour of the words on it), `shadow` (of the words), `pad` (space at the sides), `grow` (how far the picture reaches outside the box: left, top, right, bottom), and `"like": "menu"` to start with what you wrote for another piece.

**Change an icon.** Put a picture of 16 by 16 pixels (or 32, 48 …) in `icons/` in your theme's folder, named like the one it replaces: `icons/copy.png`. The names: box, brush, cave, chunks, close, copy, delete, dimension, find, generate, hand, layers, more, paste, protect, region, seed, select, settings, shrink, undo, waypoint, zoom_in, zoom_out. If yours have colours of their own, add `"icons-tinted": 0` to `numbers`; the theme then puts no line or shadow round them.

**Icon sets and minimap frames** go with any theme, so they have folders of their own beside `themes/`:

- `icons/<name>/icons.json` with the pictures beside it. A theme uses the set with `"icons": "<name>"`, and the player can choose any set in Settings, General. With `"numbers": { "icons-tinted": 0 }` the icons keep their own colours. The mod's own: `coloured` and `white`.
- `frames/<name>/frame.json` with the pieces `minimap-frame-round`, `minimap-frame-square` and `info-box`, the number `minimap-frame-width` and the two compass colours. A theme uses it with `"minimap-frame": "<name>"`, and the player can choose any frame in Settings, Minimap. The mod's own: `none`, `line`, `soft`, `block`, `paper`, `vanilla`. `"block": "minecraft:oak_planks"` in place of a picture makes a piece of the side of that block, `"block": "player"` of the block picked in Settings. `minimap-overlay` is a picture over the map's edge, of any shape.

Both may name a `parent` too and leave out what doesn't differ.

**Edges of the world map** are folders beside `themes/` too: `edges/<name>/edge.json`, see [Map edges](#map-edges).

**If something is wrong** in a file, the game's log says which file, which word and why, and the value from below is used. A file that can't be read at all leaves the look as it was.

**In a resource pack**, the same folders go in `assets/<your name>/chunkatlas/`. A pack comes before the config folder, and that before the mod.

## Map edges

What the world map shows where explored land ends. Make the folder `edges/fog/` in `config/chunkatlas/`, put a picture `fog.png` of 16 by 16 pixels in it, and this as `edge.json`:

```json
{
  "name": "My fog",
  "beyond": "fog.png",
  "width": 32
}
```

It is in Settings, Map, "Map edge" a moment later. Change the picture or the file and the map shows it within two seconds. One pixel of a picture is one block of the world, and pictures repeat, so make the left side fit the right and the top the bottom. They may be up to 256 by 256 pixels.

Only `beyond` is needed. What you leave out has a normal value:

- `name`: what the settings call it. Without it, the folder's name.
- `beyond`: what is where nobody has been, a colour like `"#B9C7D6"` or a picture. Without it nothing is drawn there.
- `width` (24; 0 to 160): how many blocks of the land the whole edge takes.
- `bands`: a list, from the outside in, at most 6. Each has a `colour`, a `picture` or both, and can have a `width` in blocks (those without share what is left), a `strength` (1; 0 to 1) and `land`: `"cover"` lies over the land, `"tint"` colours it, `"grey"` makes it grey, or with a `colour` that one from dark to light, and `"pale"` lightens it towards the colour. Without `bands`, what is beyond gets thinner in three steps; `[]` is none.
- `fray`: a grey picture that makes the borders uneven: where it is dark, land goes first. Without it, the mod's own; `"none"` for straight borders. `fray-width` (a third of the width): how many blocks further the darkest goes.
- `line`: a line along the last chunks, a colour or `{ "colour": "#000000", "width": 2 }`, or a list of two from the land out.
- `shadow`: what is beyond throws one on the land: `{ "x": 12, "z": 20, "colour": "#000000", "strength": 0.3 }`, in blocks east and south. A list of two can have a side too: the first is drawn over the second.
- `pixel` (1; 2, 4, 8 or 16): how many blocks one pixel is.
- `above` (false): whether it floats over the land as clouds do, or lies on it.
- `moves`: blocks a second east and south, `[0.5, 0]`.
- `night` (false): whether it gets dark with the land. `air` (false): whether it has the colour of the air in the Nether and the like. `rain`: a colour it's multiplied by while it rains.
- `small-holes` (false): whether unknown places of fewer than 16 chunks inside explored land have the edge too.
- `parent`: another edge, from which comes whatever isn't said here: `"parent": "clouds"`. The mod's own: `mist`, `clouds`, `big-clouds`, `faded`, `paper`, `dark`, `outline`, `plain`.
- `normal` (false): whether it's the one of map styles that name none. A map style names one with `"edge": "fog"`.

An edge with something wrong in it isn't offered; the game's log says in one line what it is. The player's "Edge colour" goes over the colours of `beyond` and the bands.

## Colours and numbers

With the normal value, and for numbers how far they go.

<!-- keys: written by tools/ThemeKeys.java -->
**Colours: the panels' glass and the lines on it**

- `panel` #99000000, `panel-edge` #66000000, `chip` #8C000000, `menu` #D1000000, `menu-edge` #80000000: The ground and edge of panels, small labels, and menus, where no picture is given.
- `tint` #24FFFFFF, `hot` #29FFFFFF, `rule` #2EFFFFFF: What lies under something to click, the same under the mouse, and the lines between parts.
- `accent` #FF8FB8FF: The line under a chosen tile, a chosen word and a filled slider.
- `deselect` #FFFF6B6B: Red words: taken away, not possible.
- `warning` #FFFFD84A: Warnings.
- `danger` #FFFF7A7A, `danger-hot` #FFFF9A9A: What deletes, and the same under the mouse.
- `go` #FF7EE07E: What adds or places.

**Colours: text**

- `text` #FFFFFFFF, `label` #FFA8A8A8, `note` #FF8A8A8A, `soft` #FFB8B8B8: The words; lesser words; notes; and words a little quieter than the main ones.
- `off` #FF858585: Unavailable controls.
- `quiet` #FFB0B0B0, `dim` #FF707070, `green` #FF4CC38A: Quieter marks, quieter words still, and what went well.

**Colours: icons**

- `icon` #FFE2E2E2, `icon-off` #66FFFFFF, `shadow` #73000000: Icons, those that can't be used, and the shadow under icons in panels.

**Colours: lines, backdrops and rows**

- `scrim` #66000000, `wash` #40000000, `dimmer` #B8000000, `band` #D0000000: What lies over the map or the world behind a question, on a panel, over everything, and behind a line across the screen.
- `item-off` #99000000, `item-rest` #1E000000, `item-veil` #90000000: What dims an item icon on the bar when it can't be used, and when the mouse isn't on it.
- `outline` #66FFFFFF, `edge-soft` #B0FFFFFF: The outline of a control at rest, and a softer one.
- `lift` #40FFFFFF: Lighter ground: a chosen suggestion, an empty bar.
- `fade` #C0000000: The dark that fades a scrolled list's edges.
- `tag` #99000000, `tag-world` #90000000: What a name floats on over the map, and over the world.
- `world-border` #FF20A0FF: A world border on the maps: the blue of the game's wall.
- `hover-edge` #C0FFFFFF: The line round what is under the mouse.
- `faint` #1AFFFFFF, `ghost` #10FFFFFF, `row` #14FFFFFF, `line` #30FFFFFF, `split` #FF262A30: The line and the ground of what can't be used, a row's ground, lines between rows, and the line down the middle of a screen.
- `track` #20FFFFFF, `knob` #80FFFFFF: A bar beside something that scrolls, and its mark.
- `box-edge` #FFA0A0A0, `box-off` #FF555555, `box-ground` #FF1E1E1E: A check box's line, the same when it can't be used, and its ground.
- `field` #FF000000, `field-edge` #FF6A6A6A: A box to type in, and its line.
- `row-lit` #12FFFFFF: A row of settings under the mouse.
- `danger-lit` #FFFFB0B0: A row's red word under the mouse.
- `arrow` #FFB8B8B8: The small arrow of a drop-down.
- `key-edge` #50FFFFFF, `key-lip` #40000000: The edge of a key's cap and the darker line at its foot.
- `veil` #55000000, `cover` #AA000000: What lies over the settings while a small card asks something, and over the preview of a minimap that is off.
- `swatch-off` #80000000: How solid a colour's swatch is when it can't be used.
- `gold` #FFF2C14E: Protected chunks, in messages.

**Colours: what floats on the map**

- `icon-outline` #00000000, `icon-shadow` #73000000: A line round each icon that the theme tints (icons with colours of their own get none); clear for none.
- `text-outline` #00000000: A line one pixel wide round the words that float on the map; clear for none.
- `map-rule` #00000000: The line between groups on the map's bars.
- `scale-bar` #FFFFFFFF, `scale-bar-edge` #80000000: The scale bar, and the dark round it.
- `height-line` #B3FFFFFF, `height-edge` #66000000, `height-sea` #99FFFFFF, `height-knob` #FF8FB8FF, `height-knob-edge` #FF000000: Cave view's height slider: its line, the dark round it, sea level, and the knob.
- `tag-text` #FFFFFFFF: The words of a name on the map, over "tag".

**Colours: the minimap**

- `minimap-blank` #FF14161B, `minimap-cave-blank` #FF101010: What the minimap shows where nothing was seen.
- `minimap-centre` #70FFFFFF, `compass-north` #FFFFFFFF, `compass` #FFC8C8C8: The lines through its middle, and the letters N, and E S W.
- `compass-bar` #8C000000, `compass-mark` #FF8D8F94, `compass-between` #FFB9BCC2: The bar over the minimap: its ground, its marks and the directions between.

**Numbers**

- `tile` 20 (16 to 32), `icon-size` 16 (8 to 32): A button with an icon in a panel, and the icon.
- `chip-height` 12 (8 to 24): A small label.
- `inset` 3 (0 to 12): A panel's edge plus its padding.
- `gap` 1 (0 to 8), `margin` 4 (0 to 16): The space between buttons in a panel, and between the bars and the edge of the screen.
- `text-shadow` 1 (0 to 1): Whether text has a shadow (1) where a piece doesn't say.
- `map-icon-size` 16 (16 to 32): The icons on the map. A size that isn't sharp at the player's GUI scale, or doesn't fit the window, falls back to 16.
- `map-icon-room` 4 (0 to 16), `map-icon-gap` 1 (0 to 8), `map-bar-pad` 0 (0 to 12), `map-box-pad` 0 (0 to 12): The space round an icon on the map (both sides together), between two, and round a bar of them and a bar with words.
- `map-tab-pad` 0 (0 to 24), `map-tab-gap` 0 (0 to 8), `map-tabs-pad` 0 (0 to 12), `map-tab-height` 14 (10 to 32): The Map and Edit words: the space beside each word inside its box (0 draws them without boxes), between the boxes, round them, and their height.
- `side-tab-gap` 0 (0 to 4), `scroll-width` 2 (2 to 6): The space under each tab of the settings.
- `slider-height` 2 (1 to 22), `slider-knob-width` 0 (0 to 20), `slider-knob-height` 10 (4 to 22): A slider's line, and its knob (0: each slider's own width).
- `row-check-width` 8 (8 to 120), `row-check-height` 8 (8 to 22): The box at the end of a row of settings.
- `segment-height` 16 (14 to 24): The words of a choice side by side.
- `menu-row-height` 14 (12 to 24), `menu-heading-height` 12 (10 to 24), `menu-rule-height` 5 (3 to 12): A menu's rows, its headings and the space of its lines.
- `button-height` 20 (16 to 22), `row-button-height` 18 (14 to 18), `control-height` 16 (14 to 18), `small-button-height` 14 (12 to 16), `step-button-size` 15 (12 to 16), `tiny-button-size` 12 (10 to 14): Buttons: at the foot of a screen, in a row of settings, small boxes and drop-downs, smaller ones in lists, the − and + beside a number, and the smallest.
- `header-height` 26 (20 to 40), `footer-height` 28 (24 to 40), `plain-button-height` 20 (16 to 24), `info-height` 14 (10 to 24): The band at the top of a screen and at its foot, the buttons of the plain screens, and the line that says what is under the mouse.
- `panel-edge-width` 1 (0 to 8), `panel-line-height` 1 (1 to 4): How wide a panel's edge is, which its lines leave free, and how high the lines over and under its content are.
- `title-centred` 0 (0 to 1), `title-cross` 0 (0 to 1): Whether a panel's title is in the middle (1) or at the left, and whether the settings have a cross at its right end that closes them.
- `setting-row-height` 0 (0 to 28), `setting-control-width` 0 (0 to 120), `setting-control-height` 0 (0 to 22), `drop-arrow` 1 (0 to 1), `slider-value-inside` 0 (0 to 1), `row-check-words` 0 (0 to 1): The settings: the least height of a row (0: each kind its own), the least width and height of what is at its end, whether a drop-down has an arrow (1) or its words in the middle, whether a slider's value is written on it, and whether On and Off are written on a button in place of a box.
- `map-tab-line-width` 0 (0 to 40), `map-tab-line-up` 4 (1 to 12): The line under the chosen one of the words Map and Edit: its width (0: the word's), and how far up from the bottom of its box it is.
- `minimap-frame-width` 2 (0 to 8): How wide the minimap's frame is.
- `minimap-fade-square` 0 (0 to 24), `minimap-fade-square-steps` 5 (1 to 24), `minimap-fade-round` 0 (0 to 24), `minimap-fade-round-steps` 6 (1 to 24): Over how many pixels the edge of a square and of a round map fades out, and in how many steps.
- `minimap-block-dark` 25 (0 to 90): How much darker than the block a frame made of a block is, in percent; more when its words couldn't be read.
- `icons-tinted` 1 (0 to 1): Whether icons are tinted by the theme's colours (1) or drawn in their own (0).
<!-- end of keys -->

## Pieces

<!-- pieces: written by tools/ThemeKeys.java -->
- `panel`
- `bar`, `menu`, `chip`: The bar of controls on the map.
- `info-box`, `card`: Where the player and the map's names are told: coordinates, the minimap's line of words.
- `sheet`, `card-solid`: What lies on a panel that asks or shows one thing, on the panels of rules, and on a small card over other words. A picture takes the panel's place.
- `page`: Under the words of a screen that has no panel of its own: saved selections, go to coordinates.
- `panel-body`, `panel-head`, `panel-foot`, `head-line`, `foot-line`: Parts of a panel that has a title over a line and buttons under one: between the lines, over the first and under the second, and the lines.
- `row-line`, `behind-settings`, `backdrop`, `tooltip`, `button`, `button-hover`, `button-off`: The line under each row of the settings, and what lies over the map behind them.
- `button-main`, `button-main-hover`, `button-danger`, `button-danger-hover`: The main action's button.
- `button-go`, `button-go-hover`: A button that adds or places something.
- `control`, `control-hover`, `control-off`: A box that drops a list down, and the small buttons beside a value.
- `widget`, `widget-hover`, `widget-off`: The buttons of the plain screens (saved selections, going to a place, typing a number).
- `check`, `check-on`, `check-off`, `check-on-off`: A check box (8 by 8): unticked, ticked, and the same unusable.
- `row-check`, `row-check-on`, `row-check-off`, `row-check-on-off`: The box at the end of a row of settings (its size is in the theme's numbers), in the same four states.
- `switch`: What a switch's segments lie in.
- `segment`, `segment-idle`, `segment-hover`: A switch's segment, chosen and under the mouse.
- `segment-off`, `underline-off`: The chosen segment of a switch that can't be used, and its line.
- `tab`, `tab-idle`, `tab-off`: A tab of words, chosen, under the mouse and unusable; the fill of the chosen one is its line.
- `side-tab`, `side-tab-hover`, `side-tab-chosen`, `side-tab-line`, `side-tab-off`: A tab of the settings: at rest, under the mouse, chosen with the line at its left, and with nothing found in it.
- `map-bar`, `map-box`, `map-cells`: What the map's own controls lie on (nothing in "floating"): a bar of icons, a bar with words in it, the icons inside such a bar.
- `map-cell-chosen`: An icon of those, chosen and under the mouse.
- `map-cell`, `map-cell-off`, `map-cell-hover`: One icon at rest, and one that can't be used.
- `map-tabs`, `map-tab`, `map-tab-hover`, `map-tab-chosen`: What the Map and Edit words lie on, and each word's box. The words' colours are those of the tabs.
- `map-tab-line`, `map-tab-off`: The line under the chosen word in its box.
- `map-text`: What words floating on the map lie on.
- `tile-chosen`, `tile-hover`: An icon tile on the bar, chosen and under the mouse.
- `underline`: The line under a chosen tile or word.
- `row-hover`, `row`: A menu row and a row of a list, under the mouse.
- `row-ask`: A row that asks something of the player.
- `field`: The box a value is typed in.
- `edit-box`, `edit-box-focus`: A box text is typed in, as drawn by the game: at rest and being typed in.
- `key-cap`, `slider-track`, `slider-track-off`, `slider-fill`, `slider-fill-hover`, `slider-knob`, `scroll-track`, `scroll-knob`, `scroll-knob-hover`: A key on the Keybinds tab.
- `minimap-frame-round`, `minimap-frame-square`: The minimap's frame, and the glass of its lines of words.
- `minimap-overlay`: A picture laid over the map's edge, of any shape.
- `button-pressed`, `button-main-pressed`, `button-danger-pressed`, `button-go-pressed`, `control-pressed`, `widget-pressed`, `map-cell-pressed`: While the mouse button is held on them: as pointed at, unless a theme says otherwise.
- `drop`, `drop-hover`, `drop-off`: The field of a drop-down: a control, unless a theme says otherwise.
<!-- end of pieces -->
