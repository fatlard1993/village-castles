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
 * The lone tower on a peak: four storeys over a walled ledge, and a fire at the top for whoever is still looking.
 */
public final class EyrieTowerGenerator {

    private EyrieTowerGenerator() {}

    public static void draw(Plan plan, LandformSurvey.Site site, HeightField land, AncientPalette palette,
                            Condition condition, RandomSource random) {
        AncientVoice voice = new AncientVoice(palette);
        Mason mason = new Mason(plan, land, voice);
        int cx = site.anchor().getX(), cz = site.anchor().getZ();
        int level = mason.groundUnder(Shape.square(cx, cz, 6), 0.75);
        // The door faces whichever way is the shortest climb: on a peak the surveyed one may be a sheer drop.
        Direction front = site.facing();
        for (Direction side : Direction.Plane.HORIZONTAL) if (mason.descent(cx, cz, side, 12, level, 24) < mason.descent(cx, cz, front, 12, level, 24)) front = side;
        Direction gate = front, back = front.getOpposite();

        // The ledge: level ground made where there was none, wider before the door than behind it.
        Shape ledge = Shape.square(cx + front.getStepX() * 2, cz + front.getStepZ() * 2, 10);
        ledge.each((x, z) -> {
            int ground = land.surfaceY(x, z);
            for (int y = Math.min(ground - 3, level - 2); y < level; y++) mason.set(x, y, z, voice.foot(x, y, z));
            mason.set(x, level, z, voice.yard(x, z));
            for (int y = level + 1; y <= Math.max(ground + 3, level + 4); y++) mason.set(x, y, z, Mason.AIR);
        });
        mason.batter(ledge, 1, level - 1);
        mason.coping(ledge, level + 1);
        Run way = null;
        for (Run run : ledge.runs()) if (run.out() == gate) way = run;
        int mid = way.length() / 2;
        mason.doorway(way, mid, level, 3, 3, 1);
        mason.steps(way, mid, level, 3, 24);
        for (int u : new int[] {mid - 2, mid + 2}) { mason.set(way.x(u), level + 5, way.z(u), voice.lantern()); }

        Donjon tower = new Donjon(mason, cx - front.getStepX(), cz - front.getStepZ(), level, front, 4, Donjon.Crown.BEACON);
        tower.raise(back, Chamber.choose(random, false), Chamber.answer(random), false);
        tower.cell(palette);

        List<Ruin.Weak> weak = new ArrayList<>(tower.weak);
        Ruin.apply(plan, land, voice, weak, level, mason.kept, random);
        tower.topple();
        Yard.digs(ledge.shrink(1).minus(tower.shape.grow(2)), level, plan, condition, random);
        Settle.joints(plan);
    }
}
