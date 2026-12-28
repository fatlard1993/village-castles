package com.villagecastles.generator.build;

import com.villagecastles.generator.ancient.Plan;
import com.villagecastles.generator.build.Shape.Run;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

/** The buildings that stand in a court under roofs of their own. */
final class Halls {

    private Halls() {}

    /** A room measured along its own length: d from the middle toward the far end, a across. */
    record Room(Shape shape, Direction end, Direction across, int length, int half, Run door) {
        int x(int d, int a) { return shape.midX() + end.getStepX() * d + across.getStepX() * a; }
        int z(int d, int a) { return shape.midZ() + end.getStepZ() * d + across.getStepZ() * a; }
        boolean nearDoor(int x, int z, int reach) {
            if (door == null) return false;
            int m = door.length() / 2;
            return Math.max(Math.abs(x - door.x(m)), Math.abs(z - door.z(m))) <= reach;
        }
    }

    /** Four walls and a pitched roof: all stone, or stone to the sill and timber over it. */
    static Room shell(Ward ward, Ward.Plot plot, int height, int bay, Stone roof) {
        Mason m = ward.mason;
        int level = ward.level, eave = level + height;
        boolean timber = m.voice.timbered();
        Shape shape = plot.shape();
        Run door = plot.door();
        Shape inside = shape.shrink(1);
        m.footing(shape, level);
        m.wall(shape, 1, level + 1, eave);
        m.clear(inside, level + 1, eave + 1);
        m.floor(inside, level);
        if (timber) {
            for (int y = level + 1; y <= level + 2; y++) { int yy = y; shape.minus(inside).each((x, z) -> m.set(x, yy, z, m.voice.foot(x, yy, z))); }
            m.frame(shape, level + 3, eave, 4, true);
        } else {
            m.quoins(shape, level + 1, eave);
            m.string(shape, eave);
            for (Run run : shape.runs()) for (int u : Mason.bayMiddles(run, bay)) {
                if (run.equals(door) && Math.abs(u - run.length() / 2) < 3) continue;
                if (ward.court.has(run.x(u, 1), run.z(u, 1))) m.window(run, u, level + 3, 1, 3, 1);
            }
        }
        boolean alongX = shape.maxX() - shape.minX() > shape.maxZ() - shape.minZ();
        Roofs.gable(m, shape, eave, alongX, roof, timber ? roof : m.voice.trimStone(), at -> m.voice.infill(at[0], at[1], at[2]));
        if (door != null) {
            int mid = door.length() / 2;
            if (timber) hang(m, door, mid, level);
            else m.doorway(door, mid, level, 3, 4, 1);
            int[] gate = ward.gateInside();
            ward.path(door.x(mid, 2), door.z(mid, 2), gate[0], gate[1]);
        }
        // The far end is the one across from a door in either end, or else the one farther from the gate.
        Direction run = alongX ? Direction.EAST : Direction.SOUTH;
        int[] gate = ward.gateInside();
        int near = alongX ? gate[0] - shape.midX() : gate[1] - shape.midZ();
        Direction end = door.out().getAxis() == run.getAxis() ? door.out().getOpposite() : near > 0 ? run.getOpposite() : run;
        int length = (alongX ? inside.maxX() - inside.minX() : inside.maxZ() - inside.minZ()) / 2;
        int half = (alongX ? inside.maxZ() - inside.minZ() : inside.maxX() - inside.minX()) / 2;
        return new Room(shape, end, end.getClockWise(), length, half, door);
    }

    /** A pair of real doors in a timbered frame, with a hood over them. */
    static void hang(Mason m, Run face, int mid, int level) {
        BlockState post = Mason.log(m.voice.beam(), Direction.Axis.Y);
        m.doorway(face, mid, level, 2, 2, 1);
        for (int h = 1; h <= 3; h++) for (int u : new int[] {mid - 2, mid + 1}) m.set(face.x(u), level + h, face.z(u), post);
        for (int u = mid - 1; u <= mid; u++) m.set(face.x(u), level + 3, face.z(u), Mason.log(m.voice.beam(), face.along().getAxis()));
        for (int u = mid - 2; u <= mid + 1; u++) m.set(face.x(u, 1), level + 4, face.z(u, 1), m.voice.slateStone().step(face.out().getOpposite()));
        // The pair hangs left to right as someone walking in sees it.
        Direction in = face.out().getOpposite();
        int left = face.along() == in.getClockWise() ? mid - 1 : mid;
        com.villagecastles.generator.kit.KitOpenings.door(m.plan, new BlockPos(face.x(left), level + 1, face.z(left)), in, m.voice.leaf(), null, null, true);
    }

    /** The great hall: pillars down both sides, a dais across the far end, the castle's chest upon it. */
    static Room great(Ward ward, Ward.Plot plot, Plan plan, ResourceKey<LootTable> table) {
        Mason m = ward.mason;
        Voice v = m.voice;
        int level = ward.level;
        Room r = shell(ward, plot, v.timbered() ? 6 : 7, 5, v.timbered() ? v.slateStone() : v.roofStone());
        int eave = level + (v.timbered() ? 6 : 7);
        for (int d = r.length - 2; d <= r.length; d++) for (int a = -r.half; a <= r.half; a++) {
            m.set(r.x(d, a), level + 1, r.z(d, a), d == r.length - 2 ? v.trimStone().step(r.end) : v.trimStone().block());
        }
        // Trusses: a tie across the hall at every other bay, a post at each end of it, a light hung from the middle.
        for (int d = -r.length + 2; d <= r.length - 3; d += 4) {
            for (int a = -r.half; a <= r.half; a++) m.set(r.x(d, a), eave, r.z(d, a), v.beamAlong(r.across.getAxis()));
            for (int s = -1; s <= 1; s += 2) {
                int a = s * r.half;
                if (r.nearDoor(r.x(d, a), r.z(d, a), 2)) continue;
                for (int y = level + 1; y < eave; y++) m.set(r.x(d, a), y, r.z(d, a), v.timbered() ? Mason.log(v.beam(), Direction.Axis.Y) : v.monolith());
                m.set(r.x(d, a - s), eave - 1, r.z(d, a - s), (v.timbered() ? v.slateStone() : v.trimStone()).corbel(s > 0 ? r.across : r.across.getOpposite()));
            }
            m.set(r.x(d, 0), eave - 1, r.z(d, 0), v.lantern());
        }
        m.set(r.x(r.length, 0), level + 2, r.z(r.length, 0), v.slateStone().step(r.end));
        plan.chest(new BlockPos(r.x(r.length, -2), level + 2, r.z(r.length, -2)), r.end.getOpposite(), table);
        plan.model(new BlockPos(r.x(r.length, 2), level + 2, r.z(r.length, 2)), null);
        // The long table, kept clear of the door.
        for (int d = -r.length + 3; d <= r.length - 5; d++) {
            m.set(r.x(d, 0), level + 1, r.z(d, 0), v.railing());
            m.set(r.x(d, 0), level + 2, r.z(d, 0), v.slateStone().shelf());
            for (int s = -1; s <= 1; s += 2) {
                if (d % 2 != 0 || r.nearDoor(r.x(d, 2 * s), r.z(d, 2 * s), 1)) continue;
                m.set(r.x(d, s), level + 1, r.z(d, s), v.slateStone().step(s > 0 ? r.across : r.across.getOpposite()));
            }
        }
        return r;
    }

    /** A place of quiet: benches down both sides of a way, a stone at the end of it with lights on it. */
    static void chapel(Ward ward, Ward.Plot plot) {
        Mason m = ward.mason;
        Voice v = m.voice;
        int level = ward.level;
        Room r = shell(ward, plot, 6, 4, v.slateStone());
        for (int a = -1; a <= 1; a++) m.set(r.x(r.length, a), level + 1, r.z(r.length, a), v.trimStone().block());
        for (int a = -1; a <= 1; a += 2) m.set(r.x(r.length, a), level + 2, r.z(r.length, a), v.lantern());
        m.set(r.x(r.length, 0), level + 2, r.z(r.length, 0), v.monolith());
        for (int d = -r.length; d <= r.length; d++) {
            m.set(r.x(d, 0), level, r.z(d, 0), v.trimStone().block());
            if (d < -r.length + 2 || d > r.length - 3 || (d - r.length) % 2 != 0) continue;
            for (int a = -r.half; a <= r.half; a++) {
                if (Math.abs(a) < 2 || r.nearDoor(r.x(d, a), r.z(d, a), 2)) continue;
                m.set(r.x(d, a), level + 1, r.z(d, a), v.slateStone().step(r.end.getOpposite()));
            }
        }
    }

    /** An open-fronted shed on posts: a smithy, or a stable with hay in it. */
    static void leanTo(Ward ward, Ward.Plot plot, int kind, RandomSource random) {
        Mason m = ward.mason;
        Voice v = m.voice;
        int level = ward.level;
        Shape shape = plot.shape();
        shape.each((x, z) -> m.set(x, level, z, v.path(x, z)));
        m.clear(shape, level + 1, level + 4);
        boolean alongX = shape.maxX() - shape.minX() > shape.maxZ() - shape.minZ();
        Run open = plot.door();
        for (Run run : shape.runs()) for (int u = 0; u < run.length(); u++) {
            boolean post = run.fromEnds(u) == 0 || run.length() > 6 && u == run.length() / 2;
            if (run.out() == open.out().getOpposite()) {
                for (int h = 1; h <= 3; h++) m.set(run.x(u), level + h, run.z(u), h == 1 ? v.foot(run.x(u), level + h, run.z(u)) : v.infill(run.x(u), level + h, run.z(u)));
            }
            if (post) for (int h = 1; h <= 3; h++) m.set(run.x(u), level + h, run.z(u), Mason.log(v.beam(), Direction.Axis.Y));
        }
        shape.minus(shape.shrink(1)).each((x, z) -> m.set(x, level + 4, z, v.beamAlong(alongX ? Direction.Axis.X : Direction.Axis.Z)));
        Roofs.gable(m, shape, level + 4, alongX, v.slateStone(), v.slateStone(), at -> v.infill(at[0], at[1], at[2]));
        Direction back = open.out().getOpposite();
        Run wall = null;
        for (Run run : shape.shrink(1).runs()) if (run.out() == back) wall = run;
        if (wall == null) return;
        Block[] smith = {Blocks.SMITHING_TABLE, Blocks.ANVIL, null, Blocks.GRINDSTONE, Blocks.BARREL, Blocks.CAULDRON};
        Block[] stable = {Blocks.HAY_BLOCK, Blocks.HAY_BLOCK, null, null, Blocks.COMPOSTER, Blocks.HAY_BLOCK};
        for (int u = 0; u < wall.length(); u++) {
            Block b = (kind == 0 ? smith : stable)[Math.min(u, 5)];
            if (b == null || !v.condition().intact() && random.nextBoolean()) continue;
            BlockState s = b.defaultBlockState();
            if (b == Blocks.GRINDSTONE) s = s.setValue(net.minecraft.world.level.block.GrindstoneBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR);
            m.set(wall.x(u), level + 1, wall.z(u), s);
        }
        if (kind == 0) m.set(shape.midX(), level + 1, shape.midZ(), v.hearth());
        m.set(shape.midX() + back.getStepX(), level + 3, shape.midZ() + back.getStepZ(), v.infill(0, 0, 0));
        m.set(shape.midX() + back.getStepX(), level + 3, shape.midZ() + back.getStepZ(), v.lantern());
    }
}
