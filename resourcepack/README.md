# McParty dice resource pack

Provides custom item models:

- `mcparty:dice_1` … `mcparty:dice_6`
- Dice skins for placement and shop dice (`DiceSkin`): `dice_bronze_1..3`, `dice_silver_2..5`,
  `dice_gold_4..6`, and the Chaos Die `dice_chaos_m3`, `m2`, `m1`, `0`, `1..6` (m = minus).
  Every face has its own cube and a glyph (E015–E028); in the GUI `items/<id>.json` (`select` on
  `display_context`) shows its skin's isometric icon instead, `dice_icon` or `dice_<skin>_icon`, which has no number
- `mcparty:tnt_multishot` for the TNT Spleef Multishot power-up
- `mcparty:sugar_rush` 16×16 chubby swirl lollipop for the Snow Spleef Sugar Rush candy (`SUGAR` item)
- `mcparty:snow_shovel`, `mcparty:throwing_tnt` — Snow Spleef shovel and throwable TNT (handheld)
- Props for upcoming minigames (`item/generated`, usable on items or `ItemDisplay`):
  `crown` (King of the Hill), `target` (Shooting Range), `checkpoint_flag` / `finish_flag` /
  `speed_boost` (races), `jump_marker` (Block Jump), `queen_core` (Antwar), `noise_maker` (Warden Escape)
- Minigame hotbar items (`item/generated`): `coin` (Speed Race pickups), `glider` / `paint_bomb` (Color Chaos),
  `scout_pulse` (Antwar), `ui_players_shown` / `ui_players_faded` / `ui_players_hidden` (race visibility switch),
  `spectate_compass`, and the starting toys `milk_tea` (Hot Potato), `clog` (King of the Hill), `smoke_grenade`
  (Laser Tag), `firecracker` (Warden Escape), `conical_hat` (Block Jump)
- `block/board/*` textures and models of board `orc`, shown on carrier blocks through `assets/minecraft/blockstates/`;
  all of them are written by `tools/board_blocks.py`
- `mcparty:range_bow` Shooting Range bow: `items/range_bow.json` switches to `range_bow_pulling_0..2` while drawn,
  with the vanilla bow's thresholds; the frames keep the bow still and move only the string and arrow
- `mcparty:ui_motorbike` the Xe Ôm shop item (internally `WARP_PIPE`)
- `mcparty:space_coin|lucky|event|trap|finish` pins over the special board spaces and `mcparty:space_star` over
  the Star; `ui_start`, `ui_ready`, `ui_ready_done`, `ui_leave`, `ui_restart` (bar and triangle: back to the
  parkour start) and `ui_play_again` (the mirror: next match) hotbar icons. `tools/ui_icons.py` (grids, lint,
  contact sheet) draws them together with the shop and menu icons (`ui_shop`, `ui_trophy`, `ui_double_coins`,
  `ui_motorbike`, `ui_gamepad`, `ui_check_green`), the race visibility switch (`ui_players_shown|faded|hidden`:
  open eye, eye outline, shut eye), `checkpoint_flag`, `parkour_goal` and every 16x16 minigame item (`crown`,
  `coin`, `queen_core`, `speed_boost`, `jump_marker`, `scout_pulse`, `spectate_compass`, `paint_bomb`, `target`,
  `sugar_rush`, `conical_hat`, `finish_flag`, `firecracker`, `glider`, `clog`, `hot_potato`, `milk_tea`,
  `noise_maker`, `range_bow` and its pulling frames, `smoke_grenade`, `snow_shovel`, `throwing_tnt`). Running it
  overwrites those PNGs: change their grids, not the files
- These icons are built from layers (the leave arrow and the coin are layers over the door and the badge). Each
  layer takes one saturated hue from `TONES` in `tools/palette.py`: a square outline (corners included) in two
  shades split across at 60% of the height (2.5D), a continuous two-shade inline just inside it, each shade
  lighter than the body it borders, a dark under layer between outline and inline along every lower edge, a body
  in three bands (two for matte icons) that darkens top to bottom with the last much darker, and light on the
  top-left corners. Flat details (pin symbols, the knob) and upper layers cast a one-step shadow on the body
  below them. Solid shapes only (an inline round a hole reads as a double line), edges straight or at 45°,
  square corners and flat ends; lines too thin for an outline (a bow string, an arrow, a fuse) are flat layers.
  The outline may reach the canvas edge but is never cut. The margins round the
  opaque pixels are equal (an odd spare pixel goes where the centroid needs it), so draw each icon with an even
  footprint unless its weight leans to one side, as the leave arrow does
- `textures/minigame/*.png` — minigame icons; `font-images.yml` maps every minigame to `mg_<id>`
  for the final reveal title
- `mcparty:elytra_ring` for server-spawned Elytra Race ring displays
- `mcparty:snow_shovel` 3D Snow Spleef shovel (64×64 atlas, 1 texel per model unit, blade up along +Y)
- `mcparty:musical_chair` Musical Chairs seat (64×64 atlas). With the `FIXED` item-display transform the
  seat faces the display's yaw and is centred on its location — spawn it 0.5 block above the floor
- `mcparty:claw_blade` 3D sci-fi claw blade (64×64 atlas, blade up +Y, edge −Z; grip sits where
  Cytooxien's katana grip does, so its hand transforms carry over)
- `mcparty:laser_gun` 3D Laser Tag blaster (32×32 atlas, points −Z; light-blue parts use `light_emission`)
- `mcparty:power_up_box` + `mcparty:power_up_question` for the shared minigame power-up box
  sharing one `power_up_box.png` sheet. The inside-out `rainbow_inside` element (`from` > `to`) is listed
  before the `glass` shell so the translucent glass blends over it instead of hiding it

## Title font

`assets/mcparty/font/title.json` (`mcparty:title`) is an all-caps pixel font for titles: 7 px capitals
with 2 px stems, every Vietnamese letter (tone and vowel marks composed above, dot below under the
baseline), lowercase drawn as capitals, white inside a baked 1 px black outline so any text colour keeps
it. The lower rows of the fill are light grey, so every colour comes out two-toned. Characters it lacks fall
back to `minecraft:default`. Use it in
`messages.yml` as `<font:mcparty:title>...</font>`. Both files are generated: edit the glyph tables in
`tools/title_font.py` and run `python tools/title_font.py [preview.png]` from the repository root.

## Small font

`assets/mcparty/font/small.json` (`mcparty:small`) has 5 px capitals with 1 px stems for labels: pills,
short tags, the sidebar title. Every Vietnamese capital is composed (single marks above, a second tone stacked
over a circumflex or breve, dot below). It also carries the McParty space glyphs (U+F001–F008 = −1…−128,
U+F011–F018 = +1…+128). Generated by `tools/small_font.py [preview.png]`.

After changing either font, run `python tools/glyph_widths.py <client assets dir> <unifont.zip>`: the plugin
lays out HUD text with the advances in `src/main/resources/glyph-widths.txt`.

## HUD sprites

`textures/hud/` holds the tiles and icons that `tools/hud_sprites.py` draws. `pill_*` and `rule_*` are
greyscale and tinted by the text colour; the plugin joins them into pills behind small-font labels
(`%pill_<tone>:LABEL%` in `messages.yml`) and into the gold line under the sidebar title. `bossbar_*` tiles
make the dark panel of action and boss bars. `coin`, `star`, `time`, `check` and `div` are inline icons.
Colours come from `tools/palette.py`.

## Font images

McParty also generates bitmap font glyphs from `plugins/McParty/font-images.yml`.
Place a texture under `assets/mcparty/textures/` in the local pack source and
define it by id:

```yaml
images:
  coin:
    texture: hud/coin.png
    scale: 8
    y-position: 8
    codepoint: E000
```

The same image can be used in `messages.yml` as `%img_coin%`. This works in
chat, action bars, and the configurable tab list.
Images are drawn white (their own colours) without a text shadow. Use a scale that is a whole
multiple or divisor of the PNG height; anything else smears the pixels.
The bundled `dice_1` … `dice_6` images and the dice skin faces are also used
automatically for the post-roll action-bar result (16 px, 1:1); a face without a glyph falls
back to a coloured number.
Local mode generates `assets/mcparty/font/images.json` before each ZIP is
created. External mode requires the hosted ZIP to contain a matching generated
font file.

Each id is **one cube, one texture** (all 6 sides use that face art). The server
swaps models while spinning (`DiceItems.face` → `item_model` `mcparty:dice_N`).
Not a single multi-face die mesh.

## Automatic (plugin)

McParty can prompt players for this pack (see `config.yml` → `resource-pack`).

### Local host (default)

1. Leave `resource-pack.mode: local`.
2. On enable the plugin zips `plugins/McParty/resourcepack/` (bundled pack is extracted if missing), computes SHA-1, and serves HTTP on `local.port` (default **8163**).
3. Set **`resource-pack.local.public-url`** to a URL **clients** can open, e.g.  
   `http://YOUR_PUBLIC_IP:8163/mcparty.zip`  
   or a reverse-proxy HTTPS URL that forwards to that port.
4. Open the port in the firewall / panel. Without `public-url`, only `127.0.0.1` is used (same-machine clients only).

### External host

1. Zip this folder so `pack.mcmeta` is at the zip root (not a nested `resourcepack/`).
2. Upload somewhere with a **direct** download URL (HTTPS recommended).
3. Config:

```yaml
resource-pack:
  mode: external
  external:
    url: "https://cdn.example.com/mcparty.zip"
    sha1: "40-char-lowercase-sha1-of-that-zip"
```

PowerShell SHA-1:

```powershell
(Get-FileHash -Algorithm SHA1 .\mcparty.zip).Hash.ToLower()
```

### When players get the prompt

- `send-on: party` (default) — on `/party create` or `/party join`
- `send-on: join` — every player login

`required` / `kick-on-decline` control enforcement. Without the pack, dice still work but look like plain paper.

Do not also set the same pack in `server.properties` unless you know you want two packs stacked.

## Manual client install

1. Zip the **contents** of this folder so `pack.mcmeta` is at the zip root.
2. Put the zip in the client `resourcepacks/` folder and enable it.

## Art

`tools/dice_art.py` draws every dice face (16×16, frame in the skin's tone) and the skin icons and writes their
models and item definitions; edit it rather than the files. The cube is `from [1,0,1]` → `to [15,14,15]` with the
same face on all six sides.

`pack_format` in `pack.mcmeta` may need bumping when the client version changes.
