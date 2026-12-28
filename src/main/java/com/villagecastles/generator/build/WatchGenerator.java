package com.villagecastles.generator.build;

import com.villagecastles.generator.ancient.HeightField;
import com.villagecastles.generator.ancient.Plan;
import com.villagecastles.generator.build.Shape.Run;
import com.villagecastles.generator.kit.KitFurnish;
import com.villagecastles.generator.villager.VillagerPalette;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

import java.util.ArrayList;
import java.util.List;

/**
 * The watch keep: one tower-house, stone below and a timber lookout hung out over it under a steep roof, in a yard
 * with a low wall. Two people live here and one of them is always looking out of a window.
 */
public final class WatchGenerator {

    private static final int HALF = 4, YARD = 7;

    private WatchGenerator() {}

    public static void draw(Plan plan, BlockPos anchor, Direction front, HeightField land, VillagerPalette palette, RandomSource random) {
        VillagerVoice voice = new VillagerVoice(palette);
        Mason mason = new Mason(plan, land, voice);
        int cx = anchor.getX(), cz = anchor.getZ();
        int level = mason.groundUnder(Shape.square(cx, cz, HALF), 0.6);
        Shape shape = Shape.square(cx, cz, HALF), inside = shape.shrink(1), upper = shape.grow(1), yard = Shape.square(cx, cz, YARD);
        int[] floors = {level, level + 6, level + 11 + random.nextInt(2)};
        int eave = floors[2] + 5;

        yard(mason, yard, shape, front, level);
        mason.footing(shape, level);
        mason.wall(shape, 1, level + 1, floors[2]);
        mason.clear(inside, level + 1, eave + 1);
        for (int f : floors) mason.floor(inside, f);
        mason.batter(shape, 3, level + 1);
        mason.quoins(shape, level + 1, floors[2] - 1);
        mason.string(shape, floors[1]);
        mason.jetty(shape, upper, floors[2]);
        mason.clear(upper.shrink(1), floors[2] + 1, eave);
        shape.minus(inside).each((x, z) -> mason.set(x, floors[2], z, voice.floorAt(x, floors[2], z)));
        mason.frame(upper, floors[2] + 1, eave, 4, true);

        List<BlockPos> clear = new ArrayList<>();
        for (Run run : shape.runs()) {
            int mid = run.length() / 2;
            if (run.out() == front) {
                Halls.hang(mason, run, mid, level);
                clear.add(new BlockPos(run.x(mid, -1), level, run.z(mid, -1)));
                clear.add(new BlockPos(run.x(mid - 1, -1), level, run.z(mid - 1, -1)));
                voice.standard(mason, run.x(mid, 1), floors[1] + 3, run.z(mid, 1), front);
            } else mason.loop(run, mid, level + 3, 1);
            for (int off : run.out() == front ? new int[] {-2, 2} : new int[] {0}) mason.window(run, mid + off, floors[1] + 2, 1, 2, 1);
        }
        mason.climb(cx, cz, HALF - 1, floors, clear);
        int tip = Roofs.spire(mason, upper, eave + 1, 2, voice.roofStone());
        for (int b = -HALF; b <= HALF; b++) {
            boolean x = front.getAxis() == Direction.Axis.Z;
            mason.set(x ? cx : cx + b, eave, x ? cz + b : cz, voice.beamAlong(x ? Direction.Axis.Z : Direction.Axis.X));
        }
        furnish(mason, voice, cx, cz, front, floors, eave);
        Settle.joints(plan);
    }

    /** A wall to lean on rather than to hold: waist high, posts where it turns, open at the gate. */
    private static void yard(Mason mason, Shape yard, Shape house, Direction front, int level) {
        Voice v = mason.voice;
        yard.minus(house).each((x, z) -> {
            int ground = mason.land.surfaceY(x, z);
            if (Math.abs(ground - level) <= 1) return;
            // Only as much earth is moved as it takes to walk round the house.
            for (int y = Math.min(level - 1, ground - 1); y < level; y++) mason.set(x, y, z, Blocks.DIRT.defaultBlockState());
            mason.set(x, level, z, v.yard(x, z));
            for (int y = level + 1; y <= Math.max(ground + 2, level + 3); y++) mason.set(x, y, z, Mason.AIR);
        });
        for (Run run : yard.runs()) {
            int mid = run.length() / 2;
            for (int u = 0; u < run.length(); u++) {
                int x = run.x(u), z = run.z(u), ground = mason.land.surfaceY(x, z);
                int foot = Math.abs(ground - level) <= 1 ? ground : level;
                boolean gate = run.out() == front && Math.abs(u - mid) <= 1, post = run.fromEnds(u) == 0 || run.out() == front && Math.abs(u - mid) == 2;
                for (int y = Math.min(ground, foot) - 2; y <= foot; y++) mason.set(x, y, z, gate && y == foot ? v.path(x, z) : v.foot(x, y, z));
                if (gate) { for (int h = 1; h <= 3; h++) mason.set(x, foot + h, z, Mason.AIR); continue; }
                mason.set(x, foot + 1, z, v.foot(x, foot + 1, z));
                mason.set(x, foot + 2, z, post ? v.trimStone().block() : v.footStone().slab());
                if (post) mason.set(x, foot + 3, z, v.lantern());
            }
            if (run.out() == front) mason.steps(run, mid, Math.abs(mason.land.surfaceY(run.x(mid), run.z(mid)) - level) <= 1 ? mason.land.surfaceY(run.x(mid), run.z(mid)) : level, 3);
        }
    }

    private static void furnish(Mason mason, VillagerVoice voice, int cx, int cz, Direction front, int[] floors, int eave) {
        VillagerPalette p = voice.palette();
        Plan plan = mason.plan;
        Direction back = front.getOpposite(), right = front.getClockWise();
        java.util.function.BiFunction<Integer, Integer, BlockPos> at = (a, b) -> new BlockPos(
            cx + right.getStepX() * a + back.getStepX() * b, 0, cz + right.getStepZ() * a + back.getStepZ() * b);
        // The stair keeps the walls, so each room is what stands in the middle of it.
        Shape.square(cx, cz, 1).each((x, z) -> mason.set(x, floors[0] + 1, z, p.carpet()));
        put(mason, at.apply(-2, 2), floors[0] + 1, Blocks.SMITHING_TABLE);
        put(mason, at.apply(-1, 2), floors[0] + 1, Blocks.BARREL);
        plan.chest(at.apply(1, 2).atY(floors[0] + 1), front, BuiltInLootTables.VILLAGE_WEAPONSMITH);
        KitFurnish.table(plan, at.apply(-1, 0).atY(floors[1]), right, 2, p.fence(), voice.slateStone().half().defaultBlockState());
        KitFurnish.chair(plan, at.apply(1, 0).atY(floors[1]), right, p.biome().woodStairs.defaultBlockState());
        put(mason, at.apply(-1, 2), floors[1] + 1, Blocks.BOOKSHELF);
        put(mason, at.apply(0, 2), floors[1] + 1, Blocks.FLETCHING_TABLE);
        for (int a : new int[] {-1, 1}) KitFurnish.bed(plan, at.apply(a, 0).atY(floors[2]), back, p.bed());
        mason.set(cx, floors[1] - 1, cz, p.lantern());
        mason.set(cx, floors[2] - 1, cz, p.lantern());
        mason.set(cx, eave - 1, cz, p.lantern());
    }

    private static void put(Mason mason, BlockPos at, int y, Block block) {
        mason.set(at.getX(), y, at.getZ(), block.defaultBlockState());
    }
}
