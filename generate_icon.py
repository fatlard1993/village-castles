#!/usr/bin/env python3
"""Generate Village Castles' mod menu icon: a stone castle at sunset, a keep flying a red flag inside
a wall with a tower at each corner.

Usage: python3 generate_icon.py [path/to/minecraft.jar]
"""

from icon_scene import Scene, all_sides, block, bright, flat, grass, move

MOD = "village-castles"
SUNSET = (250, 200, 150)
FLAG, FLAGPOLE, GATE, LIT_WINDOW = (206, 52, 48), (90, 60, 40), (66, 42, 28), (255, 220, 120)
ROOF_STEP = 0.2
# x, z, width, height and steps of roof. The near tower goes up after the wall it stands in front of.
KEEP = (1.0, 1.0, 1.5, 2.6, 7)
FAR_TOWERS = ((0.1, 0.1, 0.9, 1.9, 5), (3.0, 0.1, 0.9, 1.7, 5), (0.1, 3.0, 0.9, 1.7, 5))
NEAR_TOWER = (3.0, 3.0, 0.9, 1.4, 4)


def draw_tower(scene, bricks, x, z, width, height, roof_steps):
    roof, window = bright(block("dark_prismarine"), 1.15), all_sides(flat(LIT_WINDOW))
    scene.begin()
    y = 0
    while y < height:
        scene.cut_box(x, y, z, width, min(1, height - y), width, bricks)
        y += 1
    scene.cut_box(x - 0.1, height - 0.12, z - 0.1, width + 0.2, 0.2, width + 0.2, bricks)
    for step in range(roof_steps):
        across = (width + 0.36) * (1 - step / roof_steps)
        left, back = x + width / 2 - across / 2, z + width / 2 - across / 2
        scene.cut_box(left, height + 0.08 + step * ROOF_STEP, back, across, ROOF_STEP, across, roof)
    sill = height - 0.75
    scene.box(move(x + width * 0.38, sill, z + width), (0, 0, 0), (width * 0.24, 0.42, 0.02), window, 1.1)
    scene.box(move(x + width, sill, z + width * 0.38), (0, 0, 0), (0.02, 0.42, width * 0.24), window, 1.1)
    scene.outline()


def draw_wall(scene, bricks):
    scene.begin()
    scene.cut_box(1.0, 0, 3.2, 2.0, 1.0, 0.5, bricks)
    scene.cut_box(3.2, 0, 1.0, 0.5, 1.0, 2.0, bricks)
    for n in range(4):
        along = 1.1 + n * 0.5
        scene.cut_box(along, 1.0, 3.2, 0.27, 0.25, 0.5, bricks)
        scene.cut_box(3.2, 1.0, along, 0.5, 0.25, 0.27, bricks)
    scene.box(move(1.7, 0, 3.7), (0, 0, 0), (0.65, 0.75, 0.02), all_sides(flat(GATE)))
    scene.outline()


def main():
    scene = Scene(14, 64, 86, SUNSET, (2, 0, 2))
    scene.ground(4, *grass(), 0.6)
    bricks = bright(block("stone_bricks"), 1.22)
    for tower in (KEEP, *FAR_TOWERS):
        draw_tower(scene, bricks, *tower)
    draw_wall(scene, bricks)
    draw_tower(scene, bricks, *NEAR_TOWER)
    scene.begin()
    scene.cut_box(1.7, 4.1, 1.7, 0.08, 0.62, 0.08, flat(FLAGPOLE))
    scene.cut_box(1.78, 4.35, 1.7, 0.7, 0.35, 0.06, flat(FLAG))
    scene.outline()
    scene.rim()
    scene.save(MOD)


if __name__ == "__main__":
    main()
