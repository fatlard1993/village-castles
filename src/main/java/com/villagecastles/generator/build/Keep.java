package com.villagecastles.generator.build;

import com.villagecastles.generator.ancient.AncientCastleDesigner;
import com.villagecastles.generator.ancient.Condition;
import com.villagecastles.generator.ancient.Geo;
import com.villagecastles.generator.build.Shape.Run;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * The great keep: a square mass with a turret at each corner, drawn in a stage two thirds of the way up, a
 * roof of its own inside its battlements. An undercroft, a hall, chambers and a gallery, one stair through all
 * of them to the roof.
 */
final class Keep {

    final Mason mason;
    final Shape shape;
    final int level, under;
    final Direction front;
    final List<Ruin.Weak> weak = new ArrayList<>();
    int[] door, cryptMouth;
    Direction cryptWay;

    Keep(Mason mason, Shape shape, int level, Direction front) {
        this.mason = mason;
        this.shape = shape;
        this.level = level;
        this.under = level - 7;
        this.front = front;
    }

    /** The five cells of the undercroft's wall the crypt opens through, looking the way it runs. */
    Run cryptRun() {
        Direction along = cryptWay.getClockWise();
        return new Run(cryptMouth[0] - along.getStepX() * 2, cryptMouth[1] - along.getStepZ() * 2, cryptWay, along, 5, false, false);
    }

    /** What each floor was for. The stair keeps the walls, so everything stands in the room and not round it. */
    private void rooms(int cx, int cz, int[] floors) {
        Voice v = mason.voice;
        Direction back = front.getOpposite(), right = front.getClockWise();
        BlockState trim = v.trimStone().block();
        java.util.function.BiFunction<Integer, Integer, int[]> at = (a, b) -> new int[] {
            cx + right.getStepX() * a + back.getStepX() * b, cz + right.getStepZ() * a + back.getStepZ() * b};
        // The hall: four pillars carrying the floor above, a throne on a dais, light hung between.
        for (int f = 1; f < 4; f++) {
            for (int a : new int[] {-4, 4}) for (int b : new int[] {-4, 4}) {
                int[] p = at.apply(a, b);
                for (int y = floors[f] + 1; y < floors[f + 1]; y++) mason.set(p[0], y, p[1], y == floors[f] + 1 || y == floors[f + 1] - 1 ? trim : v.monolith());
                for (Direction d : Direction.Plane.HORIZONTAL) mason.set(p[0] + d.getStepX(), floors[f + 1] - 1, p[1] + d.getStepZ(), v.trimStone().corbel(d.getOpposite()));
            }
            hang(cx, floors[f + 1] - 1, cz, f == 1 ? 3 : 1);
        }
        for (int a = -2; a <= 2; a++) for (int b = 2; b <= 4; b++) {
            int[] p = at.apply(a, b);
            mason.set(p[0], floors[1] + 1, p[1], b == 2 ? v.trimStone().step(back) : trim);
        }
        int[] throne = at.apply(0, 4);
        mason.set(throne[0], floors[1] + 2, throne[1], v.trimStone().step(back));
        for (int a : new int[] {-1, 1}) { int[] p = at.apply(a, 4); mason.set(p[0], floors[1] + 2, p[1], v.monolith()); mason.set(p[0], floors[1] + 3, p[1], v.lantern()); }
        for (int b = -4; b <= 1; b++) { int[] p = at.apply(0, b); mason.set(p[0], floors[1], p[1], trim); }
        // The library: two double-sided stacks and a reading table.
        for (int a : new int[] {-2, 2}) for (int b = -2; b <= 2; b++) for (int h = 1; h <= 3; h++) {
            int[] p = at.apply(a, b);
            mason.set(p[0], floors[2] + h, p[1], (v.unit(p[0], floors[2] + h, p[1], 31) < 0.7 ? Blocks.BOOKSHELF : Blocks.COBWEB).defaultBlockState());
        }
        int[] desk = at.apply(0, -3);
        mason.set(desk[0], floors[2] + 1, desk[1], Blocks.LECTERN.defaultBlockState());
        // The gallery under the roof: a lodestone's plinth of four pots about a cold fire.
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) { int[] p = at.apply(a, b); mason.set(p[0], floors[3] + 1, p[1], a == 0 && b == 0 ? trim : v.trimStone().slab()); }
        mason.set(cx, floors[3] + 2, cz, v.lantern());
        for (int a : new int[] {-3, 3}) for (int b : new int[] {-1, 1}) { int[] p = at.apply(a, b); mason.set(p[0], floors[3] + 1, p[1], Blocks.DECORATED_POT.defaultBlockState()); }
        // The undercroft: the strongroom at its middle, one way in, facing away from the crypt.
        Shape strong = Shape.square(cx, cz, 2);
        Direction way = cryptWay.getOpposite();
        for (int y = floors[0]; y < floors[1]; y++) { int yy = y; strong.each((x, z) -> mason.set(x, yy, z, yy == floors[0] ? v.dressed() : yy < floors[0] + 5 ? v.dressed() : v.monolith())); }
        Shape.square(cx, cz, 1).each((x, z) -> { for (int h = 1; h <= 3; h++) mason.set(x, floors[0] + h, z, Mason.AIR); });
        for (int h = 1; h <= 2; h++) mason.set(cx + way.getStepX() * 2, floors[0] + h, cz + way.getStepZ() * 2, Mason.AIR);
        mason.set(cx, floors[0] + 1, cz, v.monolith());
        mason.set(cx + way.getClockWise().getStepX() + cryptWay.getStepX(), floors[0] + 1, cz + way.getClockWise().getStepZ() + cryptWay.getStepZ(), v.lantern());
        mason.plan.chest(new BlockPos(cx, floors[0] + 2, cz), way, AncientCastleDesigner.TREASURY);
        for (int a : new int[] {-4, 4}) for (int b : new int[] {-4, 4}) {
            int[] p = at.apply(a, b);
            for (int y = floors[0] + 1; y < floors[1]; y++) mason.set(p[0], y, p[1], v.monolith());
            if (a == b) mason.set(p[0] - Integer.signum(cx - p[0]) * -1, floors[0] + 1, p[1], v.lantern());
        }
    }

    /** A lantern on a length of chain. */
    private void hang(int x, int y, int z, int links) {
        for (int i = 0; i < links; i++) mason.set(x, y - i, z, Blocks.IRON_CHAIN.defaultBlockState());
        mason.set(x, y - links, z, mason.voice.lantern());
    }

    void raise(Direction crypt) {
        int cx = shape.midX(), cz = shape.midZ();
        int[] floors = {under, level, level + 8, level + 15, level + 21};
        int top = floors[4];
        Shape turrets = null;
        for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) {
            Shape t = Shape.square(sx < 0 ? shape.minX() + 1 : shape.maxX() - 1, sz < 0 ? shape.minZ() + 1 : shape.maxZ() - 1, 2);
            turrets = turrets == null ? t : turrets.and(t);
        }
        Shape mass = shape.and(turrets);
        Shape inside = shape.shrink(2);

        mass.each((x, z) -> {
            int ground = mason.land.surfaceY(x, z);
            for (int y = Math.min(ground - 4, under - 1); y <= level; y++) mason.set(x, y, z, mason.voice.foot(x, y, z));
        });
        mass.minus(inside).each((x, z) -> {
            for (int y = level + 1; y <= top; y++) mason.set(x, y, z, mason.voice.wall(x, y, z, (double) (y - level) / (top - level)));
        });
        mason.clear(inside, under + 1, top + 2);
        for (int f : floors) mason.floor(inside, f);

        mason.batter(mass, 4, level + 2);
        mason.quoins(mass, level + 1, top - 1);
        for (int i = 2; i < 4; i++) mason.string(mass, floors[i]);
        mason.crown(mass, top, true);

        // Openings: loops low, windows tall where the rooms are worth lighting.
        Run entry = null;
        for (Run run : shape.runs()) {
            int mid = run.length() / 2;
            if (run.out() == front) entry = run;
            for (int off : new int[] {-3, 3}) {
                if (run.out() != front) mason.loop(run, mid + off, level + 3, 2);
                mason.window(run, mid + off, floors[2] + 2, 1, 3, 2);
            }
            mason.window(run, mid, floors[3] + 2, 3, 3, 2);
            if (run.out() == front) mason.window(run, mid, floors[2] + 2, 1, 3, 2);
        }
        int mid = entry.length() / 2;
        mason.doorway(entry, mid, level, 3, 4, 2);
        door = new int[] {entry.x(mid, 2), entry.z(mid, 2)};

        List<BlockPos> clear = new ArrayList<>();
        for (int w = -1; w <= 1; w++) clear.add(new BlockPos(entry.x(mid + w, -2), level, entry.z(mid + w, -2)));
        cryptWay = crypt;
        cryptMouth = new int[] {cx + cryptWay.getStepX() * 7, cz + cryptWay.getStepZ() * 7};
        for (int w = -1; w <= 1; w++) clear.add(new BlockPos(cx + cryptWay.getStepX() * 6 + cryptWay.getClockWise().getStepX() * w, under,
            cz + cryptWay.getStepZ() * 6 + cryptWay.getClockWise().getStepZ() * w));
        // Nor may it come out on the roof inside a turret.
        Shape blocked = turrets;
        inside.each((x, z) -> { if (blocked.has(x, z)) clear.add(new BlockPos(x, top, z)); });
        mason.climb(cx, cz, (inside.maxX() - inside.minX()) / 2, floors, clear);

        // Turrets go on up past the roof, and open at the top under a spire.
        for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) {
            Shape t = Shape.square(sx < 0 ? shape.minX() + 1 : shape.maxX() - 1, sz < 0 ? shape.minZ() + 1 : shape.maxZ() - 1, 2);
            int up = top + 5;
            for (int y = top + 1; y <= up; y++) { int yy = y; t.each((x, z) -> mason.set(x, yy, z, mason.voice.wall(x, yy, z, 0.8))); }
            mason.quoins(t, top + 1, up);
            for (Run run : t.runs()) {
                mason.set(run.x(2), top + 2, run.z(2), mason.voice.trimStone().block());
                mason.set(run.x(2), top + 3, run.z(2), mason.voice.trimStone().block());
            }
            for (Run run : t.grow(1).runs()) for (int u = 0; u < run.length(); u++) mason.set(run.x(u), up, run.z(u), mason.voice.trimStone().corbel(run.out().getOpposite()));
            for (Run run : t.runs()) for (int h = 1; h <= 3; h++) {
                mason.set(run.x(0), up + h, run.z(0), mason.voice.trimStone().block());
                mason.set(run.x(4), up + h, run.z(4), mason.voice.trimStone().block());
            }
            mason.set(t.midX(), up + 1, t.midZ(), mason.voice.lantern());
            Roofs.spire(mason, t, up + 4, 2, mason.voice.roofStone());
            weak.add(new Ruin.Weak(t.midX(), t.midZ(), level, top + 5 - level));
        }
        // The great roof inside the battlements, a walk left all round it.
        Shape roof = shape.shrink(4);
        Shape stairHead = Shape.square(cx, cz, (inside.maxX() - inside.minX()) / 2);
        for (Run run : roof.shrink(1).runs()) for (int u = 0; u < run.length(); u++) {
            for (int h = 1; h <= 2; h++) mason.set(run.x(u), top + h, run.z(u), mason.voice.trimStone().block());
        }
        int peak = Roofs.spire(mason, roof, top + 3, 1, mason.voice.roofStone());
        weak.add(new Ruin.Weak(cx, cz, level + 12, 12));
        rooms(cx, cz, floors);

    }

}
