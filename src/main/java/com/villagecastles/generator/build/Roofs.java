package com.villagecastles.generator.build;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** Roofs that rise out of the walls under them, laid in steps so they read as slopes and not as stacked trays. */
public final class Roofs {

    private Roofs() {}

    /**
     * A steep cap over any footprint: a flared eave one step out over it, then steeper as it climbs, to a point,
     * which is what keeps it from reading as a stack of trays.
     *
     * @return the Y just above the tip
     */
    public static int spire(Mason mason, Shape over, int y, int steep, Stone stone) {
        Shape ring = over.grow(1);
        ring.minus(over).each((x, z) -> mason.set(x, y, z, stone.step(over.toward(x, z))));
        over.each((x, z) -> mason.set(x, y, z, stone.block()));
        Shape s = over;
        int at = y + 1;
        while (s.area() > 1) {
            Shape next = s.shrink(1);
            int courses = steep == 1 ? 1 : s == over ? 1 : steep;
            for (int c = 1; c < courses; c++, at++) {
                int level = at;
                Shape solid = s;
                solid.each((x, z) -> mason.set(x, level, z, stone.block()));
            }
            int level = at;
            if (next.area() == 0) {
                Shape last = s;
                last.each((x, z) -> mason.set(x, level, z, stone.slab()));
                return level + 1;
            }
            s.minus(next).each((x, z) -> mason.set(x, level, z, stone.step(next.toward(x, z))));
            next.each((x, z) -> mason.set(x, level, z, stone.block()));
            at++;
            s = next;
        }
        int tip = at;
        s.each((x, z) -> mason.set(x, tip, z, stone.block()));
        s.each((x, z) -> mason.set(x, tip + 1, z, stone.slab()));
        return tip + 2;
    }

    /**
     * A pitched roof over a rectangle: steps from both eaves to a ridge, a block of oversail all round, the gable
     * ends filled and a bargeboard of the trim stone up each one. Hollow under the slope.
     *
     * @param wallTop the wall's top course; the eave hangs beside it
     * @return the ridge's Y
     */
    public static int gable(Mason mason, Shape rect, int wallTop, boolean ridgeAlongX, Stone stone, Stone barge, java.util.function.Function<int[], BlockState> fill) {
        int lo = ridgeAlongX ? rect.minZ() : rect.minX(), hi = ridgeAlongX ? rect.maxZ() : rect.maxX();
        int a = (ridgeAlongX ? rect.minX() : rect.minZ()) - 1, b = (ridgeAlongX ? rect.maxX() : rect.maxZ()) + 1;
        Direction up = ridgeAlongX ? Direction.SOUTH : Direction.EAST;
        int y = wallTop, low = lo - 1, high = hi + 1;
        for (; low < high; low++, high--, y++) {
            for (int r = a; r <= b; r++) {
                boolean end = r == a || r == b;
                Stone s = end ? barge : stone;
                put(mason, ridgeAlongX, r, y, low, s.step(up));
                put(mason, ridgeAlongX, r, y, high, s.step(up.getOpposite()));
                if (end && low > lo - 1) {
                    put(mason, ridgeAlongX, r, y - 1, low, s.corbel(up.getOpposite()));
                    put(mason, ridgeAlongX, r, y - 1, high, s.corbel(up));
                }
                if (!end && y > wallTop) {
                    boolean gable = r == a + 1 || r == b - 1;
                    for (int s2 = low + 1; s2 < high; s2++) {
                        int[] at = ridgeAlongX ? new int[] {r, y, s2} : new int[] {s2, y, r};
                        mason.set(at[0], at[1], at[2], gable ? fill.apply(at) : Mason.AIR);
                    }
                }
            }
        }
        for (int r = a; r <= b; r++) {
            Stone s = r == a || r == b ? barge : stone;
            if (low == high) {
                put(mason, ridgeAlongX, r, y - 1, low, s.block());
                put(mason, ridgeAlongX, r, y, low, s.slab());
            } else {
                put(mason, ridgeAlongX, r, y - 1, low, s.block());
                put(mason, ridgeAlongX, r, y - 1, high, s.block());
            }
        }
        return y;
    }

    /** A hipped roof stepping in on every side, one up for one in, hollow beneath. */
    public static int hip(Mason mason, Shape rect, int y, int levels, Stone stone) {
        Shape s = rect;
        for (int l = 0; l < levels; l++) {
            Shape next = s.shrink(1);
            int level = y + l;
            if (next.area() == 0) {
                s.each((x, z) -> mason.set(x, level, z, stone.slab()));
                return level;
            }
            s.minus(next).each((x, z) -> mason.set(x, level, z, stone.step(next.toward(x, z))));
            next.each((x, z) -> mason.set(x, level, z, Mason.AIR));
            s = next;
        }
        Shape top = s;
        top.each((x, z) -> mason.set(x, y + levels, z, stone.slab()));
        return y + levels;
    }

    private static void put(Mason mason, boolean alongX, int run, int y, int span, BlockState state) {
        if (alongX) mason.set(run, y, span, state);
        else mason.set(span, y, run, state);
    }
}
