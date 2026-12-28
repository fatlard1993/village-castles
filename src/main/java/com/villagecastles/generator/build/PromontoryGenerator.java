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
 * The headland fort: everything it has is in the one wall across the neck, with a ditch before it and a bridge, and
 * behind that a great tower out over the sea.
 */
public final class PromontoryGenerator {

    private static final int SEA = com.villagecastles.generator.ancient.IslandFortGenerator.SEA_LEVEL;

    private PromontoryGenerator() {}

    public static void draw(Plan plan, LandformSurvey.Site site, HeightField land, AncientPalette palette,
                            Condition condition, RandomSource random) {
        AncientVoice voice = new AncientVoice(palette);
        Mason mason = new Mason(plan, land, voice);
        int cx = site.anchor().getX(), cz = site.anchor().getZ();
        Direction front = site.facing(), back = front.getOpposite(), right = front.getClockWise();
        int level = Math.max(SEA + 1, mason.groundUnder(Shape.square(cx, cz, 12), 0.6));

        // Wide across the neck and shallow behind it; the tower stands half out of the seaward wall.
        Shape outline = across(cx, cz, front, right, 20, -9, 14);
        Ward ward = new Ward(mason, outline, level, front, new Ward.Build(8, 3, 5, 6, 8, 99, true, true));
        ward.raise(random, true);
        ditch(mason, ward, level);

        int side = random.nextBoolean() ? 1 : -1;
        Donjon tower = new Donjon(mason, cx + back.getStepX() * 8 + right.getStepX() * side * 4, cz + back.getStepZ() * 8 + right.getStepZ() * side * 4, level, front, 3, Donjon.Crown.GABLE);
        ward.take(tower.shape.grow(2));
        tower.raise(back, Chamber.choose(random, false), Chamber.answer(random), false);
        tower.cell(palette);
        int[] gate = ward.gateInside();
        ward.path(gate[0], gate[1], tower.door[0], tower.door[1]);
        Yard.well(ward, random);
        for (int i = 0; i < 2; i++) {
            Ward.Plot shed = ward.plot(5, 8, 6, random);
            if (shed != null) Halls.leanTo(ward, shed, i, random);
        }

        List<Ruin.Weak> weak = new ArrayList<>(ward.weak);
        weak.addAll(tower.weak);
        Ruin.apply(plan, land, voice, weak, level, mason.kept, random);
        tower.topple();
        Yard.digs(ward, plan, condition, random);
        Settle.joints(plan);
    }

    /** A rectangle measured from the anchor: {@code half} to either hand, from {@code near} to {@code far} toward the front. */
    static Shape across(int cx, int cz, Direction front, Direction right, int half, int near, int far) {
        return Shape.rect(cx - right.getStepX() * half + front.getStepX() * near, cz - right.getStepZ() * half + front.getStepZ() * near,
            cx + right.getStepX() * half + front.getStepX() * far, cz + right.getStepZ() * half + front.getStepZ() * far);
    }

    /** Cut before the wall, three deep, with the road left standing across it, where enough of the neck is high enough to make a ditch and not a pit. */
    private static void ditch(Mason mason, Ward ward, int level) {
        Voice v = mason.voice;
        Run r = ward.gateRun;
        int high = 0;
        for (int u = 0; u < r.length(); u++) if (dry(mason, r.x(u, 8), r.z(u, 8))) high++;
        if (high < r.length() / 2) return;
        for (int u = -2; u < r.length() + 2; u++) {
            boolean road = Math.abs(u - ward.gateAt) <= 2;
            for (int out = 7; out <= 10; out++) {
                int x = r.x(u, out), z = r.z(u, out), ground = mason.land.surfaceY(x, z);
                if (road || !dry(mason, x, z)) continue;
                int deep = out == 7 || out == 10 ? 2 : 3;
                deep = Math.min(deep, ground - SEA - 1);
                for (int d = 0; d < deep; d++) mason.set(x, ground - d, z, Mason.AIR);
                mason.set(x, ground - deep, z, v.foot(x, ground - deep, z));
            }
        }
    }

    private static boolean dry(Mason mason, int x, int z) {
        return mason.land.waterDepth(x, z) == 0 && mason.land.surfaceY(x, z) >= SEA + 2;
    }
}
