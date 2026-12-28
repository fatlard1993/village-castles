# Village Castles

<a href="https://fatlard1993.github.io/ender-index/mod/github/fatlard1993/village-castles"><img src="https://fatlard1993.github.io/ender-index/badge.svg" alt="Get it on ender index"></a>

Castles, each one built for its own ground: a citadel along a plateau's rim, a sea fort with a pier to land at, a lone tower with a fire at the top on a jagged peak, and newer keeps villagers have raised at the edge of their villages. Every castle is generated for its site, so no two are the same.

![An ancient hilltop fort above a snowy wood: a green-roofed great tower inside its walls](screenshots/ancient/hillfort-forest.jpg)

## The few things worth knowing

- **Ancient castles** stand on high or isolated ground, about as rare as woodland mansions, and the shape of the ground decides the castle: a plateau, a hilltop, a cliff face, an island, a headland, a ridge or a jagged peak.
- **The more intact, the better the loot and the bigger the garrison.** Every castle has buried spawner cells, and every one but a ridge gate a strongroom under the keep that a puzzle opens.
- **Villager castles** stand at the edge of about one village in five, in the village's own style, furnished, lit and lived in by villagers.

![A plains village's castle seat: a timbered manor, halls and a bunkhouse inside a towered wall](screenshots/villager/castle-seat.jpg)

## Learn more

- [The castles](docs/castles.md): each landform's castle, condition, rarity, the garrison, the loot, villager castles, and pictures of each.
- [With other mods](docs/other-mods.md): Village Builder, Minicraft and Village Quests.

## For server owners

### Finding one with commands

```
/locate structure village-castles:ancient_castle
```

Villager castles are part of their village: `/locate structure #minecraft:village` and look at the edge.

### Loot tables

Hall chests (plateau and ridge) hold stronghold library loot on a weathered castle, stronghold corridor loot on a crumbling one, dungeon loot on a ruin. Crypt alcoves (plateau, hilltop and ridge) hold dungeon loot (stronghold corridor on a weathered castle) or suspicious gravel.

### Commands

Run by a player. `list` and `help` are open to everyone; the rest need operator permission (level 2).

| Command | Does |
|---|---|
| `/village-castles ancient <landform> [condition [seed]]` | Builds an ancient castle where you stand. The same seed builds the same castle. |
| `/village-castles villager <size> [biome [seed]]` | Builds a villager castle where you stand. Biome defaults to the one you are in. |
| `/village-castles ancientscan` | Reports which landform, if any, the ground where you stand reads as, with the measurements behind the verdict. |
| `/village-castles list` | Lists the landforms, conditions, sizes and biomes. |
| `/village-castles help` | Shows the syntax. |

Landforms: `plateau`, `hilltop`, `cliff_face`, `island`, `headland`, `ridge`, `eyrie`. Conditions: `ruined`, `crumbling`, `weathered`, `pristine` (default: rolled from the seed). Sizes: `small`, `medium`, `large`. Biomes: `plains`, `desert`, `savanna`, `taiga`, `snowy`.

### Installing

Server-side only, with [Fabric API](https://modrinth.com/mod/fabric-api). Pandorical is not needed: players connect with an unmodified client. Singleplayer works too.

### Development

Building is in [DEVELOPMENT.md](DEVELOPMENT.md).

### License

MIT, see [LICENSE](LICENSE).
