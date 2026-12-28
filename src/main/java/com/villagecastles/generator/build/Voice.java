package com.villagecastles.generator.build;

import com.villagecastles.generator.ancient.CastlePalette;
import com.villagecastles.generator.ancient.Erode;
import net.minecraft.world.level.block.state.BlockState;

/** A people's way of building: which stone goes at the foot, in the wall, round an opening, on the roof. */
public interface Voice extends CastlePalette {

    /** The wall itself, {@code up} of the way from its foot (0) to its top (1). */
    BlockState wall(int x, int y, int z, double up);

    /** What stands in the ground and takes the weather. */
    BlockState foot(int x, int y, int z);

    Stone footStone();

    /** Quoins, string courses, surrounds, corbels: the stone that draws the lines. */
    Stone trimStone();

    /** The parapet and its merlons. */
    Stone crownStone();

    Stone roofStone();

    /** The plainer roof, for the buildings under the great ones. */
    Stone slateStone();

    /** Whether the top storey of a tower or a house is timber, hung out over the stone below it. */
    default boolean timbered() { return false; }

    /** What fills a timber frame, and the post that makes one. */
    default BlockState infill(int x, int y, int z) { return wall(x, y, z, 0.8); }

    /** Glass, bars, or nothing: what fills a window. */
    BlockState pane();

    /** An open yard's ground. */
    BlockState yard(int x, int z);

    /** The trodden way between doors. */
    BlockState path(int x, int z);

    /** A door on its hinges, for a people that still shuts them. */
    default BlockState leaf() { return net.minecraft.world.level.block.Blocks.OAK_DOOR.defaultBlockState(); }

    /** A post thin enough to stand a table on. */
    default BlockState railing() { return parapet(); }

    /** A fire on the floor. */
    default BlockState hearth() { return net.minecraft.world.level.block.Blocks.SOUL_CAMPFIRE.defaultBlockState(); }

    /** What hangs in a gate. */
    default BlockState grate() {
        return net.minecraft.world.level.block.Blocks.IRON_BARS.defaultBlockState();
    }

    /** A timber laid along an axis. */
    default BlockState beamAlong(net.minecraft.core.Direction.Axis axis) {
        return Mason.log(beam(), axis);
    }

    /** What a people hangs on its gate, if it hangs anything. */
    default void standard(Mason mason, int x, int y, int z, net.minecraft.core.Direction out) {}

    /** Smooth noise in 0..1 over blobs about {@code size} across, the same from every chunk. */
    default double blotch(int x, int y, int z, int size, int salt) {
        double fx = (double) x / size, fy = (double) y / size, fz = (double) z / size;
        int x0 = (int) Math.floor(fx), y0 = (int) Math.floor(fy), z0 = (int) Math.floor(fz);
        double tx = ease(fx - x0), ty = ease(fy - y0), tz = ease(fz - z0);
        double sum = 0;
        for (int i = 0; i < 8; i++) {
            int dx = i & 1, dy = i >> 1 & 1, dz = i >> 2;
            double weight = (dx == 0 ? 1 - tx : tx) * (dy == 0 ? 1 - ty : ty) * (dz == 0 ? 1 - tz : tz);
            sum += weight * unit(x0 + dx, y0 + dy, z0 + dz, salt);
        }
        return sum;
    }

    /** A fixed roll in 0..1 for one block. */
    default double unit(int x, int y, int z, int salt) {
        return (Erode.hash(seed() + salt * 7919L, x, y, z) & 0xFFFF) / 65536.0;
    }

    private static double ease(double t) {
        return t * t * (3 - 2 * t);
    }
}
