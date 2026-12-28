package com.villagecastles.generator.build;

import com.villagecastles.generator.ancient.HeightField;
import com.villagecastles.generator.build.Shape.Run;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A walled court: the outline fitted to the ground it stands on, a wall wide enough to walk, towers at its
 * corners with a way up inside, one gatehouse, and a record of what ground is taken so that buildings set
 * down later stand clear of each other and of the way to their doors.
 */
public final class Ward {

    /** A tower on the wall: its middle, its footprint, and how it was finished. */
    public record Tower(int x, int z, Shape shape, int top) {}

    /** The measures that make a wall one people's and not the other's. */
    public record Build(int wallHeight, int towerHalf, int towerRise, int gateRise, int bay, int flank, boolean capped, boolean turrets) {}

    public static final int THICK = 3;

    public final Mason mason;
    public final Shape outline, court;
    /** The middle of the wall walk, where somebody going round it goes. */
    private final Shape lane;
    public final int level, walk;
    public final Direction front;
    public final Build build;
    public final List<Tower> towers = new ArrayList<>();
    public final List<Ruin.Weak> weak = new ArrayList<>();
    public Run gateRun;
    public int gateAt;
    private Shape taken;

    public Ward(Mason mason, Shape outline, int level, Direction front, Build build) {
        this.mason = mason;
        this.outline = outline;
        this.court = outline.shrink(THICK);
        this.lane = outline.shrink(1).minus(outline.shrink(2));
        this.level = level;
        this.walk = level + build.wallHeight();
        this.front = front;
        this.build = build;
    }

    /**
     * The largest court the ground allows: each side pushed out until the land falls away under it, then any
     * corner that still hangs over the edge cut back in a square notch. A corner that does not is sometimes cut
     * anyway, so no two outlines are the same box. {@code notches} is how many a court can lose and still hold
     * what has to stand in it.
     */
    public static Shape fit(HeightField land, int cx, int cz, int level, int least, int most, int slack, int notches, RandomSource random) {
        int[] reach = new int[4];
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int best = least;
            for (int d = most; d > least; d--) {
                int sum = 0, n = 0;
                for (int a = -least; a <= least; a += 3, n++) {
                    sum += Math.abs(land.surfaceY(cx + side.getStepX() * d + side.getClockWise().getStepX() * a,
                        cz + side.getStepZ() * d + side.getClockWise().getStepZ() * a) - level);
                }
                if (sum <= slack * n) { best = d; break; }
            }
            reach[side.get2DDataValue()] = Math.max(least, best - random.nextInt(3));
        }
        int s = reach[0], w = reach[1], n = reach[2], e = reach[3];
        Shape shape = Shape.rect(cx - w, cz - n, cx + e, cz + s);
        int cuts = 0;
        for (int i = 0; i < 4; i++) {
            int sx = i % 2 == 0 ? -1 : 1, sz = i < 2 ? -1 : 1;
            int x = sx < 0 ? cx - w : cx + e, z = sz < 0 ? cz - n : cz + s;
            int hang = Math.abs(land.surfaceY(x, z) - level);
            boolean cut = cuts < notches && (hang > slack + 3 || cuts < 2 && random.nextInt(3) == 0);
            if (!cut) continue;
            cuts++;
            // As deep a notch as it takes for the two new corners to stand on the hill.
            int size = notches > 1 ? Math.max(8, least / 2) + random.nextInt(3) : 8, other = notches > 1 ? Math.max(8, least / 2) + random.nextInt(3) : 8;
            while (notches > 1 && size < least && (hangs(land, x - sx * size, z, level) > slack || hangs(land, x, z - sz * other, level) > slack)) { size++; other++; }
            shape = shape.minus(Shape.rect(x, z, x - sx * (size - 1), z - sz * (other - 1)));
        }
        return shape;
    }

    private static int hangs(HeightField land, int x, int z, int level) {
        return Math.abs(land.surfaceY(x, z) - level);
    }

    /** Court, wall, towers and gatehouse. */
    public void raise(RandomSource random, boolean roofed) {
        mason.yard(court, level);
        mason.wall(outline, THICK, level + 1 - 0, walk);
        Shape band = outline.minus(court);
        // The wall's foot goes down to the hill outside, not only to the court's level inside.
        band.each((x, z) -> {
            int ground = mason.land.surfaceY(x, z);
            for (int y = Math.min(ground - 4, level); y <= level; y++) {
                mason.set(x, y, z, y <= ground + 2 ? mason.voice.foot(x, y, z) : mason.voice.wall(x, y, z, 0.3));
            }
        });
        band.each((x, z) -> mason.set(x, walk, z, mason.voice.path(x, z)));

        gate();
        Shape gateGround = Site.span(gateRun, gateAt - 8, gateAt + 8, -8, 8);
        List<int[]> corners = corners();
        Shape towerGround = gateGround;
        List<int[]> stands = new ArrayList<>();
        for (int[] c : corners) if (far(stands, c, build.towerHalf() * 2 + 5)) stands.add(c);
        for (Run run : outline.runs()) {
            if (run.length() < build.flank() || run.equals(gateRun)) continue;
            int mid = run.length() / 2;
            int[] c = {run.x(mid, -1), run.z(mid, -1)};
            if (far(stands, c, build.towerHalf() * 2 + 5)) stands.add(c);
        }
        for (int[] c : stands) towerGround = towerGround.and(Shape.square(c[0], c[1], build.towerHalf() + 1));

        mason.batter(outline, 2, level);
        mason.string(outline, walk - 1);
        mason.buttresses(outline, build.bay(), walk - 2, towerGround);
        for (Run run : outline.runs()) {
            for (int u : Mason.bayMiddles(run, build.bay())) {
                if (towerGround.has(run.x(u), run.z(u))) continue;
                mason.loop(run, u, Math.max(level + 2, walk - 6), THICK);
                weak.add(new Ruin.Weak(run.x(u, -1), run.z(u, -1), Math.min(level, mason.land.surfaceY(run.x(u, 1), run.z(u, 1))), build.wallHeight()));
            }
        }
        mason.quoins(outline, level + 1, walk - 2);
        mason.crown(outline, walk, build.capped());

        int tall = random.nextInt(Math.max(1, stands.size()));
        for (int i = 0; i < stands.size(); i++) {
            int[] c = stands.get(i);
            // The corners are square and may carry a spire; the ones between are round and fight from the top.
            boolean round = !isCorner(corners, c);
            tower(c[0], c[1], round, build.towerRise() + (i == tall ? 4 : round ? -2 : 0), roofed && !round && (i == tall || build.turrets() && random.nextInt(5) == 0));
        }
        gatehouse(roofed);
        taken = towerGround;
    }

    private static boolean isCorner(List<int[]> corners, int[] c) {
        for (int[] o : corners) if (o == c) return true;
        return false;
    }

    private static boolean far(List<int[]> from, int[] c, int least) {
        for (int[] o : from) if (Math.max(Math.abs(o[0] - c[0]), Math.abs(o[1] - c[1])) < least) return false;
        return true;
    }

    /** Where towers stand: a cell in from each outward corner, the farthest from the middle first. */
    private List<int[]> corners() {
        List<int[]> out = new ArrayList<>();
        for (Run run : outline.runs()) {
            if (!run.cornerAtEnd()) continue;
            int u = run.length() - 1;
            out.add(new int[] {run.x(u, -1) - run.along().getStepX(), run.z(u, -1) - run.along().getStepZ()});
        }
        int mx = outline.midX(), mz = outline.midZ();
        out.sort(Comparator.comparingInt(c -> -Math.abs(c[0] - mx) - Math.abs(c[1] - mz)));
        return out;
    }

    private void gate() {
        gateRun = outline.runs().stream().filter(r -> r.out() == front).max(Comparator.comparingInt(Run::length)).orElseThrow();
        gateAt = gateRun.length() / 2;
    }

    /** One tower: a room at the court, a room at the wall walk with doors onto it, a fighting deck or a spire. */
    private void tower(int x, int z, boolean round, int rise, boolean spire) {
        int half = build.towerHalf();
        Shape shape = round ? Shape.octagon(x, z, half, 2) : Shape.square(x, z, half);
        Shape inside = shape.shrink(1);
        int top = walk + rise;
        mason.wall(shape, 1, level + 1, top);
        shape.each((px, pz) -> {
            int ground = mason.land.surfaceY(px, pz);
            for (int y = Math.min(ground - 4, level); y <= level; y++) mason.set(px, y, pz, mason.voice.foot(px, y, pz));
        });
        mason.clear(inside, level + 1, top + 1);
        int[] floors = {level, walk, top};
        for (int f : floors) mason.floor(inside, f);
        mason.batter(shape, 3, level + 1);
        if (!round) mason.quoins(shape, level + 1, top - 1);
        mason.string(shape, walk);
        mason.crown(shape, top, build.capped());

        List<BlockPos> clear = new ArrayList<>();
        for (Run run : shape.runs()) {
            int door = -1, way = -1;
            for (int u = 1; u < run.length() - 1; u++) {
                int ox = run.x(u, 1), oz = run.z(u, 1);
                if (lane.has(ox, oz) && lane.has(run.x(u, 2), run.z(u, 2)) && inside.has(run.x(u, -1), run.z(u, -1))) way = u;
                if (court.has(ox, oz) && court.has(run.x(u, 2), run.z(u, 2)) && inside.has(run.x(u, -1), run.z(u, -1))) door = u;
            }
            if (way >= 0) {
                mason.doorway(run, way, walk, 1, 2, 1);
                for (int d = 1; d <= 2; d++) for (int h = 1; h <= 3; h++) mason.set(run.x(way, d), walk + h, run.z(way, d), Mason.AIR);
                mason.set(run.x(way, 1), walk, run.z(way, 1), mason.voice.path(run.x(way, 1), run.z(way, 1)));
                clear.add(new BlockPos(run.x(way, -1), walk, run.z(way, -1)));
            }
            if (door >= 0 && clear.stream().noneMatch(c -> c.getY() == level)) {
                mason.doorway(run, door, level, 1, 2, 1);
                clear.add(new BlockPos(run.x(door, -1), level, run.z(door, -1)));
            }
            if (way < 0 && door < 0 && run.length() >= 3) {
                mason.loop(run, run.length() / 2, walk + 2, 1);
                if (build.wallHeight() >= 8) mason.loop(run, run.length() / 2, level + 3, 1);
            }
        }
        mason.climb(x, z, 2, floors, clear);
        if (mason.voice.timbered()) for (int f = 1; f < floors.length; f++) mason.set(x, floors[f] - 1, z, mason.voice.lantern());
        int tip = top;
        if (spire && mason.voice.timbered()) {
            // A timber lookout hung out over the stone, windows all round it, under a steep roof.
            Shape house = shape.grow(1);
            mason.clear(house, top, top + 5);
            mason.floor(inside, top);
            mason.jetty(shape, house, top);
            shape.minus(inside).each((px, pz) -> mason.set(px, top, pz, mason.voice.wall(px, top, pz, 1)));
            mason.frame(house, top + 1, top + 4, 4, true);
            mason.climb(x, z, 2, floors, clear);
            tip = Roofs.spire(mason, house, top + 5, 2, mason.voice.roofStone());
            mason.set(x, top + 4, z, mason.voice.lantern());
        } else if (spire) {
            // The spire stands on posts over the deck, so the lookout under it is open all round.
            Shape cap = shape;
            for (Run run : cap.runs()) for (int u = 0; u < run.length(); u++) {
                boolean post = run.fromEnds(u) == 0;
                if (post) for (int h = 1; h <= 3; h++) mason.set(run.x(u), top + h, run.z(u), mason.voice.trimStone().block());
            }
            tip = Roofs.spire(mason, cap.grow(1), top + 4, 2, mason.voice.roofStone());
            Shape under = cap;
            under.each((px, pz) -> mason.set(px, top + 4, pz, mason.voice.beamAlong(Direction.Axis.X)));
            mason.set(x, top + 3, z, mason.voice.lantern());
        } else {
            mason.set(x, top + 1, z, mason.voice.crownStone().block());
            mason.set(x, top + 2, z, mason.voice.lantern());
        }
        towers.add(new Tower(x, z, shape, tip));
        weak.add(new Ruin.Weak(x, z, level, top - level));
    }

    /** Two turrets, a passage between them under a raised grate, a guardroom over it reached from the wall walk. */
    private void gatehouse(boolean roofed) {
        Run r = gateRun;
        int g = gateAt, top = walk + build.gateRise(), arch = Math.min(5, build.wallHeight() - 2);
        int half = build.turrets() ? 5 : 4;
        Shape body = Site.span(r, g - half, g + half, -5, 1);
        // A lesser gate has no turrets: what stands for them lies inside it, and a roof goes over the lot.
        Shape left = build.turrets() ? Site.span(r, g - 7, g - 3, 0, 4) : Site.span(r, g - 1, g, 0, 0), right = build.turrets() ? Site.span(r, g + 3, g + 7, 0, 4) : left;
        Shape whole = body.and(left).and(right);
        whole.each((x, z) -> {
            int ground = mason.land.surfaceY(x, z);
            for (int y = Math.min(ground - 4, level); y <= top; y++) {
                mason.set(x, y, z, y <= level ? mason.voice.foot(x, y, z) : mason.voice.wall(x, y, z, (double) (y - level) / (top - level)));
            }
        });
        Shape guard = body.shrink(1);
        mason.clear(guard, walk + 1, top - 1);
        mason.floor(guard, walk);
        if (mason.voice.timbered()) for (int side = -3; side <= 3; side += 6) mason.set(r.x(g + side, -2), top - 1, r.z(g + side, -2), mason.voice.lantern());
        mason.batter(whole, 3, level + 1);
        mason.quoins(whole, level + 1, top - 1);
        mason.string(whole, walk);
        if (build.turrets()) mason.crown(whole, top, build.capped());
        mason.floor(whole.shrink(1), top);

        for (Run run : whole.runs()) {
            if (build.turrets() && run.out() == r.out() && run.length() == 5) {
                mason.loop(run, 2, walk + 2, 1);
                mason.loop(run, 2, level + 4, 1);
            }
        }
        // The passage, and the arch it shows to the road.
        Run face = null, back = null;
        for (Run run : body.runs()) {
            if (run.out() == r.out()) face = run;
            if (run.out() == r.out().getOpposite()) back = run;
        }
        int deep = 7;
        mason.doorway(back, back.length() / 2, level, 3, arch, 1);
        mason.doorway(face, face.length() / 2, level, 3, arch, deep);
        for (int w = -1; w <= 1; w++) {
            for (int h = Math.max(3, arch - 1); h <= arch; h++) mason.set(r.x(g + w, 0), level + h, r.z(g + w, 0), mason.voice.grate());
        }
        mason.window(face, face.length() / 2, walk + 2, 1, 3, 1);
        mason.window(back, back.length() / 2, walk + 2, 1, 3, 1);
        // Out onto the wall walk on either hand, and up to the roof from the guardroom.
        for (Run run : body.runs()) {
            if (run.out().getAxis() == r.out().getAxis()) continue;
            for (int u = 0; u < run.length(); u++) {
                int x = run.x(u), z = run.z(u);
                if (lane.has(run.x(u, 1), run.z(u, 1)) && !left.has(run.x(u, 1), run.z(u, 1)) && !right.has(run.x(u, 1), run.z(u, 1))) {
                    mason.doorway(run, u, walk, 1, 2, 1);
                    for (int h = 1; h <= 3; h++) mason.set(run.x(u, 1), walk + h, run.z(u, 1), Mason.AIR);
                    mason.set(run.x(u, 1), walk, run.z(u, 1), mason.voice.path(x, z));
                }
            }
        }
        if (build.turrets()) {
            int lx = r.x(g - 4, -4), lz = r.z(g - 4, -4);
            mason.ladder(lx, lz, r.out().getOpposite(), walk + 1, top);
            mason.set(lx, top + 1, lz, Mason.AIR);
        } else {
            Roofs.gable(mason, body, top, r.along().getAxis() == Direction.Axis.X, mason.voice.roofStone(), mason.voice.slateStone(), at -> mason.voice.infill(at[0], at[1], at[2]));
            weak.add(new Ruin.Weak(body.midX(), body.midZ(), level, top - level));
        }
        for (Shape turret : build.turrets() ? List.of(left, right) : List.<Shape>of()) {
            int up = top + 3;
            mason.wall(turret, 1, top + 1, up);
            mason.clear(turret.shrink(1), top + 1, up);
            turret.each((x, z) -> mason.set(x, up, z, mason.voice.wall(x, up, z, 0.9)));
            for (Run run : turret.runs()) mason.loopSmall(run, run.length() / 2, top + 1);
            if (roofed) Roofs.spire(mason, turret, up + 1, 2, mason.voice.roofStone());
            else mason.crown(turret, up, build.capped());
            weak.add(new Ruin.Weak(turret.midX(), turret.midZ(), level, top - level));
        }
        mason.set(r.x(g, -2), level + arch, r.z(g, -2), mason.voice.lantern());
        for (int side = -1; side <= 1; side += 2) mason.voice.standard(mason, r.x(g + side * 2, 2), level + arch + 2, r.z(g + side * 2, 2), r.out());
    }

    // ------------------------------------------------------------------------------ the court

    /** Free ground for a building this size: clear of everything already there, against the wall if it can be. */
    public Shape place(int w, int d, double hugWall, RandomSource random) {
        // Asked of thousands of spots, so what is in a rectangle is read off running sums rather than walked.
        Count yard = new Count(court, court), used = new Count(taken, court);
        int bestX = 0, bestZ = 0, bestW = 0, bestD = 0;
        double bestScore = -1;
        for (int turn = 0; turn < 2; turn++) {
            int sx = turn == 0 ? w : d, sz = turn == 0 ? d : w;
            for (int x = court.minX(); x + sx - 1 <= court.maxX(); x++) {
                for (int z = court.minZ(); z + sz - 1 <= court.maxZ(); z++) {
                    int x2 = x + sx - 1, z2 = z + sz - 1;
                    if (yard.in(x, z, x2, z2) != sx * sz || used.in(x - 1, z - 1, x2 + 1, z2 + 1) != 0) continue;
                    boolean touching = !court.has(x + sx / 2, z - 1) || !court.has(x2 - sx / 2, z2 + 1)
                        || !court.has(x2 + 1, z + sz / 2) || !court.has(x - 1, z2 - sz / 2);
                    double score = random.nextDouble() + (touching ? hugWall : 0);
                    if (score > bestScore) { bestScore = score; bestX = x; bestZ = z; bestW = sx; bestD = sz; }
                }
            }
        }
        Shape best = bestScore < 0 ? null : Shape.rect(bestX, bestZ, bestX + bestW - 1, bestZ + bestD - 1);
        if (best != null) take(best);
        return best;
    }

    /** How many cells of a footprint lie in any rectangle within a frame, or a cell outside it. */
    private static final class Count {
        private final int minX, minZ, width, depth;
        private final int[] sum;

        Count(Shape shape, Shape frame) {
            minX = frame.minX() - 1;
            minZ = frame.minZ() - 1;
            width = frame.maxX() - minX + 2;
            depth = frame.maxZ() - minZ + 2;
            sum = new int[(width + 1) * (depth + 1)];
            for (int i = 0; i < width; i++) for (int j = 0; j < depth; j++) {
                sum[(i + 1) * (depth + 1) + j + 1] = (shape.has(minX + i, minZ + j) ? 1 : 0)
                    + sum[i * (depth + 1) + j + 1] + sum[(i + 1) * (depth + 1) + j] - sum[i * (depth + 1) + j];
            }
        }

        int in(int x1, int z1, int x2, int z2) {
            int a = x1 - minX, b = z1 - minZ, c = x2 - minX + 1, d = z2 - minZ + 1;
            return sum[c * (depth + 1) + d] - sum[a * (depth + 1) + d] - sum[c * (depth + 1) + b] + sum[a * (depth + 1) + b];
        }
    }

    /** Ground for a building and the face its door is in. */
    public record Plot(Shape shape, Run door) {}

    /** A building's ground with a door someone can get to, and the way to that door kept clear for good. */
    public Plot plot(int w, int d, double hugWall, RandomSource random) {
        for (int tries = 0; tries < 4; tries++) {
            Shape before = taken, shape = place(w, d, hugWall, random);
            if (shape == null) return null;
            Run door = openFace(shape);
            if (door != null) {
                int mid = door.length() / 2;
                take(Site.span(door, mid - 1, mid + 1, 1, 3));
                return new Plot(shape, door);
            }
            taken = before;
        }
        return null;
    }

    /** What ground is spoken for, to go back to when what was tried did not all fit. */
    public Shape taken() { return taken; }

    public void giveBack(Shape before) { taken = before; }

    public void take(Shape shape) {
        taken = taken.and(shape);
    }

    public boolean free(int x, int z) {
        return court.has(x, z) && !taken.has(x, z);
    }

    /** The face of a building in the court that looks onto the most open ground: where its door belongs. */
    public Run openFace(Shape building) {
        Run best = null;
        int bestScore = -1;
        int tx = gateRun.x(gateAt, -8), tz = gateRun.z(gateAt, -8);
        for (Run run : building.runs()) {
            int mid = run.length() / 2, open = 0;
            for (int v = 1; v <= 10 && free(run.x(mid, v), run.z(mid, v)); v++) open++;
            if (open < 2) continue;
            int near = 60 - Math.abs(run.x(mid) - tx) - Math.abs(run.z(mid) - tz);
            int score = open * 6 + near;
            if (score > bestScore) { bestScore = score; best = run; }
        }
        return best;
    }

    /** A trodden way across the yard from one spot to another, along then across. */
    public void path(int x1, int z1, int x2, int z2) {
        int x = x1, z = z1;
        boolean first = Math.abs(x2 - x1) > Math.abs(z2 - z1);
        while (x != x2 || z != z2) {
            if (first ? x != x2 : z == z2) x += Integer.signum(x2 - x);
            else z += Integer.signum(z2 - z);
            for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) {
                if (free(x + dx, z + dz)) mason.set(x + dx, level, z + dz, mason.voice.path(x + dx, z + dz));
            }
        }
    }

    public int[] gateInside() {
        return new int[] {gateRun.x(gateAt, -7), gateRun.z(gateAt, -7)};
    }
}
