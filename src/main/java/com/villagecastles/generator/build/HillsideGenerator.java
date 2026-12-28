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
 * The hillside hold: a ward at the foot of the slope, a broad stair up out of it, and the great tower on a terrace
 * cut into the hill above. The land surveyed as a cliff is nearly always a long steep slope, so the castle climbs it.
 */
public final class HillsideGenerator {

    private HillsideGenerator() {}

    public static void draw(Plan plan, LandformSurvey.Site site, HeightField land, AncientPalette palette,
                            Condition condition, RandomSource random) {
        AncientVoice voice = new AncientVoice(palette);
        Mason mason = new Mason(plan, land, voice);
        int cx = site.anchor().getX(), cz = site.anchor().getZ();
        Direction up = site.facing(), front = up.getOpposite(), right = front.getClockWise();

        Shape outline = PromontoryGenerator.across(cx, cz, front, right, 16, -8, 17);
        int level = mason.groundUnder(outline, 0.5);
        Ward ward = new Ward(mason, outline, level, front, new Ward.Build(7, 3, 4, 5, 8, 99, true, false));
        ward.raise(random, true);

        // The terrace laps over the ward's back wall, and holds the hill up in front and off behind.
        Shape ledge = PromontoryGenerator.across(cx, cz, front, right, 10, -26, -5);
        int high = Math.clamp(mason.groundUnder(ledge, 0.5), level + 4, level + 9);
        ledge.each((x, z) -> {
            int ground = land.surfaceY(x, z);
            for (int y = Math.min(ground - 3, level - 2); y < high; y++) mason.set(x, y, z, voice.foot(x, y, z));
            mason.set(x, high, z, voice.yard(x, z));
            for (int y = high + 1; y <= Math.max(ground + 3, high + 6); y++) mason.set(x, y, z, Mason.AIR);
        });
        for (Run run : ledge.runs()) for (int u = 0; u < run.length(); u++) {
            int x = run.x(u), z = run.z(u), ground = land.surfaceY(run.x(u, 1), run.z(u, 1));
            for (int y = high + 1; y <= ground; y++) mason.set(x, y, z, voice.foot(x, y, z));
            mason.set(x, Math.max(high, ground) + 1, z, u % 3 == 2 ? voice.crownStone().slab() : voice.crownStone().block());
        }
        Run face = null;
        for (Run run : ledge.runs()) if (run.out() == front) face = run;
        int mid = face.length() / 2;
        for (int w = -2; w <= 2; w++) for (int h = 1; h <= 2; h++) mason.set(face.x(mid + w), high + h, face.z(mid + w), Mason.AIR);
        mason.steps(face, mid, high, 5);
        for (int side = -3; side <= 3; side += 6) {
            mason.set(face.x(mid + side), high + 1, face.z(mid + side), voice.monolith());
            mason.set(face.x(mid + side), high + 2, face.z(mid + side), voice.monolith());
            mason.set(face.x(mid + side), high + 3, face.z(mid + side), voice.lantern());
        }
        ward.take(ledge.grow(1));
        ward.take(Site.span(face, mid - 4, mid + 4, 0, high - level + 3));

        Donjon tower = new Donjon(mason, cx + up.getStepX() * 17, cz + up.getStepZ() * 17, high, front, 3, Donjon.Crown.SPIRE);
        tower.raise(up, Chamber.choose(random, false), Chamber.answer(random), false);
        tower.cell(palette);
        int[] gate = ward.gateInside();
        ward.path(gate[0], gate[1], face.x(mid, high - level + 2), face.z(mid, high - level + 2));
        Yard.well(ward, random);
        for (int i = 0; i < 2; i++) {
            Ward.Plot shed = ward.plot(4, 7, 6, random);
            if (shed != null) Halls.leanTo(ward, shed, i, random);
        }

        List<Ruin.Weak> weak = new ArrayList<>(ward.weak);
        weak.removeIf(w -> ledge.has(w.x(), w.z()));
        weak.addAll(tower.weak);
        Ruin.apply(plan, land, voice, weak, level, mason.kept, random);
        tower.topple();
        Yard.digs(ward, plan, condition, random);
        Settle.joints(plan);
    }
}
