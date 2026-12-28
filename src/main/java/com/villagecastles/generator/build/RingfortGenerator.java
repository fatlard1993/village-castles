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
 * The hilltop fort: a great tower on the summit, a wall about it, and a step down the hill a low terrace wall about
 * that, with stones standing between the two that were old when the castle was new.
 */
public final class RingfortGenerator {

    private RingfortGenerator() {}

    public static void draw(Plan plan, LandformSurvey.Site site, HeightField land, AncientPalette palette,
                            Condition condition, RandomSource random) {
        AncientVoice voice = new AncientVoice(palette);
        Mason mason = new Mason(plan, land, voice);
        int cx = site.anchor().getX(), cz = site.anchor().getZ();
        Direction front = site.facing(), back = front.getOpposite();
        int level = mason.groundUnder(Shape.square(cx, cz, 11), 0.6);

        Shape outline = Ward.fit(land, cx, cz, level, 16, 19, 4, 2, random);
        Ward ward = new Ward(mason, outline, level, front, new Ward.Build(6, 3, 4, 5, 9, 99, true, false));
        terrace(mason, outline.grow(6), outline.grow(1), front, level);
        ward.raise(random, false);

        Donjon tower = new Donjon(mason, cx + back.getStepX() * 3, cz + back.getStepZ() * 3, level, front, 3, Donjon.Crown.SPIRE);
        ward.take(tower.shape.grow(2));
        Chamber chamber = Chamber.choose(random, true);
        boolean[] answer = Chamber.answer(random);
        tower.raise(back, chamber, answer, true);
        int[] gate = ward.gateInside();
        ward.path(gate[0], gate[1], tower.door[0], tower.door[1]);
        Ward.Plot shed = ward.plot(5, 8, 6, random);
        if (shed != null) Halls.leanTo(ward, shed, random.nextInt(2), random);
        Yard.well(ward, random);

        BlockPos mouth = new BlockPos(tower.cx + back.getStepX() * 7, tower.under() + 1, tower.cz + back.getStepZ() * 7);
        AncientRooms.crypt(plan, mouth, back, 10, voice, random, AncientCastleDesigner.alcoveTable(condition), AncientCastleDesigner.garrison(palette), true);
        chamber.clue(mason, mouth, back, answer);
        stones(mason, outline.grow(3), front, condition);

        List<Ruin.Weak> weak = new ArrayList<>(ward.weak);
        weak.addAll(tower.weak);
        Ruin.apply(plan, land, voice, weak, level, mason.kept, random);
        tower.topple();
        Yard.digs(ward, plan, condition, random);
        Shape crypt = Shape.rect(mouth.getX() - 3, mouth.getZ() - 3, mouth.getX() + 3, mouth.getZ() + 3).and(Shape.square(mouth.getX() + back.getStepX() * 11, mouth.getZ() + back.getStepZ() * 11, 5));
        Yard.garrison(ward, plan, palette, condition, random, tower.shape.and(crypt).grow(4));
        Settle.joints(plan);
    }

    /** A wall to hold the hill back, chest high from above, each length of it at its own ground's height. */
    static void terrace(Mason mason, Shape outer, Shape inner, Direction front, int level) {
        Voice v = mason.voice;
        for (Run run : outer.runs()) {
            for (int from = 0; from < run.length(); from += 7) {
                int to = Math.min(run.length(), from + 7);
                List<Integer> grounds = new ArrayList<>();
                for (int u = from; u < to; u++) grounds.add(mason.land.surfaceY(run.x(u), run.z(u)));
                grounds.sort(null);
                int lip = Math.min(level, grounds.get(grounds.size() - 1)) + 1;
                for (int u = from; u < to; u++) {
                    int x = run.x(u), z = run.z(u), ground = mason.land.surfaceY(x, z);
                    if (run.out() == front && Math.abs(u - run.length() / 2) <= 2) continue;
                    if (ground >= lip) continue;
                    boolean post = u == from || u == run.length() - 1;
                    for (int y = ground - 3; y <= lip; y++) mason.set(x, y, z, y <= ground + 1 ? v.foot(x, y, z) : v.wall(x, y, z, 0.3));
                    mason.set(x, lip + 1, z, post ? v.crownStone().block() : v.crownStone().slab());
                    if (post) mason.set(x, lip + 2, z, v.trimStone().slab());
                }
            }
        }
    }

    /** Standing stones, some leaning on nothing any more. */
    private static void stones(Mason mason, Shape ring, Direction front, Condition condition) {
        Voice v = mason.voice;
        for (Run run : ring.runs()) for (int u = 3; u < run.length() - 2; u += 7) {
            if (run.out() == front && Math.abs(u - run.length() / 2) <= 5) continue;
            int x = run.x(u), z = run.z(u), ground = mason.land.surfaceY(x, z);
            if (mason.get(x, ground + 1, z) != null && !mason.empty(x, ground + 1, z)) continue;
            boolean fell = !condition.intact() && v.unit(x, 0, z, 41) < 0.4;
            if (fell) for (int d = 0; d < 3; d++) {
                int px = x + run.along().getStepX() * d, pz = z + run.along().getStepZ() * d;
                mason.set(px, mason.land.surfaceY(px, pz) + 1, pz, Mason.log(v.monolith(), run.along().getAxis()));
            } else for (int h = -1; h <= 3 + (int) (v.unit(x, 1, z, 43) * 2); h++) mason.set(x, ground + h, z, v.monolith());
        }
    }
}
