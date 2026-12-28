package com.villagecastles.generator.build;

import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;

/**
 * A footprint: the set of columns a wall, tower or court covers. Everything a mason does to a building is
 * done to its footprint: a parapet stands on {@code grow(1)}, a room is {@code shrink(thickness)}, and the
 * faces to dress are its {@link #runs()}. Immutable; world coordinates.
 */
public final class Shape {

    /** One straight stretch of face: its first cell, the way it looks, the way it runs, and how each end turns. */
    public record Run(int x, int z, Direction out, Direction along, int length, boolean cornerAtStart, boolean cornerAtEnd) {
        public int x(int u) { return x + along.getStepX() * u; }
        public int z(int u) { return z + along.getStepZ() * u; }
        public int x(int u, int v) { return x(u) + out.getStepX() * v; }
        public int z(int u, int v) { return z(u) + out.getStepZ() * v; }
        public int fromEnds(int u) { return Math.min(u, length - 1 - u); }
    }

    public interface Cell { void at(int x, int z); }

    private final int minX, minZ, width, depth;
    private final boolean[] in;

    private Shape(int minX, int minZ, int width, int depth, boolean[] in) {
        this.minX = minX;
        this.minZ = minZ;
        this.width = width;
        this.depth = depth;
        this.in = in;
    }

    public static Shape rect(int x1, int z1, int x2, int z2) {
        int x = Math.min(x1, x2), z = Math.min(z1, z2);
        int w = Math.abs(x2 - x1) + 1, d = Math.abs(z2 - z1) + 1;
        boolean[] in = new boolean[w * d];
        java.util.Arrays.fill(in, true);
        return new Shape(x, z, w, d, in);
    }

    public static Shape square(int cx, int cz, int half) {
        return rect(cx - half, cz - half, cx + half, cz + half);
    }

    /** A square with its corners cut on the diagonal, which is as round as a tower this small should be. */
    public static Shape octagon(int cx, int cz, int half, int cut) {
        Shape s = square(cx, cz, half);
        for (int x = -half; x <= half; x++) {
            for (int z = -half; z <= half; z++) {
                if (Math.abs(x) + Math.abs(z) > 2 * half - cut) s.in[(x + half) * s.depth + z + half] = false;
            }
        }
        return s;
    }

    public boolean has(int x, int z) {
        int i = x - minX, j = z - minZ;
        return i >= 0 && j >= 0 && i < width && j < depth && in[i * depth + j];
    }

    public void each(Cell cell) {
        for (int i = 0; i < width; i++) {
            for (int j = 0; j < depth; j++) if (in[i * depth + j]) cell.at(minX + i, minZ + j);
        }
    }

    public int area() {
        int n = 0;
        for (boolean b : in) if (b) n++;
        return n;
    }

    public int minX() { return minX; }
    public int minZ() { return minZ; }
    public int maxX() { return minX + width - 1; }
    public int maxZ() { return minZ + depth - 1; }
    public int midX() { return minX + (width - 1) / 2; }
    public int midZ() { return minZ + (depth - 1) / 2; }

    /** Every cell within {@code n} of this footprint, corners square. */
    public Shape grow(int n) {
        Shape out = blank(minX - n, minZ - n, width + 2 * n, depth + 2 * n);
        each((x, z) -> {
            for (int dx = -n; dx <= n; dx++) for (int dz = -n; dz <= n; dz++) out.put(x + dx, z + dz, true);
        });
        return out;
    }

    /** Every cell with {@code n} cells of this footprint all round it. */
    public Shape shrink(int n) {
        Shape out = blank(minX, minZ, width, depth);
        each((x, z) -> {
            for (int dx = -n; dx <= n; dx++) for (int dz = -n; dz <= n; dz++) if (!has(x + dx, z + dz)) return;
            out.put(x, z, true);
        });
        return out.tight();
    }

    public Shape and(Shape other) {
        int x1 = Math.min(minX, other.minX), z1 = Math.min(minZ, other.minZ);
        Shape out = blank(x1, z1, Math.max(maxX(), other.maxX()) - x1 + 1, Math.max(maxZ(), other.maxZ()) - z1 + 1);
        each((x, z) -> out.put(x, z, true));
        other.each((x, z) -> out.put(x, z, true));
        return out;
    }

    public Shape minus(Shape other) {
        Shape out = blank(minX, minZ, width, depth);
        each((x, z) -> out.put(x, z, !other.has(x, z)));
        return out.tight();
    }

    public boolean touches(Shape other) {
        boolean[] hit = new boolean[1];
        each((x, z) -> hit[0] |= other.has(x, z));
        return hit[0];
    }

    public boolean within(Shape other) {
        boolean[] all = {true};
        each((x, z) -> all[0] &= other.has(x, z));
        return all[0];
    }

    /** Which way this footprint lies from a cell just outside it; a cell off a corner answers with one of its two ways. */
    public Direction toward(int x, int z) {
        for (Direction d : Direction.Plane.HORIZONTAL) if (has(x + d.getStepX(), z + d.getStepZ())) return d;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            Direction side = d.getClockWise();
            if (has(x + d.getStepX() + side.getStepX(), z + d.getStepZ() + side.getStepZ())) return d;
        }
        return Direction.NORTH;
    }

    /** The straight faces, every side, in a fixed order. */
    public List<Run> runs() {
        List<Run> runs = new ArrayList<>();
        for (Direction out : Direction.Plane.HORIZONTAL) {
            Direction along = out.getClockWise();
            each((x, z) -> {
                if (!face(x, z, out) || face(x - along.getStepX(), z - along.getStepZ(), out)) return;
                int n = 0;
                while (face(x + along.getStepX() * n, z + along.getStepZ() * n, out)) n++;
                runs.add(new Run(x, z, out, along, n,
                    !has(x - along.getStepX(), z - along.getStepZ()),
                    !has(x + along.getStepX() * n, z + along.getStepZ() * n)));
            });
        }
        return runs;
    }

    private boolean face(int x, int z, Direction out) {
        return has(x, z) && !has(x + out.getStepX(), z + out.getStepZ());
    }

    /** The same cells in no larger a frame than they need, so the measures of a footprint are its own. */
    private Shape tight() {
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        each((x, z) -> {
            b[0] = Math.min(b[0], x); b[1] = Math.min(b[1], z);
            b[2] = Math.max(b[2], x); b[3] = Math.max(b[3], z);
        });
        if (b[2] < b[0]) return blank(minX, minZ, 1, 1);
        Shape out = blank(b[0], b[1], b[2] - b[0] + 1, b[3] - b[1] + 1);
        each((x, z) -> out.put(x, z, true));
        return out;
    }

    private static Shape blank(int x, int z, int w, int d) {
        return new Shape(x, z, Math.max(1, w), Math.max(1, d), new boolean[Math.max(1, w) * Math.max(1, d)]);
    }

    private void put(int x, int z, boolean value) {
        in[(x - minX) * depth + z - minZ] = value;
    }
}
