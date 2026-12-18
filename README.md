# Village Castles

<a href="https://fatlard1993.github.io/ender-index/mod/github/fatlard1993/village-castles"><img src="https://fatlard1993.github.io/ender-index/badge.svg" alt="Get it on ender index"></a>

Castles, each one built for its own ground: a citadel along a plateau's rim, a sea fort with a gate a boat fits through, a lone watchtower on a jagged peak, and newer keeps villagers have raised at the edge of their villages. Every castle is generated for its site, so no two are the same.

![An ancient hillfort in a forest by the sea: a black keep standing over its ringwall](screenshots/ancient/hillfort-forest.jpg)

- **Ancient castles** stand on high or isolated ground, and the shape of the ground decides the castle:
  - plateau: a citadel walled along the rim
  - hilltop: a terraced ringfort
  - cliff face: a hold built against and into the rock
  - island: a sea fort with a gate a boat fits through
  - headland (water on three sides): a fort behind one wall across the neck
  - ridge: a long wall-hold with a gatehouse tunnel through it
  - jagged peak: a lone watchtower (eyrie)
- **Condition** is rolled per castle: ruined 50%, crumbling 35%, weathered but standing 15%. The more intact, the better the loot and the bigger the garrison.
- **Rarity**: about as rare as woodland mansions, any overworld biome, and never within 8 chunks of a village. A site that fits none of the landforms gets no castle.
- **Garrison**: buried spawner cells, of skeletons (strays in snowy biomes, husks in deserts). Every castle has one; a plateau or hilltop castle has 1-3 in all when crumbling and 3-4 when weathered.
- **Loot**: a treasury vault under the keep (every landform but the ridge) with emeralds, gold, diamonds, golden apples, eye and vex armor trims, the Relic music disc, rarely an enchanted golden apple. The more of a castle still stands, the better its hall and crypt chests; the less, the more suspicious gravel to brush: 4-6 more in a ruin's courtyard, 2-3 in a crumbling castle's.
- **Villager castles** stand at the edge of about one village in five, attached as it generates: a small watch keep (40%), a medium walled fort (35%) or a large castle seat (25%), in the village's own plains, desert, savanna, taiga or snowy style. They are furnished, lit, and lived in by villagers who spawn at their beds; the keep chest has weaponsmith loot.

![A plateau citadel, walled along the rim it stands on](screenshots/ancient/plateau-citadel.jpg)
![An island sea fort standing in open water: a round wall on a base of prismarine, the keep rising inside](screenshots/ancient/island-fort.jpg)
![An eyrie: a lone dark watchtower on a jagged peak above forest and the sea](screenshots/ancient/eyrie.jpg)
![An ancient hillfort gone to ruin on its crag above the snow](screenshots/ancient/hillfort.jpg)
![A savanna village's castle seat on the riverbank: keep, towers and courtyard](screenshots/villager/savanna-seat.jpg)
![A snowy village's keep: a stone tower under a timber crown among the spruce](screenshots/villager/snowy-keep.jpg)
![A desert village's fort: a roofed keep inside its round sandstone wall](screenshots/villager/desert-fort.jpg)

## With other mods

- **[Village Builder](https://github.com/fatlard1993/village-builder)**: a growing village can build a castle of its own, small, medium or large, one per village and never in a village that generated with one.
- **[Minicraft](https://github.com/fatlard1993/minicraft)**: a castle keep and a sandstone citadel turn up in its dream as miniatures to find, and every castle keeps a model of itself on a plinth: on the great hall's dais where it has one, otherwise in the room nearest its middle.
- **[Village Quests](https://github.com/fatlard1993/village-quests)**: villagers in a village with a castle ask for errands for it (wall stone, arrows, bread, a book, iron, torches) and talk about it, and where an ancient castle is nearby a trusted cleric may send you to bring back a bone from it.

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
