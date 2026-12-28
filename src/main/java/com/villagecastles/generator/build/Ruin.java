package com.villagecastles.generator.build;

import com.villagecastles.generator.ancient.Condition;
import com.villagecastles.generator.ancient.HeightField;
import com.villagecastles.generator.ancient.Plan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the years took. A castle falls in places, not everywhere at once: a breach opens where a wall gave way,
 * its stones lie in a heap under it, the roof is gone from one end of a hall and holds at the other. So the
 * castle is drawn whole and then broken, once, from its own seed, before any chunk takes its share.
 */
public final class Ruin {

    private Ruin() {}

    /** Somewhere a castle might give way: a place on its walls, how high it stands, the level its stones fall to. */
    public record Weak(int x, int z, int fallsTo, int stands) {}

    private record Breach(int x, int z, int floor, double radius) {
        double top(int px, int pz) {
            double d = Math.hypot(px - x, pz - z);
            return d > radius ? Integer.MAX_VALUE : floor + Math.pow(Math.max(0, d - radius * 0.35), 1.55) * 1.5;
        }
    }

    public static void apply(Plan plan, HeightField land, Voice voice, List<Weak> weak, int level, Set<BlockPos> kept, RandomSource random) {
        Condition condition = voice.condition();
        if (condition.intact()) return;
        boolean ruined = condition == Condition.RUINED;

        List<Weak> left = new ArrayList<>(weak);
        List<Breach> breaches = new ArrayList<>();
        int count = ruined ? 4 + random.nextInt(2) : 2;
        while (count-- > 0 && !left.isEmpty()) {
            Weak w = left.remove(random.nextInt(left.size()));
            double radius = ruined ? 6 + random.nextInt(4) : 4 + random.nextInt(3);
            breaches.add(new Breach(w.x(), w.z(), w.fallsTo() + 1 + (int) (w.stands() * random.nextFloat() * (ruined ? 0.3 : 0.55)), radius));
            left.removeIf(o -> Math.hypot(o.x() - w.x(), o.z() - w.z()) < 13);
        }

        BlockState roof = voice.roofStone().block();
        double bare = ruined ? 0.56 : 0.4, crumbs = ruined ? 0.6 : 0.42;
        Set<BlockPos> gone = new LinkedHashSet<>();
        for (Map.Entry<BlockPos, BlockState> entry : plan.blocks().entrySet()) {
            BlockPos pos = entry.getKey();
            if (entry.getValue().isAir() || pos.getY() <= level || kept.contains(pos)) continue;
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            boolean lost = false;
            for (Breach b : breaches) {
                double top = b.top(x, z);
                // Only near the break's own edge is it worth asking how ragged the edge is.
                lost |= y > top + 1.5 || y > top - 1.5 && y > top + voice.blotch(x, y, z, 2, 21) * 3 - 1.5;
            }
            boolean isRoof = entry.getValue().is(roof.getBlock()) || entry.getValue().is(voice.roofStone().stairs()) || entry.getValue().is(voice.roofStone().half());
            if (isRoof) lost |= voice.blotch(x, y / 3, z, 5, 22) < bare;
            // The highest courses go first: whatever has open sky on it, in patches.
            else if (!lost && bareTop(plan, pos)) lost = voice.blotch(x, y, z, 3, 23) < crumbs;
            if (lost) gone.add(pos);
        }
        for (BlockPos pos : gone) plan.set(pos, Mason.AIR);
        drop(plan, land, level);
        chip(plan, voice, gone);
        for (Breach b : breaches) heap(plan, land, voice, b, level, kept, random);
    }

    private static boolean bareTop(Plan plan, BlockPos pos) {
        for (int up = 1; up <= 2; up++) {
            BlockState over = plan.get(pos.above(up));
            if (over != null && !over.isAir()) return false;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState next = plan.get(pos.relative(side));
            if (next == null || next.isAir()) return true;
        }
        return false;
    }

    /** Whatever no longer stands on anything comes down. */
    private static void drop(Plan plan, HeightField land, int level) {
        int[] low = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE}, high = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (BlockPos pos : plan.blocks().keySet()) {
            low[0] = Math.min(low[0], pos.getX()); high[0] = Math.max(high[0], pos.getX());
            low[1] = Math.min(low[1], pos.getY()); high[1] = Math.max(high[1], pos.getY());
            low[2] = Math.min(low[2], pos.getZ()); high[2] = Math.max(high[2], pos.getZ());
        }
        // A box of cells one wider than the castle all round, so a step off any of them is still in the box.
        int stepZ = high[1] - low[1] + 3, stepX = stepZ * (high[2] - low[2] + 3);
        boolean[] stone = new boolean[stepX * (high[0] - low[0] + 3)];
        int[] next = new int[plan.blocks().size()];
        int waiting = 0;
        for (Map.Entry<BlockPos, BlockState> entry : plan.blocks().entrySet()) {
            if (entry.getValue().isAir()) continue;
            BlockPos pos = entry.getKey();
            int cell = cell(pos, low, stepX, stepZ);
            boolean stands = pos.getY() <= level || pos.getY() <= land.surfaceY(pos.getX(), pos.getZ());
            if (stands) next[waiting++] = cell;
            else stone[cell] = true;
        }
        int[] sides = {1, -1, stepZ, -stepZ, stepX, -stepX};
        while (waiting > 0) {
            int cell = next[--waiting];
            for (int side : sides) {
                if (!stone[cell + side]) continue;
                stone[cell + side] = false;
                next[waiting++] = cell + side;
            }
        }
        List<BlockPos> loose = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockState> entry : plan.blocks().entrySet()) {
            if (stone[cell(entry.getKey(), low, stepX, stepZ)]) loose.add(entry.getKey());
        }
        for (BlockPos pos : loose) plan.set(pos, Mason.AIR);
    }

    private static int cell(BlockPos pos, int[] low, int stepX, int stepZ) {
        return (pos.getX() - low[0] + 1) * stepX + (pos.getZ() - low[2] + 1) * stepZ + pos.getY() - low[1] + 1;
    }

    /** Broken edges are not square: some of the blocks left on top of a break lose a corner. */
    private static void chip(Plan plan, Voice voice, Set<BlockPos> gone) {
        for (BlockPos pos : gone) {
            BlockPos under = pos.below();
            BlockState state = plan.get(under);
            if (state == null || state.isAir() || !state.canOcclude() || state.getBlock() instanceof StairBlock) continue;
            double roll = voice.unit(under.getX(), under.getY(), under.getZ(), 24);
            Stone stone = roll < 0.5 ? voice.footStone() : voice.crownStone();
            if (roll % 0.5 < 0.13) plan.set(under, stone.slab());
            else if (roll % 0.5 < 0.27) plan.set(under, stone.step(Direction.from2DDataValue((int) (roll * 1000) & 3)));
        }
    }

    /** The fallen stones, heaped where they came down and thinning outward. */
    private static void heap(Plan plan, HeightField land, Voice voice, Breach b, int level, Set<BlockPos> kept, RandomSource random) {
        int reach = (int) b.radius() + 2;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int x = b.x() + dx, z = b.z() + dz;
                double high = (1 - Math.hypot(dx, dz) / reach) * 3.4 - 0.4 + (voice.blotch(x, 0, z, 2, 25) - 0.5) * 1.3;
                if (high < 0.3) continue;
                int y = b.floor() + 3;
                while (y > land.surfaceY(x, z) && open(plan, new BlockPos(x, y, z))) y--;
                if (y >= b.floor() + 3 || y < level - 12) continue;
                int whole = (int) high;
                if (kept.contains(new BlockPos(x, y, z)) || kept.contains(new BlockPos(x, y + 1, z))) continue;
                for (int h = 1; h <= whole; h++) plan.set(x, y + h, z, voice.rubble(random));
                if (high - whole > 0.45) plan.set(x, y + whole + 1, z, random.nextBoolean() ? voice.footStone().slab()
                    : voice.footStone().step(Direction.from2DDataValue(random.nextInt(4))));
            }
        }
    }

    private static boolean open(Plan plan, BlockPos pos) {
        BlockState state = plan.get(pos);
        return state == null || state.isAir();
    }
}
