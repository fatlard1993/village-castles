package com.villagecastles.generator.build;

import com.villagecastles.generator.ancient.AncientCastleDesigner;
import com.villagecastles.generator.ancient.AncientPalette;
import com.villagecastles.generator.ancient.AncientRooms;
import com.villagecastles.generator.build.Shape.Run;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;

/**
 * A great tower standing by itself: fifteen across, as many storeys as the place asks for, the vault under it and
 * something at the top that can be known from far off. The lesser castles are each built round one.
 */
final class Donjon {

    /** What it wears: a spire, a steep gabled roof between two walls, or an open deck with a fire on it. */
    enum Crown { SPIRE, GABLE, BEACON }

    static final int HALF = 7, UNDER = 7, STOREY = 7;

    final Mason mason;
    final Shape shape;
    final int cx, cz, level, top;
    final Direction front;
    final Crown crown;
    final List<Ruin.Weak> weak = new ArrayList<>();
    int[] door;
    private final int[] floors;

    Donjon(Mason mason, int cx, int cz, int level, Direction front, int storeys, Crown crown) {
        this.mason = mason;
        this.shape = Shape.square(cx, cz, HALF);
        this.cx = cx;
        this.cz = cz;
        this.level = level;
        this.front = front;
        this.crown = crown;
        this.floors = new int[storeys + 2];
        floors[0] = level - UNDER;
        for (int f = 0; f <= storeys; f++) floors[f + 1] = level + f * STOREY;
        this.top = floors[storeys + 1];
    }

    /** The undercroft's floor, where a crypt would open off it. */
    int under() { return floors[0]; }

    /** {@code deep} is the way the vault's door looks away from: a crypt's way, where there is one. */
    void raise(Direction deep, Chamber chamber, boolean[] answer, boolean crypt) {
        Voice v = mason.voice;
        Shape inside = shape.shrink(1);
        shape.each((x, z) -> {
            int ground = mason.land.surfaceY(x, z);
            for (int y = Math.min(ground - 4, floors[0] - 1); y <= level; y++) mason.set(x, y, z, v.foot(x, y, z));
        });
        mason.wall(shape, 1, level + 1, top);
        mason.clear(inside, floors[0] + 1, top + 2);
        for (int f : floors) mason.floor(inside, f);
        mason.crossing(inside, level);
        mason.batter(shape, 4, level + 2);
        mason.quoins(shape, level + 1, top - 1);
        for (int f = 2; f < floors.length - 1; f++) mason.string(shape, floors[f]);
        // Flat buttresses at the thirds, the whole way up, so the height reads as height.
        for (Run run : shape.runs()) for (int u : new int[] {4, 10}) {
            int x = run.x(u, 1), z = run.z(u, 1);
            for (int y = mason.land.surfaceY(x, z) - 3; y < top - 2; y++) mason.set(x, y, z, y <= level + 1 ? v.foot(x, y, z) : v.wall(x, y, z, (double) (y - level) / (top - level)));
            mason.set(x, top - 2, z, v.trimStone().step(run.out().getOpposite()));
        }
        mason.crown(shape, top, crown != Crown.GABLE);

        List<BlockPos> clear = new ArrayList<>();
        for (Run run : shape.runs()) {
            int mid = run.length() / 2;
            if (run.out() == front) {
                mason.doorway(run, mid, level, 3, 4, 1);
                door = new int[] {run.x(mid, 2), run.z(mid, 2)};
                for (int w = -1; w <= 1; w++) clear.add(new BlockPos(run.x(mid + w, -1), level, run.z(mid + w, -1)));
            } else mason.loop(run, mid, level + 3, 1);
            for (int f = 2; f < floors.length - 1; f++) {
                if (f == floors.length - 2) mason.window(run, mid, floors[f] + 2, 3, 3, 1);
                else mason.loop(run, mid, floors[f] + 2, 1);
            }
        }
        if (crypt) for (int w = -1; w <= 1; w++) clear.add(new BlockPos(cx + deep.getStepX() * 6 + deep.getClockWise().getStepX() * w, floors[0],
            cz + deep.getStepZ() * 6 + deep.getClockWise().getStepZ() * w));
        mason.climb(cx, cz, HALF - 1, floors, clear);
        rooms(deep, chamber, answer);
        crown();
        weak.add(new Ruin.Weak(cx, cz, level + STOREY, top - level - STOREY));
        for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) weak.add(new Ruin.Weak(cx + sx * HALF, cz + sz * HALF, level, top - level));
    }

    private void rooms(Direction deep, Chamber chamber, boolean[] answer) {
        Voice v = mason.voice;
        Direction back = front.getOpposite(), right = front.getClockWise();
        java.util.function.BiFunction<Integer, Integer, int[]> at = (a, b) -> new int[] {
            cx + right.getStepX() * a + back.getStepX() * b, cz + right.getStepZ() * a + back.getStepZ() * b};
        for (int f = 1; f < floors.length - 1; f++) {
            for (int a : new int[] {-3, 3}) for (int b : new int[] {-3, 3}) {
                int[] p = at.apply(a, b);
                for (int y = floors[f] + 1; y < floors[f + 1]; y++) mason.set(p[0], y, p[1], y == floors[f] + 1 || y == floors[f + 1] - 1 ? v.trimStone().block() : v.monolith());
            }
            Keep.hang(mason, cx, floors[f + 1] - 1, cz, f == 1 ? 2 : 1);
        }
        // The hall: a fire on a stone hearth with benches about it.
        Shape.square(cx, cz, 1).each((x, z) -> mason.set(x, level, z, v.trimStone().block()));
        mason.set(cx, level + 1, cz, v.hearth());
        for (int a : new int[] {-2, 2}) for (int b = -1; b <= 1; b++) { int[] p = at.apply(a, b); mason.set(p[0], level + 1, p[1], v.slateStone().step(a < 0 ? right.getOpposite() : right)); }
        // The stores over it, and the watch's own room under the roof.
        Block[] stores = {Blocks.BARREL, Blocks.DECORATED_POT, Blocks.BARREL, Blocks.COBWEB, Blocks.DECORATED_POT};
        if (floors.length > 4) for (int i = 0; i < 5; i++) {
            int[] p = at.apply(i - 2, 2), q = at.apply(2 - i, -2);
            mason.set(p[0], floors[2] + 1, p[1], stores[i].defaultBlockState());
            mason.set(q[0], floors[2] + 1, q[1], (v.unit(q[0], floors[2], q[1], 37) < 0.5 ? Blocks.BOOKSHELF : stores[4 - i]).defaultBlockState());
        }
        int watch = floors[floors.length - 2];
        for (int a = -1; a <= 1; a++) { int[] p = at.apply(a, 0); mason.set(p[0], watch + 1, p[1], a == 0 ? Blocks.LECTERN.defaultBlockState() : v.slateStone().shelf()); }
        Keep.vault(mason, cx, cz, floors[0], UNDER, deep.getOpposite(), chamber, answer);
    }

    private void crown() {
        Voice v = mason.voice;
        switch (crown) {
            case SPIRE -> {
                Shape roof = shape.shrink(3);
                for (Run run : roof.runs()) for (int u = 0; u < run.length(); u++) {
                    boolean post = run.fromEnds(u) % 4 == 0;
                    for (int h = 1; h <= 3; h++) mason.set(run.x(u), top + h, run.z(u), post || h == 3 ? v.trimStone().block() : Mason.AIR);
                }
                Roofs.spire(mason, roof, top + 4, 2, v.roofStone());
                mason.set(cx, top + 3, cz, v.lantern());
            }
            case GABLE -> {
                Shape house = shape.shrink(2);
                for (Run run : house.runs()) for (int u = 0; u < run.length(); u++) for (int h = 1; h <= 3; h++) {
                    boolean way = run.out() == front && Math.abs(u - run.length() / 2) <= 1 && h < 3;
                    mason.set(run.x(u), top + h, run.z(u), way ? Mason.AIR : v.wall(run.x(u), top + h, run.z(u), 1));
                }
                Roofs.gable(mason, house, top + 3, front.getAxis() == Direction.Axis.Z, v.roofStone(), v.trimStone(), at -> v.wall(at[0], at[1], at[2], 1));
                mason.set(cx, top + 1, cz, v.monolith());
                mason.set(cx, top + 2, cz, v.lantern());
            }
            case BEACON -> {
                // A fire nobody has let go out, on a stepped stone in an open house, and a turret at every corner.
                Shape house = Shape.square(cx, cz, 3);
                Shape.square(cx, cz, 2).each((x, z) -> mason.set(x, top + 1, z, v.trimStone().slab()));
                Shape.square(cx, cz, 1).each((x, z) -> mason.set(x, top + 1, z, v.trimStone().block()));
                mason.set(cx, top + 2, cz, v.monolith());
                mason.set(cx, top + 3, cz, Blocks.SOUL_SOIL.defaultBlockState());
                mason.set(cx, top + 4, cz, Blocks.SOUL_FIRE.defaultBlockState());
                for (Run run : house.runs()) for (int u = 0; u < run.length(); u++) {
                    if (u == 0) for (int h = 1; h <= 6; h++) mason.set(run.x(u), top + h, run.z(u), h == 1 ? v.trimStone().block() : v.monolith());
                    else mason.set(run.x(u), top + 6, run.z(u), u == 1 || u == run.length() - 2
                        ? v.trimStone().corbel(u == 1 ? run.along().getOpposite() : run.along()) : v.trimStone().slab().setValue(
                            net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
                }
                Roofs.spire(mason, house, top + 7, 1, v.roofStone());
                for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) {
                    Shape turret = Shape.square(cx + sx * HALF, cz + sz * HALF, 1);
                    turret.each((x, z) -> {
                        if (!shape.has(x, z)) mason.set(x, top - 5, z, v.trimStone().corbel(shape.toward(x, z)));
                        for (int y = top - 4; y <= top + 5; y++) if (y <= top || !shape.shrink(1).has(x, z)) mason.set(x, y, z, y == top || y == top + 5 ? v.trimStone().block() : v.wall(x, y, z, 1));
                    });
                    turret.each((x, z) -> mason.set(x, top + 5, z, v.trimStone().block()));
                    for (Run run : turret.runs()) mason.loopSmall(run, 1, top + 2);
                    Roofs.spire(mason, turret, top + 6, 2, v.roofStone());
                }
            }
        }
    }

    /** After the years have had it: where next to nothing is left of the walls, nothing stays up on what is. */
    void topple() {
        if (mason.voice.condition().intact()) return;
        Shape ring = shape.minus(shape.shrink(1)), reach = shape.grow(2);
        for (int y = level + 3; y <= top; y++) {
            int[] standing = {0};
            int at = y;
            ring.each((x, z) -> { if (!mason.empty(x, at, z)) standing[0]++; });
            if (standing[0] >= 10) continue;
            reach.each((x, z) -> { for (int up = at; up <= top + 24; up++) if (!mason.empty(x, up, z)) mason.set(x, up, z, Mason.AIR); });
            return;
        }
    }

    /** The one cell of the garrison every castle has, walled in under the vault's own floor. */
    void cell(AncientPalette palette) {
        AncientRooms.spawnerCell(mason.plan, new BlockPos(cx, floors[0] - 3, cz), palette, AncientCastleDesigner.garrison(palette));
    }
}
