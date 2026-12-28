package com.villagecastles.generator.build;

import com.villagecastles.generator.ancient.HeightField;
import com.villagecastles.generator.ancient.Plan;
import com.villagecastles.generator.build.Shape.Run;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntBinaryOperator;

/**
 * Walls, and what makes them more than walls: a foot that spreads, corners that lock, a line at every
 * storey, openings with a surround, a crown that leans out. One mason builds for both peoples; the
 * {@link Voice} hands it the stone.
 */
public final class Mason {

    public static final BlockState AIR = Blocks.AIR.defaultBlockState();

    public final Plan plan;
    public final HeightField land;
    public final Voice voice;

    /** The way down to whatever is worth finding: no ruin takes these, and no rubble falls on them. */
    public final java.util.Set<BlockPos> kept = new java.util.HashSet<>();

    public Mason(Plan plan, HeightField land, Voice voice) {
        this.plan = plan;
        this.land = land;
        this.voice = voice;
    }

    public void set(int x, int y, int z, BlockState state) {
        plan.set(x, y, z, state);
    }

    public BlockState get(int x, int y, int z) {
        return plan.get(new BlockPos(x, y, z));
    }

    public boolean empty(int x, int y, int z) {
        BlockState state = get(x, y, z);
        return state == null || state.isAir();
    }

    public void clear(Shape shape, int y0, int y1) {
        shape.each((x, z) -> { for (int y = y0; y <= y1; y++) set(x, y, z, AIR); });
    }

    public void layer(Shape shape, int y, BlockState state) {
        shape.each((x, z) -> set(x, y, z, state));
    }

    // ------------------------------------------------------------------------------ ground

    /** Foundations down into the hill under every cell, up to and including {@code topY}. */
    public void footing(Shape shape, int topY) {
        shape.each((x, z) -> {
            for (int y = Math.min(topY, land.surfaceY(x, z) - 4); y <= topY; y++) set(x, y, z, voice.foot(x, y, z));
        });
    }

    /** A level yard: filled up to {@code y} where the hill falls short of it, dug down to it where it does not. */
    public void yard(Shape shape, int y) {
        shape.each((x, z) -> {
            int ground = land.surfaceY(x, z);
            for (int fill = Math.min(y - 1, ground - 2); fill < y; fill++) set(x, fill, z, Blocks.DIRT.defaultBlockState());
            set(x, y, z, voice.yard(x, z));
            for (int up = y + 1; up <= Math.max(ground + 3, y + 4); up++) set(x, up, z, AIR);
        });
    }

    // ------------------------------------------------------------------------------ walls

    /** The bare wall of a footprint, {@code thick} cells deep from its edge, y0..y1 with its foot in the ground. */
    public void wall(Shape shape, int thick, int y0, int y1) {
        Shape ring = shape.minus(shape.shrink(thick));
        ring.each((x, z) -> {
            for (int y = y0; y <= y1; y++) set(x, y, z, voice.wall(x, y, z, (double) (y - y0) / Math.max(1, y1 - y0)));
        });
    }

    /** The spread foot: one course proud of the wall, sloped off on top, standing on whatever ground is there. */
    public void batter(Shape shape, int height, int capY) {
        Stone stone = voice.footStone();
        for (Run run : shape.runs()) {
            List<Integer> grounds = new ArrayList<>();
            for (int u = 0; u < run.length(); u++) grounds.add(land.surfaceY(run.x(u, 1), run.z(u, 1)));
            grounds.sort(null);
            int level = Math.min(capY, grounds.get(grounds.size() * 2 / 3) + height);
            int from = run.cornerAtStart() ? -1 : 0, to = run.length() - (run.cornerAtEnd() ? 0 : 1);
            for (int u = from; u <= to; u++) {
                int x = run.x(u, 1), z = run.z(u, 1);
                if (shape.has(x, z)) continue;
                for (int y = Math.min(level, land.surfaceY(x, z) - 3); y < level; y++) set(x, y, z, voice.foot(x, y, z));
                set(x, level, z, stone.step(run.out().getOpposite()));
            }
        }
    }

    /** Corner stones, long and short by turns, so the two faces of a corner hold each other. */
    public void quoins(Shape shape, int y0, int y1) {
        BlockState trim = voice.trimStone().block();
        for (Run run : shape.runs()) {
            boolean lead = run.out().getAxis() == Direction.Axis.X;
            for (int y = y0; y <= y1; y++) {
                int reach = Math.floorDiv(y - y0, 2) % 2 == 0 == lead ? 2 : 1;
                for (int u = 0; u < Math.min(reach, run.length() / 2); u++) {
                    if (run.cornerAtStart()) set(run.x(u), y, run.z(u), trim);
                    if (run.cornerAtEnd()) set(run.x(run.length() - 1 - u), y, run.z(run.length() - 1 - u), trim);
                }
            }
        }
    }

    /** A line of dressed stone all round at one height. */
    public void string(Shape shape, int y) {
        BlockState trim = voice.trimStone().block();
        for (Run run : shape.runs()) for (int u = 0; u < run.length(); u++) set(run.x(u), y, run.z(u), trim);
    }

    /** Buttresses two wide, evenly along every face long enough to want them, sloped into the wall at the top. */
    public void buttresses(Shape shape, int spacing, int topY, Shape keepClear) {
        for (Run run : shape.runs()) {
            for (int start : bays(run, spacing)) {
                for (int u = start; u < start + 2; u++) {
                    int x = run.x(u, 1), z = run.z(u, 1);
                    if (keepClear != null && keepClear.has(x, z)) continue;
                    for (int y = land.surfaceY(x, z) - 3; y < topY; y++) {
                        set(x, y, z, y > topY - 3 ? voice.trimStone().block() : voice.wall(x, y, z, 0.25));
                    }
                    set(x, topY, z, voice.trimStone().step(run.out().getOpposite()));
                }
            }
        }
    }

    /** Where buttresses start along a run: the run cut into equal bays, the same from either end. */
    public static List<Integer> bays(Run run, int spacing) {
        List<Integer> starts = new ArrayList<>();
        int bays = Math.max(1, Math.round((float) run.length() / spacing));
        for (int b = 1; b < bays; b++) {
            int mid = Math.round((float) b * run.length() / bays);
            starts.add(mid - 1);
        }
        return starts;
    }

    /** The middle of each bay between those buttresses, where an opening belongs. */
    public static List<Integer> bayMiddles(Run run, int spacing) {
        List<Integer> mids = new ArrayList<>();
        int bays = Math.max(1, Math.round((float) run.length() / spacing));
        for (int b = 0; b < bays; b++) mids.add((int) Math.floor((b + 0.5) * run.length() / bays));
        return mids;
    }

    /**
     * The crown: corbels carrying a parapet one course out over the wall, then merlons two wide with a gap
     * between, counted in from both corners so every face is the same read either way.
     */
    public void crown(Shape shape, int deckY, boolean capped) {
        Shape ring = shape.grow(1);
        Stone trim = voice.trimStone(), stone = voice.crownStone();
        ring.minus(shape).each((x, z) -> {
            set(x, deckY, z, trim.corbel(shape.toward(x, z)));
            set(x, deckY + 1, z, stone.block());
        });
        for (Run run : ring.runs()) {
            for (int u = 0; u < run.length(); u++) {
                if (run.fromEnds(u) % 3 == 2) continue;
                set(run.x(u), deckY + 2, run.z(u), stone.block());
                if (capped) set(run.x(u), deckY + 3, run.z(u), trim.slab());
            }
        }
    }

    /** A parapet standing straight up off the wall's own edge, for work too light to corbel. */
    public void coping(Shape shape, int y) {
        Stone stone = voice.crownStone();
        for (Run run : shape.runs()) {
            for (int u = 0; u < run.length(); u++) {
                boolean merlon = run.fromEnds(u) % 3 != 2;
                set(run.x(u), y, run.z(u), merlon ? stone.block() : stone.slab());
                if (merlon) set(run.x(u), y + 1, run.z(u), voice.trimStone().slab());
            }
        }
    }

    // ------------------------------------------------------------------------------ openings

    /** An arrow loop with a dressed surround: a slit through the wall, a lintel and sill that catch the light. */
    public void loop(Run run, int u, int y, int thick) {
        if (u < 1 || u > run.length() - 2) return;
        Stone trim = voice.trimStone();
        for (int side = -1; side <= 1; side += 2) {
            set(run.x(u + side), y, run.z(u + side), trim.block());
            set(run.x(u + side), y + 2, run.z(u + side), trim.block());
        }
        set(run.x(u), y - 1, run.z(u), trim.block());
        set(run.x(u), y + 3, run.z(u), trim.block());
        for (int d = 0; d < thick; d++) for (int h = 0; h < 3; h++) set(run.x(u, -d), y + h, run.z(u, -d), AIR);
        set(run.x(u, 0), y + 1, run.z(u, 0), voice.pane());
        set(run.x(u, 0), y, run.z(u, 0), voice.pane());
        set(run.x(u, 0), y + 2, run.z(u, 0), trim.corbel(run.out().getOpposite()));
    }

    /** A slit with nothing round it, for a turret too small for a surround. */
    public void loopSmall(Run run, int u, int y) {
        for (int h = 0; h < 2; h++) set(run.x(u), y + h, run.z(u), voice.pane());
    }

    /** A tall window: {@code width} lights under a stepped arch, on a sill that stands out of the wall. */
    public void window(Run run, int u, int y, int width, int height, int thick) {
        Stone trim = voice.trimStone();
        int from = u - width / 2, to = from + width - 1;
        if (from < 1 || to > run.length() - 2) return;
        for (int w = from - 1; w <= to + 1; w++) {
            boolean jamb = w < from || w > to;
            for (int h = -1; h <= height; h++) {
                if (jamb || h == height) { set(run.x(w), y + h, run.z(w), trim.block()); continue; }
                if (h == -1) { set(run.x(w), y + h, run.z(w), trim.block()); set(run.x(w, 1), y + h, run.z(w, 1), trim.corbel(run.out().getOpposite())); continue; }
                for (int d = 1; d < thick; d++) set(run.x(w, -d), y + h, run.z(w, -d), AIR);
                set(run.x(w), y + h, run.z(w), voice.pane());
            }
            if (!jamb && width > 1 && (w == from || w == to)) {
                set(run.x(w), y + height - 1, run.z(w), trim.corbel(w == from ? run.along().getOpposite() : run.along()));
            }
        }
    }

    /** A way through a wall, arched when it is wide enough for one, its jambs dressed on the outer face. */
    public void doorway(Run run, int u, int floorY, int width, int height, int thick) {
        Stone trim = voice.trimStone();
        int from = u - width / 2, to = from + width - 1;
        for (int w = from - 1; w <= to + 1; w++) {
            boolean jamb = w < from || w > to;
            for (int h = 1; h <= height + 1; h++) {
                if (jamb || h == height + 1) {
                    set(run.x(w), floorY + h, run.z(w), trim.block());
                } else {
                    for (int d = -1; d < thick; d++) {
                        set(run.x(w, -d), floorY + h, run.z(w, -d), AIR);
                        kept.add(new BlockPos(run.x(w, -d), floorY + h, run.z(w, -d)));
                    }
                }
            }
            if (jamb) continue;
            for (int d = 0; d < thick; d++) set(run.x(w, -d), floorY, run.z(w, -d), voice.path(run.x(w, -d), run.z(w, -d)));
            if (width >= 3 && (w == from || w == to)) {
                for (int d = 0; d < thick; d++) {
                    set(run.x(w, -d), floorY + height, run.z(w, -d), trim.corbel(w == from ? run.along().getOpposite() : run.along()));
                }
            }
        }
        steps(run, u, floorY, width);
    }

    /** The way up to a door from wherever the ground is, and the ground cut back where it stands in the way. */
    public void steps(Run run, int u, int floorY, int width) {
        steps(run, u, floorY, width, 14);
    }

    /** How far out from a middle steps going down one for one would meet the ground, or {@code most} if they do not. */
    public int descent(int x, int z, Direction out, int from, int floorY, int most) {
        for (int v = 1; v < most; v++) if (land.surfaceY(x + out.getStepX() * (from + v), z + out.getStepZ() * (from + v)) >= floorY - v) return v;
        return most;
    }

    public void steps(Run run, int u, int floorY, int width, int most) {
        int from = u - width / 2;
        for (int w = from; w < from + width; w++) {
            int level = floorY;
            for (int v = 1; v <= most; v++) {
                int x = run.x(w, v), z = run.z(w, v);
                BlockState built = get(x, level, z);
                int ground = land.surfaceY(x, z);
                boolean yard = built != null && !built.isAir() && v > 1 && get(x, level + 1, z) != null && get(x, level + 1, z).isAir();
                for (int h = 1; h <= 3; h++) set(x, level + h, z, AIR);
                if (yard || ground == level && v > 1) break;
                if (ground < level && v > 1) {
                    for (int y = Math.min(level - 1, ground - 1); y < level; y++) set(x, y, z, voice.foot(x, y, z));
                    set(x, level, z, voice.footStone().step(run.out().getOpposite()));
                    level--;
                } else {
                    for (int y = Math.min(level - 1, ground - 1); y < level; y++) set(x, y, z, voice.foot(x, y, z));
                    set(x, level, z, voice.path(x, z));
                    if (ground > level && v > 1) {
                        // Rising ground: climb out of the threshold a step at a time.
                        level++;
                        set(x, level, z, voice.footStone().step(run.out()));
                        for (int h = 1; h <= 3; h++) set(x, level + h, z, AIR);
                    }
                }
            }
        }
    }

    /**
     * A storey of timber: posts at the corners and between the lights, a rail above and below, the frame filled
     * with whatever the people fill it with.
     */
    public void frame(Shape shape, int y0, int y1, int bay, boolean lights) {
        BlockState post = voice.beam();
        for (Run run : shape.runs()) {
            List<Integer> posts = bayPosts(run, bay);
            for (int u = 0; u < run.length(); u++) {
                boolean up = posts.contains(u);
                for (int y = y0; y <= y1; y++) {
                    BlockState state = up ? log(post, Direction.Axis.Y)
                        : y == y0 || y == y1 ? log(post, run.along().getAxis()) : voice.infill(run.x(u), y, run.z(u));
                    set(run.x(u), y, run.z(u), state);
                }
            }
            if (!lights) continue;
            for (int i = 0; i + 1 < posts.size(); i++) {
                int a = posts.get(i), b = posts.get(i + 1);
                if (b - a < 3) continue;
                for (int u = (b - a) % 2 == 0 ? (a + b) / 2 : (a + b) / 2; u <= (a + b + 1) / 2; u++) {
                    for (int y = y0 + 1; y < y1 && y <= y0 + 2; y++) set(run.x(u), y, run.z(u), voice.pane());
                }
            }
        }
    }

    private static List<Integer> bayPosts(Run run, int bay) {
        List<Integer> posts = new ArrayList<>();
        int bays = Math.max(1, Math.round((float) (run.length() - 1) / bay));
        for (int b = 0; b <= bays; b++) posts.add(Math.round((float) b * (run.length() - 1) / bays));
        return posts;
    }

    /** The brackets a jettied storey stands on, one course under it. */
    public void jetty(Shape below, Shape above, int y) {
        above.minus(below).each((x, z) -> set(x, y, z, voice.slateStone().corbel(below.toward(x, z))));
    }

    // ------------------------------------------------------------------------------ within

    /** A floor somebody has to cross to get anywhere: no heap of fallen stones comes to rest on it. */
    public void crossing(Shape inside, int y) {
        inside.each((x, z) -> kept.add(new BlockPos(x, y + 1, z)));
    }

    public void floor(Shape inside, int y) {
        inside.each((x, z) -> set(x, y, z, voice.floorAt(x, y, z)));
    }

    /**
     * Stairs round the inside of a square room, from floor to floor to floor, each flight as long as its
     * storey is high. The start and the turn are chosen so that no flight crosses a cell in {@code clear},
     * which is where the doors open.
     */
    public void climb(int cx, int cz, int half, int[] floors, List<BlockPos> clear) {
        List<int[]> ring = new ArrayList<>();
        for (int i = -half; i < half; i++) ring.add(new int[] {i, -half});
        for (int i = -half; i < half; i++) ring.add(new int[] {half, i});
        for (int i = half; i > -half; i--) ring.add(new int[] {i, half});
        for (int i = half; i > -half; i--) ring.add(new int[] {-half, i});
        int best = Integer.MAX_VALUE, start = 0, turn = 1;
        for (int t = 1; t >= -1; t -= 2) {
            for (int s = 0; s < ring.size() && best > 0; s++) {
                int bad = 0, at = s;
                for (int f = 0; f + 1 < floors.length; f++) {
                    int rise = floors[f + 1] - floors[f];
                    for (int i = 0; i <= rise + 1; i++) {
                        int[] o = ring.get(Math.floorMod(at + t * i, ring.size()));
                        int y = floors[f] + i;
                        for (BlockPos c : clear) {
                            if (c.getX() != cx + o[0] || c.getZ() != cz + o[1]) continue;
                            // The cell before the first step and after the last is landing, and a landing may be a doorway.
                            if (i > 0 && i <= rise && y >= c.getY() && y <= c.getY() + 3) bad++;
                            if (i > rise - 3 && floors[f + 1] == c.getY()) bad++;
                        }
                    }
                    at += t * (rise + 2);
                }
                if (bad < best) { best = bad; start = s; turn = t; }
            }
        }
        int at = start;
        for (int f = 0; f + 1 < floors.length; f++) {
            int rise = floors[f + 1] - floors[f];
            for (int i = 1; i <= rise; i++) {
                int[] from = ring.get(Math.floorMod(at + turn * (i - 1), ring.size())), to = ring.get(Math.floorMod(at + turn * i, ring.size()));
                Direction way = Direction.getApproximateNearest(to[0] - from[0], 0, to[1] - from[1]);
                int x = cx + to[0], z = cz + to[1], y = floors[f] + i;
                set(x, y, z, voice.stairs().setValue(net.minecraft.world.level.block.StairBlock.FACING, way));
                for (int h = 1; h <= 3; h++) set(x, y + h, z, AIR);
                if (f == 0) for (int h = -1; h <= 3; h++) kept.add(new BlockPos(x, y + h, z));
                if (y - 1 > floors[f] + 2) set(x, y - 1, z, voice.footStone().corbel(way.getOpposite()));
            }
            at += turn * (rise + 2);
        }
    }

    /** A ladder up a wall, through whatever floors it meets. */
    public void ladder(int x, int z, Direction wall, int y0, int y1) {
        for (int y = y0; y <= y1; y++) set(x, y, z, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, wall.getOpposite()));
    }

    public static BlockState log(BlockState log, Direction.Axis axis) {
        return log.hasProperty(RotatedPillarBlock.AXIS) ? log.setValue(RotatedPillarBlock.AXIS, axis) : log;
    }

    /** The mean or other summary of the ground under a footprint. */
    public int groundUnder(Shape shape, double share) {
        List<Integer> all = new ArrayList<>();
        shape.each((x, z) -> all.add(land.surfaceY(x, z)));
        all.sort(null);
        return all.get((int) Math.min(all.size() - 1, all.size() * share));
    }
}
