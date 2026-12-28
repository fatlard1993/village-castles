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
 * The plateau citadel: the greatest thing the ancients built. A high wall round the rim, a great keep over the
 * back of it that can be seen before anything else can, a copper-roofed hall, and a court with a road through it.
 */
public final class CitadelGenerator {

    private CitadelGenerator() {}

    public static void draw(Plan plan, LandformSurvey.Site site, HeightField land, AncientPalette palette,
                            Condition condition, RandomSource random) {
        AncientVoice voice = new AncientVoice(palette);
        Mason mason = new Mason(plan, land, voice);
        int cx = site.anchor().getX(), cz = site.anchor().getZ();
        Direction front = site.facing(), back = front.getOpposite();
        int level = mason.groundUnder(Shape.square(cx, cz, 16), 0.6);

        Shape outline = Ward.fit(land, cx, cz, level, 21, 27, 4, 4, random);
        Ward ward = new Ward(mason, outline, level, front, new Ward.Build(10, 4, 7, 6, 9, 34, true, true));
        ward.raise(random, true);

        // The keep stands across the back wall, off to one side, so the road from the gate runs past it.
        int side = random.nextBoolean() ? 1 : -1;
        Direction right = front.getClockWise();
        Run rear = outline.runs().stream().filter(r -> r.out() == back).max(java.util.Comparator.comparingInt(Run::length)).orElseThrow();
        int u = rear.length() / 2 + side * Math.min(5, Math.max(0, rear.length() / 2 - 14));
        Keep keep = new Keep(mason, Site.span(rear, u - 8, u + 8, -13, 3), level, front);
        ward.take(keep.shape.grow(1));
        Chamber chamber = Chamber.choose(random, true);
        boolean[] answer = Chamber.answer(random);
        keep.raise(rear.along().getAxis() == right.getAxis() && side > 0 ? rear.along().getOpposite() : rear.along(), chamber, answer);

        Ward.Plot hall = ward.plot(11, 21, 4, random);
        if (hall == null) hall = ward.plot(9, 15, 4, random);
        if (hall == null) hall = ward.plot(9, 11, 4, random);
        if (hall != null) Halls.great(ward, hall, plan, AncientCastleDesigner.hallTable(condition));
        List<int[]> doors = new ArrayList<>();
        doors.add(keep.door);

        Ward.Plot chapel = ward.plot(9, 13, 2, random);
        if (chapel != null) Halls.chapel(ward, chapel);

        for (int i = 0; i < 2; i++) {
            Ward.Plot store = ward.plot(6, 8, 6, random);
            if (store != null) Halls.leanTo(ward, store, i, random);
        }
        Yard.well(ward, random);

        int[] gate = ward.gateInside();
        for (int[] d : doors) ward.path(gate[0], gate[1], d[0], d[1]);

        BlockPos mouth = new BlockPos(keep.cryptMouth[0], keep.under + 1, keep.cryptMouth[1]);
        AncientRooms.crypt(plan, mouth, keep.cryptWay, 10, voice, random,
            AncientCastleDesigner.alcoveTable(condition), AncientCastleDesigner.garrison(palette), true);
        chamber.clue(mason, mouth, keep.cryptWay, answer);

        List<Ruin.Weak> weak = new ArrayList<>(ward.weak);
        weak.addAll(keep.weak);
        Ruin.apply(plan, land, voice, weak, level, mason.kept, random);
        Yard.digs(ward, plan, condition, random);
        Shape crypt = Site.span(keep.cryptRun(), 0, 4, -2, 18);
        Yard.garrison(ward, plan, palette, condition, random, keep.shape.and(crypt).grow(4));
        Settle.joints(plan);
    }
}
