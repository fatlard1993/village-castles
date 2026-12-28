package com.villagecastles.generator.build;

import com.villagecastles.generator.ancient.AncientCastleDesigner;
import com.villagecastles.generator.ancient.AncientPalette;
import com.villagecastles.generator.ancient.AncientRooms;
import com.villagecastles.generator.ancient.Condition;
import com.villagecastles.generator.ancient.HeightField;
import com.villagecastles.generator.ancient.LandformSurvey;
import com.villagecastles.generator.ancient.Plan;
import com.villagecastles.generator.build.Shape.Run;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/**
 * The ridge gate: a great gatehouse with the road running through it, and from either side of its hall a wall walk
 * that climbs and drops with the ridge to a tower at each end.
 */
public final class BarrierGenerator {

    private static final int HALF = 8, DEEP = 6, STOREY = 7, END = 24, TOWER = 4;

    private final Mason mason;
    private final Voice v;
    private final int cx, cz, level;
    private final Direction front, right;
    private final List<Ruin.Weak> weak = new ArrayList<>();

    private BarrierGenerator(Mason mason, int cx, int cz, Direction front) {
        this.mason = mason;
        this.v = mason.voice;
        this.cx = cx;
        this.cz = cz;
        this.front = front;
        this.right = front.getClockWise();
        this.level = mason.groundUnder(span(-HALF, HALF, -DEEP, DEEP), 0.6);
    }

    /** Measured along the ridge and across it, the front being up. */
    private int x(int a, int b) { return cx + right.getStepX() * a + front.getStepX() * b; }
    private int z(int a, int b) { return cz + right.getStepZ() * a + front.getStepZ() * b; }
    private Shape span(int a0, int a1, int b0, int b1) { return Shape.rect(x(a0, b0), z(a0, b0), x(a1, b1), z(a1, b1)); }
    private void set(int a, int y, int b, net.minecraft.world.level.block.state.BlockState state) { mason.set(x(a, b), y, z(a, b), state); }

    public static void draw(Plan plan, LandformSurvey.Site site, HeightField land, AncientPalette palette,
                            Condition condition, RandomSource random) {
        AncientVoice voice = new AncientVoice(palette);
        Mason mason = new Mason(plan, land, voice);
        BarrierGenerator b = new BarrierGenerator(mason, site.anchor().getX(), site.anchor().getZ(), site.facing());
        int spired = random.nextBoolean() ? 1 : -1;
        for (int side = -1; side <= 1; side += 2) b.arm(side, side == spired);
        b.gatehouse();

        // The dead lie along the spine, under whichever arm has more hill over it.
        int deep = b.ground(END) >= b.ground(-END) ? 1 : -1;
        Direction into = deep > 0 ? b.right : b.right.getOpposite();
        int under = b.level - STOREY;
        AncientRooms.crypt(plan, new BlockPos(b.x(deep * HALF, 0), under + 1, b.z(deep * HALF, 0)), into, 8, voice, random,
            AncientCastleDesigner.alcoveTable(condition), AncientCastleDesigner.garrison(palette), true);
        plan.chest(new BlockPos(b.x(6, -3), b.level + 1, b.z(6, -3)), b.right.getOpposite(), AncientCastleDesigner.hallTable(condition));

        Ruin.apply(plan, land, voice, b.weak, b.level, mason.kept, random);
        int digs = condition.minDigs + (condition.maxDigs > condition.minDigs ? random.nextInt(condition.maxDigs - condition.minDigs + 1) : 0);
        for (int tries = 0; digs > 0 && tries < 200; tries++) {
            int a = random.nextInt(33) - 16, out = (random.nextBoolean() ? 1 : -1) * (5 + random.nextInt(6));
            boolean rare = random.nextInt(10) < 3;
            int x = b.x(a, out), z = b.z(a, out), y = land.surfaceY(x, z);
            if (Math.abs(a) < 11 || land.waterDepth(x, z) > 0 || plan.get(new BlockPos(x, y, z)) != null || plan.get(new BlockPos(x, y + 1, z)) != null) continue;
            plan.dig(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.SUSPICIOUS_GRAVEL.defaultBlockState(), rare
                ? net.minecraft.world.level.storage.loot.BuiltInLootTables.TRAIL_RUINS_ARCHAEOLOGY_RARE
                : net.minecraft.world.level.storage.loot.BuiltInLootTables.TRAIL_RUINS_ARCHAEOLOGY_COMMON);
            digs--;
        }
        Settle.joints(plan);
    }

    private int ground(int a) { return mason.groundUnder(span(a - 3, a + 3, -3, 3), 0.6); }

    /** One side: the tower at the end, and the wall whose walk joins the tower's upper room to the hall's floor. */
    private void arm(int side, boolean spired) {
        int hall = level + STOREY, own = ground(side * END);
        int walk = Math.clamp(own + STOREY, hall - 9, hall + 9), foot = Math.min(own, walk - 5), top = walk + STOREY;
        int from = HALF + 1, to = END - TOWER - 1;
        for (int a = from; a <= to; a++) {
            int h = hall + Math.round((float) (walk - hall) * (a - from + 1) / (to - from + 2));
            int before = hall + Math.round((float) (walk - hall) * (a - from) / (to - from + 2));
            for (int b = -2; b <= 2; b++) {
                int x = x(side * a, b), z = z(side * a, b), ground = mason.land.surfaceY(x, z);
                for (int y = Math.min(ground - 4, h - 3); y < h; y++) mason.set(x, y, z, y <= ground + 2 ? v.foot(x, y, z) : v.wall(x, y, z, 0.5));
                boolean edge = Math.abs(b) == 2;
                mason.set(x, h, z, edge ? v.trimStone().block() : v.path(x, z));
                for (int up = 1; up <= 4; up++) mason.set(x, h + up, z, Mason.AIR);
                if (edge) {
                    mason.set(x, h + 1, z, v.crownStone().block());
                    if ((a - from) % 3 != 2) mason.set(x, h + 2, z, v.crownStone().block());
                    if ((a - from) % 3 != 2) mason.set(x, h + 3, z, v.trimStone().slab());
                }
            }
            Direction out = side > 0 ? right : right.getOpposite();
            if (h > before) for (int b = -1; b <= 1; b++) set(side * a, h, b, v.footStone().step(out));
            if (h < before) for (int b = -1; b <= 1; b++) set(side * a, h + 1, b, v.footStone().step(out.getOpposite()));
        }
        Shape wall = span(side * from, side * to, -2, 2);
        for (Run run : wall.runs()) if (run.out().getAxis() == front.getAxis()) {
            for (int u : new int[] {2, 3, 8, 9}) {
                int x = run.x(u, 1), z = run.z(u, 1), lip = Math.min(hall, walk) - 2;
                for (int y = mason.land.surfaceY(x, z) - 3; y < lip; y++) mason.set(x, y, z, y > lip - 3 ? v.trimStone().block() : v.foot(x, y, z));
                mason.set(x, lip, z, v.trimStone().step(run.out().getOpposite()));
            }
        }
        weak.add(new Ruin.Weak(x(side * 14, 0), z(side * 14, 0), mason.land.surfaceY(x(side * 14, 0), z(side * 14, 0)), STOREY));

        int tx = x(side * END, 0), tz = z(side * END, 0);
        Shape shape = Shape.square(tx, tz, TOWER), inside = shape.shrink(1);
        shape.each((x, z) -> {
            for (int y = Math.min(mason.land.surfaceY(x, z) - 4, foot); y <= foot; y++) mason.set(x, y, z, v.foot(x, y, z));
        });
        mason.wall(shape, 1, foot + 1, top);
        mason.clear(inside, foot + 1, top + 2);
        int[] floors = {foot, walk, top};
        for (int f : floors) mason.floor(inside, f);
        mason.batter(shape, 3, foot + 1);
        mason.quoins(shape, foot + 1, top - 1);
        mason.string(shape, walk);
        mason.crown(shape, top, true);
        List<BlockPos> clear = new ArrayList<>();
        Direction home = side > 0 ? right.getOpposite() : right;
        for (Run run : shape.runs()) {
            int mid = run.length() / 2;
            if (run.out() == home) {
                mason.doorway(run, mid, walk, 1, 2, 1);
                clear.add(new BlockPos(run.x(mid, -1), walk, run.z(mid, -1)));
            } else {
                mason.loop(run, mid, walk + 2, 1);
                if (run.out() != front) continue;
                mason.doorway(run, mid, foot, 1, 2, 1);
                clear.add(new BlockPos(run.x(mid, -1), foot, run.z(mid, -1)));
            }
        }
        mason.climb(tx, tz, TOWER - 1, floors, clear);
        for (int f = 1; f < floors.length; f++) mason.set(tx, floors[f] - 1, tz, v.lantern());
        if (spired) {
            for (Run run : shape.runs()) for (int h = 1; h <= 3; h++) mason.set(run.x(0), top + h, run.z(0), v.trimStone().block());
            shape.each((x, z) -> mason.set(x, top + 4, z, v.beamAlong(Direction.Axis.X)));
            Roofs.spire(mason, shape.grow(1), top + 4, 2, v.roofStone());
            mason.set(tx, top + 3, tz, v.lantern());
        } else {
            mason.set(tx, top + 1, tz, v.crownStone().block());
            mason.set(tx, top + 2, tz, v.lantern());
        }
        weak.add(new Ruin.Weak(tx, tz, foot, top - foot));
    }

    private void gatehouse() {
        Shape shape = span(-HALF, HALF, -DEEP, DEEP), inside = shape.shrink(1);
        int under = level - STOREY, hall = level + STOREY, top = hall + STOREY;
        int[] floors = {under, level, hall, top};
        shape.each((x, z) -> {
            for (int y = Math.min(mason.land.surfaceY(x, z) - 4, under - 1); y <= level; y++) mason.set(x, y, z, v.foot(x, y, z));
        });
        mason.wall(shape, 1, level + 1, top);
        mason.clear(inside, under + 1, top + 2);
        for (int f : floors) mason.floor(inside, f);
        mason.crossing(inside, level);
        mason.batter(shape, 4, level + 1);
        mason.quoins(shape, level + 1, top - 1);
        mason.string(shape, hall);
        // The road is walled off from the rooms on either hand of it.
        for (int side = -1; side <= 1; side += 2) for (int b = -DEEP + 1; b < DEEP; b++) for (int y = level + 1; y < hall; y++) {
            set(side * 2, y, b, v.wall(x(side * 2, b), y, z(side * 2, b), 0.4));
        }
        mason.crown(shape, top, true);
        List<BlockPos> clear = new ArrayList<>();
        for (Run run : shape.runs()) {
            int mid = run.length() / 2;
            if (run.out().getAxis() == front.getAxis()) {
                mason.doorway(run, mid, level, 3, 5, 1);
                for (int w = -1; w <= 1; w++) for (int h = 4; h <= 5; h++) mason.set(run.x(mid + w), level + h, run.z(mid + w), v.grate());
                mason.window(run, mid, hall + 2, 3, 3, 1);
                for (int u : new int[] {mid - 5, mid + 5}) { mason.loop(run, u, level + 3, 1); mason.loop(run, u, hall + 2, 1); }
                for (int side = -1; side <= 1; side += 2) v.standard(mason, run.x(mid + side * 3, 1), level + 6, run.z(mid + side * 3, 1), run.out());
            } else {
                mason.doorway(run, mid, hall, 1, 2, 1);
                clear.add(new BlockPos(run.x(mid, -1), hall, run.z(mid, -1)));
            }
        }
        for (int b = -DEEP; b <= DEEP; b++) for (int a = -1; a <= 1; a++) set(a, level, b, v.path(x(a, b), z(a, b)));
        for (int side = -1; side <= 1; side += 2) for (int h = 1; h <= 3; h++) {
            set(side * 2, level + h, 0, h == 3 ? v.trimStone().block() : Mason.AIR);
            for (int b = -1; b <= 1; b += 2) set(side * 2, level + h, b, v.trimStone().block());
            if (h < 3) mason.kept.add(new BlockPos(x(side * 2, 0), level + h, z(side * 2, 0)));
        }
        clear.add(new BlockPos(x(-3, 0), level, z(-3, 0)));
        mason.climb(x(-5, 0), z(-5, 0), 2, floors, clear);

        // Undercroft: pillars, and the light that shows the way to the crypt.
        for (int a = 0; a <= 4; a += 4) for (int b = -3; b <= 3; b += 6) for (int y = under + 1; y < level; y++) set(a, y, b, v.monolith());
        Keep.hang(mason, x(2, 0), level - 1, z(2, 0), 2);
        // The guardroom, and the road's own lamp.
        set(0, hall - 1, 0, v.lantern());
        set(5, hall - 1, 0, v.lantern());
        set(-5, hall - 1, 0, v.lantern());
        for (int b = 2; b <= 4; b++) set(6, level + 1, b, v.slateStone().shelf());
        set(3, level + 1, 4, net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState());
        set(3, level + 1, -4, net.minecraft.world.level.block.Blocks.DECORATED_POT.defaultBlockState());
        // The hall over the road.
        for (int b = -1; b <= 1; b++) for (int a = 1; a <= 3; a++) set(a, hall, b, v.trimStone().block());
        set(2, hall + 1, 0, v.hearth());
        for (int a = 1; a <= 3; a++) { set(a, hall + 1, 3, v.slateStone().step(front)); set(a, hall + 1, -3, v.slateStone().step(front.getOpposite())); }
        for (int b = -4; b <= 4; b += 8) for (int a = -1; a <= 5; a += 6) for (int y = hall + 1; y < top; y++) set(a, y, b, v.monolith());
        for (int b = -3; b <= 3; b += 6) Keep.hang(mason, x(5, b), top - 1, z(5, b), 1);
        Keep.hang(mason, x(-1, 0), top - 1, z(-1, 0), 1);

        // A steep roof over the hall's end; the stair comes up on the open deck beside it.
        Shape house = span(-1, HALF - 2, -DEEP + 2, DEEP - 2);
        Direction door = right.getOpposite();
        for (Run run : house.runs()) for (int u = 0; u < run.length(); u++) for (int h = 1; h <= 3; h++) {
            boolean way = run.out() == door && Math.abs(u - run.length() / 2) <= 1 && h < 3;
            mason.set(run.x(u), top + h, run.z(u), way ? Mason.AIR : v.wall(run.x(u), top + h, run.z(u), 1));
        }
        Roofs.gable(mason, house, top + 3, right.getAxis() == Direction.Axis.X, v.roofStone(), v.trimStone(), at -> v.wall(at[0], at[1], at[2], 1));
        set(3, top + 1, 0, v.monolith());
        set(3, top + 2, 0, v.lantern());
        for (int a = -HALF; a <= HALF; a += 2 * HALF) for (int b = -DEEP; b <= DEEP; b += 2 * DEEP) weak.add(new Ruin.Weak(x(a, b), z(a, b), level, top - level));
    }
}
