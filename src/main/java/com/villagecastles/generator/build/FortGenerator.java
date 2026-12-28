package com.villagecastles.generator.build;

import com.villagecastles.generator.ancient.HeightField;
import com.villagecastles.generator.ancient.Plan;
import com.villagecastles.generator.build.Shape.Run;
import com.villagecastles.generator.villager.VillagerPalette;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

import java.util.Comparator;

/**
 * The walled fort: a manor, a bunkhouse and a well inside one small ward, its gate a passage under a roofed room. The
 * castle seat's younger sibling, for a village that has something to guard and nobody grand to live there.
 */
public final class FortGenerator {

    private FortGenerator() {}

    public static void draw(Plan plan, BlockPos anchor, Direction front, HeightField land, VillagerPalette palette, RandomSource random) {
        VillagerVoice voice = new VillagerVoice(palette);
        Mason mason = new Mason(plan, land, voice);
        int cx = anchor.getX(), cz = anchor.getZ();
        int level = mason.groundUnder(Shape.square(cx, cz, 9), 0.6);
        Ward ward = new Ward(mason, Shape.square(cx, cz, 14), level, front, new Ward.Build(5, 3, 4, 4, 7, 99, false, false));
        ward.raise(random, true);

        int side = random.nextBoolean() ? 1 : -1;
        Direction back = front.getOpposite();
        Run rear = ward.outline.runs().stream().filter(r -> r.out() == back).max(Comparator.comparingInt(Run::length)).orElseThrow();
        int u = rear.length() / 2 + side * 3;
        Manor manor = new Manor(mason, Site.span(rear, u - 5, u + 5, -15, -5), level, front);
        ward.take(manor.shape.grow(2));
        manor.raise(voice);
        int[] gate = ward.gateInside();
        ward.path(gate[0], gate[1], manor.door[0], manor.door[1]);

        Ward.Plot house = null;
        for (int[] size : new int[][] {{7, 9}, {6, 9}, {6, 8}, {5, 8}, {5, 7}}) if (house == null) house = ward.plot(size[0], size[1], 4, random);
        if (house != null) SeatGenerator.household(ward, house, voice, 2);
        Yard.well(ward, random);
        Ward.Plot shed = ward.plot(4, 6, 6, random);
        if (shed != null) Halls.leanTo(ward, shed, random.nextInt(2), random);
        Yard.lamps(ward, random);
        Settle.joints(plan);
    }
}
