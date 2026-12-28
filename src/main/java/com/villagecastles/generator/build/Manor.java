package com.villagecastles.generator.build;

import com.villagecastles.generator.build.Shape.Run;
import com.villagecastles.generator.kit.KitFurnish;
import com.villagecastles.generator.villager.VillagerPalette;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * The villagers' keep: two storeys of stone, a timber one hung out over them, and a steep roof with a chimney.
 * A kitchen, a map room, and a bedroom at the top with the best view in the castle.
 */
final class Manor {

    final Mason mason;
    final Shape shape;
    final int level;
    final Direction front;
    int[] door;

    Manor(Mason mason, Shape shape, int level, Direction front) {
        this.mason = mason;
        this.shape = shape;
        this.level = level;
        this.front = front;
    }

    void raise(VillagerVoice voice) {
        Voice v = voice;
        int cx = shape.midX(), cz = shape.midZ(), half = (shape.maxX() - shape.minX()) / 2;
        int[] floors = {level, level + 6, level + 11};
        int eave = floors[2] + 5;
        Shape inside = shape.shrink(1), upper = shape.grow(1);
        mason.footing(shape, level);
        mason.wall(shape, 1, level + 1, floors[2]);
        mason.clear(inside, level + 1, eave + 1);
        for (int f : floors) mason.floor(inside, f);
        mason.batter(shape, 3, level + 1);
        mason.quoins(shape, level + 1, floors[2] - 1);
        mason.string(shape, floors[1]);
        mason.jetty(shape, upper, floors[2]);
        mason.clear(upper.shrink(1), floors[2] + 1, eave);
        shape.minus(inside).each((x, z) -> mason.set(x, floors[2], z, v.floorAt(x, floors[2], z)));
        mason.frame(upper, floors[2] + 1, eave, 4, true);

        List<BlockPos> clear = new ArrayList<>();
        for (Run run : shape.runs()) {
            int mid = run.length() / 2;
            if (run.out() == front) {
                Halls.hang(mason, run, mid, level);
                door = new int[] {run.x(mid, 2), run.z(mid, 2)};
                clear.add(new BlockPos(run.x(mid, -1), level, run.z(mid, -1)));
                clear.add(new BlockPos(run.x(mid - 1, -1), level, run.z(mid - 1, -1)));
                for (int u : new int[] {mid - 5, mid + 3}) v.standard(mason, run.x(u, 1), level + 8, run.z(u, 1), front);
            }
            for (int off : new int[] {-3, 3}) {
                mason.window(run, mid + off, floors[1] + 2, 1, 2, 1);
                if (run.out() != front) mason.window(run, mid + off, level + 2, 1, 2, 1);
            }
        }
        mason.climb(cx, cz, half - 1, floors, clear);
        boolean alongX = front.getAxis() == Direction.Axis.Z;
        int ridge = Roofs.gable(mason, upper, eave, alongX, v.roofStone(), v.slateStone(), at -> v.infill(at[0], at[1], at[2]));
        // The loft is one with the bedroom under it: ties across, and the light hung from them.
        for (int a = -half; a <= half; a += half) {
            for (int b = -half - 1; b <= half + 1; b++) {
                int x = alongX ? cx + a : cx + b, z = alongX ? cz + b : cz + a;
                mason.set(x, eave, z, v.beamAlong(alongX ? Direction.Axis.Z : Direction.Axis.X));
            }
        }
        // A gable window in each end, over the ties.
        for (Run run : upper.runs()) {
            if ((run.out().getAxis() == Direction.Axis.X) != alongX) continue;
            int mid = run.length() / 2;
            for (int h = 2; h <= 4; h++) mason.set(run.x(mid), eave + h, run.z(mid), v.pane());
        }
        chimney(v, cx, cz, half, ridge);
        furnish(voice, cx, cz, half, floors, eave);
    }

    private void chimney(Voice v, int cx, int cz, int half, int ridge) {
        Direction back = front.getOpposite(), side = front.getClockWise();
        int x = cx + side.getStepX() * 3 + back.getStepX() * (half + 1), z = cz + side.getStepZ() * 3 + back.getStepZ() * (half + 1);
        // Outside the back wall, all the way down, as wide as it needs to be to look like it stands up.
        for (int s = -1; s <= 1; s++) for (int d = 0; d <= 1; d++) {
            int px = x + side.getStepX() * s + back.getStepX() * d, pz = z + side.getStepZ() * s + back.getStepZ() * d;
            for (int y = mason.land.surfaceY(px, pz) - 3; y <= ridge + 1; y++) {
                if (y > level + 13 && s != 0 && d == 1 && y % 5 == 0) continue;
                mason.set(px, y, pz, y < level + 4 ? v.foot(px, y, pz) : v.wall(px, y, pz, 0.6));
            }
            mason.set(px, ridge + 2, pz, s == 0 && d == 0 ? Blocks.CAMPFIRE.defaultBlockState() : v.trimStone().slab());
        }
    }

    private void furnish(VillagerVoice voice, int cx, int cz, int half, int[] floors, int eave) {
        VillagerPalette p = voice.palette();
        Direction back = front.getOpposite(), right = front.getClockWise();
        java.util.function.BiFunction<Integer, Integer, BlockPos> at = (a, b) -> new BlockPos(
            cx + right.getStepX() * a + back.getStepX() * b, 0, cz + right.getStepZ() * a + back.getStepZ() * b);
        // Kitchen: a table with chairs, a hearth of its own, stores.
        rug(p, cx, cz, floors[0] + 1, 2);
        BlockPos t = at.apply(-1, 0).atY(floors[0]);
        KitFurnish.table(mason.plan, t, right, 3, p.fence(), voice.slateStone().half().defaultBlockState());
        for (int a : new int[] {-1, 1}) {
            KitFurnish.chair(mason.plan, at.apply(a, -1).atY(floors[0]), back, p.biome().woodStairs.defaultBlockState());
            KitFurnish.chair(mason.plan, at.apply(a, 1).atY(floors[0]), front, p.biome().woodStairs.defaultBlockState());
        }
        put(at.apply(3, 3), floors[0] + 1, Blocks.SMITHING_TABLE);
        put(at.apply(-3, 3), floors[0] + 1, Blocks.BARREL);
        put(at.apply(-3, 3), floors[0] + 2, Blocks.BARREL);
        put(at.apply(-3, 2), floors[0] + 1, Blocks.CRAFTING_TABLE);
        BlockPos chest = at.apply(2, 3).atY(floors[0] + 1);
        mason.plan.chest(chest, front, net.minecraft.world.level.storage.loot.BuiltInLootTables.VILLAGE_WEAPONSMITH);
        light(p, cx, floors[1] - 1, cz);
        // Map room: shelves back to back, a table to read at.
        for (int a = -1; a <= 1; a++) for (int h = 1; h <= 2; h++) put(at.apply(a, 2), floors[1] + h, Blocks.BOOKSHELF);
        KitFurnish.table(mason.plan, at.apply(-1, -1).atY(floors[1]), right, 3, p.fence(), voice.slateStone().half().defaultBlockState());
        KitFurnish.chair(mason.plan, at.apply(0, 0).atY(floors[1]), front, p.biome().woodStairs.defaultBlockState());
        light(p, cx, floors[2] - 1, cz);
        // The bedroom.
        rug(p, cx, cz, floors[2] + 1, 2);
        for (int a : new int[] {-2, 2}) KitFurnish.bed(mason.plan, at.apply(a, 1).atY(floors[2]), back, p.bed());
        put(at.apply(0, 2), floors[2] + 1, Blocks.BOOKSHELF);
        mason.set(at.apply(0, 2).getX(), floors[2] + 2, at.apply(0, 2).getZ(), p.lantern());
        for (int a : new int[] {-half, half}) light(p, at.apply(a, 0).getX(), eave - 1, at.apply(a, 0).getZ());
        light(p, cx, eave - 1, cz);
    }

    private void light(VillagerPalette p, int x, int y, int z) {
        mason.set(x, y, z, p.lantern());
    }

    private void rug(VillagerPalette p, int cx, int cz, int y, int half) {
        Shape.square(cx, cz, half).each((x, z) -> mason.set(x, y, z, p.carpet()));
    }

    private void put(BlockPos at, int y, Block block) {
        BlockState state = block.defaultBlockState();
        mason.set(at.getX(), y, at.getZ(), state);
    }
}
