# McParty — Map Build Spec

Builder-facing brief for every map the plugin needs, ordered by what blocks launch. Game rules live in `minigamesv2.md`; this file covers what to **build**, the numbers the plugin reads, and how to check a map is done.

Reference footage informs scale, pacing and readability only. Every McParty map gets its own theme, layout and name. Do not copy a reference layout, prop arrangement, name or Nintendo-themed element (question blocks, character names, "Wario's Arena" and similar).

One exception, asked for by the owner on 2026-12-08: Warden Escape takes the course layout of the reference's Dragon Escape, with an Ancient City theme and McParty's own blocks and names. On 2026-12-14 the owner changed it to an endless run down one straight road, with the rules of the reference's Dragon Escape.

Evidence tags: **[V]** seen in footage, **[T]** heard in auto-generated German captions (may be misheard), **[I]** inference, **[D]** McParty design decision. Review date: 2026-12-07; footage measurements and demo map status updated 2026-12-08.

---

## 1. Evidence base

The videos below, opened in Chrome, gave usable material (frames at the minigame start plus caption search). Footage is first-person, so most sizes come from `minigamesv2.md` and are only sanity-checked against it; the exceptions are the readings under "Measured from footage" and the Elytra runs in §4 M2.

| Video id | Channel | Published | Used for |
|----------|---------|-----------|----------|
| `_WtbwDsQeqo` | Grapfen | 2026-11-10 | Update summary [T]; cave parkour map; team gold game; board `FELD 0/71` |
| `YNio6LZEDao` | Grapfen | ≈2026-11 | Hot Potato courtyard; Laser Tag "Factory" |
| `rnLrUGGFo14` | MeinungenTV Gaming | ≈2026-11-30 | Tower roulette, horse race, Dragon Escape, team gold game "Mauerfall" (7:42–8:50) |
| `pUMWeyJUQ2w` | c0by | 2026-08-07 | F3 overlay: Laser Tag street map, lava race, Skywars |
| `bDgEsDigzuU` | Marvelino | unknown | Shooting Range "Jungle", Mine Battle, Block Jump, Spleef |
| `aelCX1z2Wws` | MeinungenTV Gaming | ≈2026-11-29 | Shooting Range "Jungle", Spleef, Mine Battle "Nether", board `13/89` |
| `gc3UY83CkNs` | MeinungenTV Gaming | ≈2026-11 | Race (Nether map), Paintball rules |
| `VDON_Hd4m_Q` | MeinungenTV Gaming | ≈2026-03 | Color Chaos "Structure", Block Jump "City" |
| `WZKAu_PX8fE` | Grapfen | ≈2023 | Race (Winter), sandstone coliseum floor game |
| `Rv6nyxmt1ps` | CamelManza | unknown | Elytra Race start platform |
| `pQSEamQnwyw` | Joe3346 | ≈2025-12 | Elytra Race "River": full 44 s run with F3 overlay |
| `1Lm5mfPrx4Y` | Joe3346 | ≈2025-12 | Elytra Race "Canyon": full 47 s run with F3 overlay |

"≈" dates are YouTube's relative ages converted at 2026-12-07.

### Measured from footage

| Map in footage | Source | Reading |
|----------------|--------|---------|
| Laser Tag street map | `pUMWeyJUQ2w` 4:52–5:22, F3 | ≈58×60, ground at Y 64–65 |
| Race "Ashstone Peaks" | `pUMWeyJUQ2w` 5:42–6:48, F3 | ≈530 blocks in 66 s, U-shaped ≈150×230, Y 73–90, path 5–9 wide |
| Skywars "Wild West" | `pUMWeyJUQ2w` 7:30–8:40, F3 | Islands within ≈±35, Y 64–76 |
| Dragon Escape | `rnLrUGGFo14`, video clock and frames | One linear course run in ≈70 s, paths 3–5 wide |

**Gaps:** Elytra "River" and "Canyon" are covered by two record-run clips; the other Elytra maps (the spec mentions Shards) were not found. Ring count and ring spacing were not measured. Block Jump chain layouts below come from the existing spec, not from this review. The numbers read from the F3 overlay are blurry; treat them as ±3.

## 2. What the reference shows that `minigamesv2.md` §0.1 does not

The spec's snapshot (2026-10-11) says the last official Party update was 2026-03-07. Footage from late November 2026 shows a newer one:

1. **Update ≈2026-11:** a creator calls it a Party update with two new minigames, new maps and a reworked team gold game [T, `_WtbwDsQeqo`].
2. **Shooting Range "Jungle" is active again** [V 2026-11-29, `aelCX1z2Wws`]; the spec lists it as removed.
3. **New map names seen:** Mine Battle "Nether", Race "Ashstone Peaks", Skywars "Wild West", Color Chaos "Structure", and Laser Tag "Factory" (shown in the sidebar as a `MAP` line). Hot Potato's sidebar has no `MAP` line [V].
4. **Boards are long:** the HUD reads `FELD 0/71` and `13/89` [V]. McParty's `party_orc` has **55** spaces.
5. **Rounds hold 13+ players** (placements #12/#13, "14 Spieler" overflow row) [V]. McParty's `party.max-players` is 8, so the spec's 36×36 / 44×44 sizes are comfortable.
6. **Elytra courses are about twice the spec's size.** Two reference maps measure ≈1,400 blocks long with ≈290-300 blocks of drop (§4 M2); the spec's design target is 600–900 long with 100–160 drop.
7. **Game timers read ≈2:00** just after GO in Hot Potato and Spleef [V]; Race read 2:11 and Laser Tag 1:26 shortly after GO [V]. This matches the spec's "about 2 minutes" [O]; McParty keeps its shorter defaults [D].

## 3. Map inventory and priority

| P | Template | Game | What exists | Still to do | Blocks launch? |
|---|----------|------|-------------|-------------|----------------|
| P0 | `hot_potato_arena` | `hot_potato` | Generated demo | Playtest; a hand-built map is optional | **Yes** until the template is generated: the game is registered from config alone, so a missing file ends the round empty |




| P0 | `elytra_demo` + course `demo` | `elytra_race` | Generated demo | Decide the scale (M2), playtest | No: the game stays disabled until a ready course exists |
| P1 | `spleef_arena` | `spleef` | Generated with scenery | Playtest | No |
| P1 | `color_chaos_arena` | `color_chaos` | Generated with scenery | Playtest | No |
| P2 | eight `*_arena` demos | the eight marker-driven games | Generated demo maps with gameplay markers; games written 2026-12-12 | Playtest | No: a game stays disabled until its map and template exist |
| P3 | 2nd and 3rd board | board | — | Path Stick | No |

Deployment gotcha for P0: the slime file must exist under `plugins/McParty/slime_worlds/` and the config `spawn` and `boundary` must be inside the build. After a round finishes, an arena that fails to load gives the party an empty result with no coins (`MinigameRunner`).

### Greybox demos (generated, 2026-12-08)

All 12 minigames of `minigamesv2.md` have a generated demo map. Needs `slime.enabled: true`. A command refuses to touch an existing template unless you add `overwrite`; never do that to a template you decorated.

| Template | Command | What you get |
|----------|---------|--------------|
| `hot_potato_arena` | `/partyadmin hotpotato generate` | Lantern festival on an island town around `minigame.hot_potato.arena.spawn`: an open 61×61 field with a flat medallion in the middle and four props to juke round in each quarter, a six-wide deck at +4 as one loop with red bridges over the water gates, eight five-wide flights; pagoda, weeping cherry, torii and Ferris wheel on the lake. Fits the default ±50 boundary and needs ±37, 1 below and 13 above the spawn |
| `elytra_demo` + course `demo` | `/partyadmin elytra generate`, then `/partyadmin elytra activate demo` | Perch at Y 250 and 16 rings, 700 long and 102 down, S-bends of ±34, radii 4 down to 2.6 and 5 at the finish, redrawn every match within each ring's shift, inside a volcanic gorge. Its falls, river steps and volcano flows are real lava, painted at rest (`LavaFlow`) |
| `spleef_arena` | `/partyadmin spleef generate` | The snow layers inside an icy mountain bowl |
| `color_chaos_arena` | `/partyadmin colorchaos generate` | The floor inside a colonnaded stone hall |
| `speed_race_arena` | `/partyadmin greybox generate speed_race` | U-shaped track in a copper-mine canyon over slag |
| `red_light_arena` | `/partyadmin greybox generate red_light` | 16 x 90 dark boulevard between building rows, three gantries and a signal tower at the end |
| `shooting_range_arena` | `/partyadmin greybox generate shooting_range` | Farm: a 12-player deck and moving target lanes |
| `laser_tag_arena` | `/partyadmin greybox generate laser_tag` | Neon city district at night, 80×80 on two levels: four themed quarters round a plaza, 16 spawns, 8 jump pads, 12 bridges |
| `king_of_the_hill_arena` | `/partyadmin greybox generate king_of_the_hill` | The World Tree: 16 launches, nine stages one and a half turns up a colossal trunk, a 23-wide glade in the crown |
| `block_jump_arena` | `/partyadmin greybox generate hopper` | A giant's workbench as the 96×96 fall plane |
| `mini_skywars_arena` | `/partyadmin greybox generate mini_skywars` | Crystal isles: 8 player islands, 4 satellites, two-level centre |
| `brawl_arena` | `/partyadmin greybox generate brawl` | Forge yard "Lò Rèn", 41×41 behind a battlement wall: a sunken pit with a forge stack in the middle, four copper lanes, cover walls, 8 spawn bays |
| `warden_escape_arena` | `/partyadmin greybox generate warden_escape` | Endless run: one straight road of ≈720 blocks over the void through six ruined deep-dark districts; the Warden climbs out of the `den` behind 16 spawns and tears the whole map down behind the runners |
| `antwar_arena` | `/partyadmin greybox generate antwar` | 12 colony chambers around a diamond hall inside a 64×64×20 mine |
| `sumo_arena` | `/partyadmin greybox generate sumo` | A round stone dais of radius 11, two layers thick, on a pedestal in a crater lake: pale core, dark ring, 12 spawns, 8 brick pillars in the water |
| `musical_chairs_arena` | `/partyadmin greybox generate musical_chairs` | Chair hall: a walled banquet courtyard (29×29 of play space) with a fountain, four banquet tables to run round, 16 seats in three rings, 16 spawns |

- **Checked:** unit tests on every blueprint, previews rendered with the game's textures, and a review round that scored the maps 7.7–8.3 of 10. **Not checked:** anything on a running server (lighting, ring models, Warden AI, real flight feel).
- **Elytra scale:** the demo follows the spec (600–900 long, 100–160 drop), which is about 1 in 7. A glider holds 25–30 blocks/s on that slope; the reference scale (≈1,400 long, ≈290 drop) needs 1 in 5 and dives at 40+ blocks/s, so it is a different course, not a bigger copy. The decision in §4 M2 stays open.

**Map notes** (the class Javadoc of each map explains its markers):

- Spleef: the two lower layers are lit by invisible `light` blocks halfway between the floors. Their snow reads warm yellow under block light.
- The generators set no world time. Laser Tag and Warden Escape switch to night themselves; Hot Potato keeps the default time, although its plaza has a night theme.
- Warden Escape: there is no finish; the Warden follows the `route` line from the `den`, speeds up over the match and tears out every block within 64 of the line, from the bottom of the arena up, so nobody reaches the last platform and the last runner wins. The road is 5 wide between its curbs, 3 on the forks and in the last district.
- Template names `speed_race_arena` and `laser_tag_arena` differ from `speed_race_ashstone` and `laser_tag_port` in `minigamesv2.md`.

### Markers for a hand-built map

The eight marker-driven games read these kinds from `minigame-maps.yml`. Place them with `/partyadmin map <id> marker <kind>`; the order you place them in matters where the table says so. A marker keeps your yaw, so look where a respawned player should look. A map stays off while a required kind is missing. A further map of a game is `<id>@<variant>` (for example `laser_tag@shipyard`) with the same kinds; name it with `/partyadmin map <id> name <text>`.

| Game | Required | Optional |
|------|----------|----------|
| `laser_tag` | `spawn` ×2 or more | `jump_pad` (2×2, launches along its yaw) |
| `shooting_range` | `spawn`, `target` (pen spots) | `rail_start` + `rail_end` paired by order, `golden`, `pickup` |
| `speed_race` | `spawn`; `checkpoint` in track order; one `finish`; two `plane` corners and one `kill` height for each checkpoint, then for the finish | `gate` (start barrier blocks), `coin`, `trampoline`, `boost`, `fan` + `fan_top` paired by order |
| `red_light` | As `speed_race` (the same layout parser: `spawn`, `checkpoint`, one `finish`, `plane`, `kill`) | `light` (one block per lamp; repainted lime, yellow or red concrete as the light changes) |
| `hopper` | one `center`; `spawn` ×2 or more, in order around it | — |
| `king_of_the_hill` | `spawn` ×2 or more; `corridor_min` + `corridor_max` build boxes, the first ones matching the spawns; `checkpoint`; one `hill`; one `fall` height | `route` (waypoints from the launch to the hill, in order; bots follow them) |
| `mini_skywars` | `spawn` ×2 or more; at least as many `chest`; one `fall` height | `chest_satellite`, `chest_t2`, `chest_t3` |
| `brawl` | `spawn` ×4 or more, yaw toward the middle (a respawn picks the one out of sight of the others) | one `pit` (middle of the hole, `minigame.brawl.pit-radius` around it pays the bonus), one `fall` height |
| `warden_escape` | `spawn` ×2 or more; one `den` behind them; `route` points in running order, from behind the spawns to the last platform; one `fall` height | `coin`, `shrieker` (use `block`) |
| `antwar` | one `center`; `spawn` ×2 or more and one `core` each, paired by order and evenly spaced around it | `diamond` |
| `sumo` | one `center` on the floor surface (its y is the floor's top block + 1); one `edge` on the rim (its distance to `center` is the start radius); one `fall` height one block under the floor and above the water, and above the arena's lowest block | `spawn` (in ring order, spread by player count; a ring round `center` is used when too few stand on the floor) |
| `musical_chairs` | `seat` ×2 or more (yaw = the way the sitter faces; at least 12 on a map for 8 players, never fewer than the players) | `spawn`, one `fall` height |
| `hot_potato@<variant>` | — | `spawn` (spread as far apart as the player count allows; else a ring round the arena spawn) |
| `spleef@<variant>` | one `fall` height; one `floor` per floor at its block height, evenly spaced | — |

---

## 4. Briefs

### M1 `hot_potato_arena` (P0)

**Concept (original, builder may change):** a lantern-festival square with stalls, parasols and a deck over the shops; the middle stays open. Avoid a harbour market (too close to the reference's current map).

**Reference [V `YNio6LZEDao`]:** the observed map is a walled lawn with flower beds, a cobblestone boundary wall and city townhouse facades beyond it. It shows two things worth keeping: flowing lanes between obstacles and a visible, tall boundary that reads as a wall rather than an invisible edge.

**Contract:**

- Open field of **59×59 or more**, two levels: ground plaza at Y0 and a deck/bridges at Y0+4, at least 4 wide and open to the field on at least half of its edge. The 36×36 of `minigamesv2.md` §6.1 felt cramped.
- At least 8 flights of stairs, three wide or more, to the upper level; every hiding spot has at least 2 exits; no lane narrower than 5 and no roof lower than 5 over the field.
- Obstacles on at most 10% of the field: low ones to hop over and round ones 2–4 wide to run round, the same for every quarter. The middle 9×9 is flat and empty.
- No void: walls or water edge, backed by the invisible boundary. Nobody dies from falling.
- Place markers (note coordinates): 12–16 spawns in a circle facing the center, 6–8 power-up spots with at least 3 upstairs, 1 center point.
- Config keys to fill after the build: `minigame.hot_potato.arena.template`, `.spawn` (x, y, z, yaw, pitch), `.boundary` (minX…maxZ). Defaults are spawn `(0.5, 64, 0.5)` and a ±50 box; tighten it to the build (±37 for the demo map).

**Done when:** a 2-player and an 8-player test round both finish, nobody can reach a spot with one exit, and nobody leaves the boundary by jumping off a balcony.

### M2 Elytra course (P0)

**Concept (original):** a volcanic gorge at sunrise: open dive, canyon slalom, a lava-lit cave tunnel, a thermal updraft, a technical arch run, finish ring over a crater lake.

**Reference [V `pQSEamQnwyw`, `1Lm5mfPrx4Y`, `Rv6nyxmt1ps`]:** two record runs with the F3 overlay on. Coordinates were read every 10% of each clip, so the path below is a coarse trace, not a survey.

| | "River" | "Canyon" |
|---|---------|----------|
| Look | Narrow gorge, winding river at the bottom, grey mossy cliffs with trees on top; a timber-framed tower and village mid-course and near the end; tall mossy pillars standing in the river | Red clay canyon with green moss patches, wooden scaffold ramps along the walls, tan sandstone balcony at the start, green checkered floor at the finish |
| Start (X, Y, Z) | 60, 251, 33 | -44, 272, -23 |
| End (approx.) | 56, -36, 1421 and still going | -703, -27, 328 |
| Horizontal length | ≈1,400, a near-straight line along +Z (lateral drift ≤ 45) | ≈1,380: ≈480 straight along +Z, then a left turn and ≈900 heading west |
| Total drop | ≈290 | ≈300 |
| Record time | 38.3 s | 39.2 s |
| Pace | ≈36 blocks/s average, peaks of 52-54 blocks/s | similar |
| Players in the round | ≥14 (6 shown + a "↓ 8 Spieler" overflow row) | ≥16 (6 shown + an overflow row that read "↓ 18 Spieler" early and "↓ 10 Spieler" later) |

- **Start:** a small fence-edged perch (wood or sandstone) at the highest point, with the course visible ahead. Countdown is 3-4 s, then the round timer starts at 2:00 [V].
- **Rings:** octagonal frame in copper/orange with a translucent cyan fill, placed over the river or between walls. Rings were visible in nearly every sampled frame, so spacing looks like 2-4 s of flight, not 25-60 blocks [I].
- **Biome:** the start perch sits in the `the_void` biome, the rest of the River course in `dark_forest`, Canyon in `jungle`: biomes are painted for foliage tint and sky [V].
- **Below zero:** both courses end below Y=0, so the template uses the full build height.
- **Finish:** a chat line "hat das Ziel erreicht (Platz: #n)" and, on a personal best, a "Neuer Rekord!" title [V]. Finished players get Night Vision and Invisibility icons [V].

**What this means for McParty [I]:** at about 36 blocks/s, a record run on the spec's 600–900 block course would take 17–25 s and an average player perhaps 30-40 s, short of the 45–75 s length the spec targets. The reference gets its pace from a ≈290 block drop, since gliders have no fireworks and only trade height for speed. Before building, decide the scale. Either stay with the spec numbers and accept ≈30 s flights, or aim for ≈1,000–1,400 long with ≈250–300 drop. Both need one test glide with the actual launch values (forward 0.65, up 0.75) before the whole course is built; build the first 150 blocks, fly it, then extend.

**Size note for the developer:** a 1,400 × 60 gorge is about 330 chunk columns. Keep the gorge narrow and fill the rest with air so the `.slime` stays small, since every party clones the template.

**Contract (`minigamesv2.md` §6.4):**

- Horizontal length 600–900, total drop 100–160, 14–20 rings including the finish, 25–60 between rings, turn between consecutive rings ≤ 60°.
- Start platform at the highest point, 10–20 above ring 1, facing it, **at least 18 wide**.
- Ring radius: 4 for rings 1–3, 3 standard, 2.5 technical, 5 finish.
- Terrain is real: leave the racing line clear of overhangs, keep the boundary well outside it.
- Setup in game, standing in the build world: `/partyadmin elytra create <id> <template>`, `spawn <id>`, `pos1 <id>` and `pos2 <id>` then `boundary <id>`, `ring <id>` for each ring, `finish <id>`, `activate <id>`. Course data lands in `elytra-courses.yml`; `minigame.elytra_race.course` names the active one.
- The plugin counts a course as ready only when the arena is valid, the spawn is inside the boundary and above its floor, and there are at least 2 rings, all inside the boundary (`ElytraCourse.isReady`). The spec's 14–20 rings is a design target, not a code check.

**Done when:** `activate` succeeds, a full-speed test run crosses every ring in order, and a run that drifts off the line hits the boundary or ground instead of getting stuck.

### M3 Spleef and Color Chaos scenery (P1, generated)

**Reference [V]:** Spleef shows a large flat snow floor, with another layer overhead, inside an icy cave bowl. Color Chaos "Structure" is a colonnaded stone hall over a dense multi-colour mosaic. McParty's floor is intentionally ordered (bands, rings, spirals), not random, so only the hall idea carries over [D].

**Contract:**

- `/partyadmin spleef generate` and `/partyadmin colorchaos generate` paint the play area and its scenery (`SpleefBowl`, `ColorChaosHall`) into an empty world.
- To change the scenery by hand, open the generated `.slime`, build around the platform, and save it. **Never run `generate overwrite` afterwards**; it replaces your work.
- Keep the play area untouched: Spleef platform radius 16 at Y 64, 74, 84; Color Chaos floor within 40×40 centered on the arena spawn X/Z. Colonnades or walls must stay outside those footprints.
- Sky colour: paint the template with the `mcparty:mcparty_sky` biome before saving (`datapack/`).

### M4 Block Jump arena (P2)

**Reference [V `VDON_Hd4m_Q`]:** the "City" arena is a street plaza with tall buildings around it, with a hologram counter near the block and a green marker over the next platform.

**Contract:** the chain is generated by code (`minigamesv2.md` §6.9), so the builder only supplies the **backdrop and a solid fall plane**.

- Open volume 96×96, about 60 high.
- A solid, decorative floor (street grid, bowl, canyon bed) at the bottom: players land and are teleported, there is no void death.
- No build inside the volume above the floor; chains rotate around the arena center.
- Chain preview art is separate and not a map task.

### M5 Laser Tag arena (P2)

**Concept (original, as generated):** a neon city district at night (`LaserTagYard`). A round plaza with a planet hologram and cherry trees lies in the middle, four L-shaped podiums stand round it, and a ten wide street runs round those. Four quarters share the plan but not the look: cyan stone with a car park, magenta brick with an amusement arcade, orange chalk with a market, lime tuff with a metro station. A twisted skyscraper behind the north-west corner shows the way.

**Reference [V `YNio6LZEDao`, map "Factory"]:** open asphalt lanes, stacked crates and striped blocks as cover, a stone gate arch as a landmark, and wooden platforms for a second level. First-person footage shows long lanes broken up by cover, with a clear skyline for orientation.

**As generated (replaces the 44×44 sketch of `minigamesv2.md` §6.7):**

- 80×80 playable. Streets 10 wide, alleys 6, passages and bridges 4, stairs 3–4; nothing is narrower than 3 and no spot is the only way to another.
- Two levels: streets and eight enterable ground floors at L0, all roofs at +5. Twelve bridges join the roofs into loops; 8 stairs and 8 jump pads lead up.
- Views are 16 blocks on average. Fewer than 2% are longer than 45, and none crosses the district.
- 16 spawns, at least 22 apart and out of each other's sight.

### M6 Boards (P3)

`party_orc` has 55 spaces. Reference boards read 71 and 89 [V]. A longer board means a longer match; pick a length per board for the match time you want.

Path convention already matches the reference: a dirt or stone road with 3×3 yellow pads (`/partyadmin path create`, Path Stick). Each board needs a spawn, a boundary with Y padding, and `slime-template` set with `/partyadmin path slime <board> <template>`.

---

## 5. Reference games not in `minigamesv2.md`

Seen in late-2026 footage. Listed because several need little or no map work, which affects which games are cheapest to add. Any McParty version needs its own name, theme and rules wording.

| Observed (DE name) | Rule as shown [V/T] | Map need | Cost |
|--------------------|---------------------|----------|------|
| Turmroulette | Random items every few seconds; knock rivals into the void; last alive wins; teams forbidden | Floating tower or platform over a void, generated | Low |
| Paintball | Team paints as much floor as possible, repainting enemy areas; most coloured area wins; about 2:30 | Grey block arena with cover and a paintable floor | Low-medium |
| Harvest Hustle | A resource list is shown; collect each item (trees, crops, fishing by rod) and hand them in | Island with trees, crops and water | Medium |
| Drachenflucht | Run from a dragon that destroys the path behind; longest survivor wins | Linear course of floating hills over void (layout reused by Warden Escape) | Medium |
| Pferderennen | Third-person horse race to the finish | Hand-built indoor or outdoor track | High |
| Parkour (cave variant) | Timed course through ruins with waterfalls; a creator also mentions slime-block jumps and alternating blocks on a new map [V `_WtbwDsQeqo` 12:52, T 12:12]. Separate from Block Jump: its sidebar says "Parkour" | Hand-built jump course | High |
| Team gold game ("Mauerfall") | 4 teams collect gold, dying loses carried gold; reworked ≈2026-11 | Quarry-style arena with team bases | High |

---

## 6. Suggested order

1. Run every generator of §3 and `elytra activate demo`, then play a full party on a server. Nothing has been seen in game yet.
2. Fix what that shows.
3. Decide on Elytra: keep the demo course, or build M2 at the larger scale.
4. Replace demo maps with hand-built ones where the playtest asks for it (`/partyadmin map`, §3).
