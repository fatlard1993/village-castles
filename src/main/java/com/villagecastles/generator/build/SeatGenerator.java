package com.villagecastles.generator.build;

import com.villagecastles.generator.ancient.HeightField;
import com.villagecastles.generator.ancient.Plan;
import com.villagecastles.generator.build.Shape.Run;
import com.villagecastles.generator.build.Halls.Room;
import com.villagecastles.generator.kit.KitFurnish;
import com.villagecastles.generator.villager.VillagerPalette;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

import java.util.Comparator;

/**
 * The seat: a whole village's worth of castle. A walled court with a gatehouse, timber-topped towers, a manor
 * keep at the back, a great hall, a house for the household, and the working yard between them.
 */
public final class SeatGenerator {

    private SeatGenerator() {}

    public static void draw(Plan plan, BlockPos anchor, Direction front, HeightField land, VillagerPalette palette, RandomSource random) {
        VillagerVoice voice = new VillagerVoice(palette);
        Mason mason = new Mason(plan, land, voice);
        int cx = anchor.getX(), cz = anchor.getZ();
        int level = mason.groundUnder(Shape.square(cx, cz, 12), 0.6);
        Shape outline = Ward.fit(land, cx, cz, level, 19, 21, 3, 1, random);
        Ward ward = new Ward(mason, outline, level, front, new Ward.Build(6, 3, 5, 4, 8, 99, false, true));
        ward.raise(random, true);

        int side = random.nextBoolean() ? 1 : -1;
        Direction back = front.getOpposite();
        Run rear = outline.runs().stream().filter(r -> r.out() == back).max(Comparator.comparingInt(Run::length)).orElseThrow();
        int u = rear.length() / 2 + side * Math.min(5, Math.max(0, rear.length() / 2 - 11));
        Manor manor = new Manor(mason, Site.span(rear, u - 5, u + 5, -15, -5), level, front);
        ward.take(manor.shape.grow(2));
        manor.raise(voice);
        int[] gate = ward.gateInside();
        ward.path(gate[0], gate[1], manor.door[0], manor.door[1]);

        // The hall and the beds come before everything else in the yard, the hall as long as leaves room for them.
        Ward.Plot hall = null, house = null;
        Shape open = ward.taken();
        for (int[] size : new int[][] {{9, 17}, {9, 13}, {9, 11}, {7, 11}}) {
            for (int tries = 0; tries < 3 && house == null; tries++) {
                ward.giveBack(open);
                hall = ward.plot(size[0], size[1], 4, random);
                if (hall == null) break;
                house = ward.plot(8, 11, 4, random);
                if (house == null) house = ward.plot(7, 11, 4, random);
            }
            if (house != null) break;
        }
        if (hall != null) Halls.great(ward, hall, plan, BuiltInLootTables.VILLAGE_WEAPONSMITH);
        if (house != null) household(ward, house, voice, 6);

        Ward.Plot shed = ward.plot(5, 8, 6, random);
        if (shed != null) Halls.leanTo(ward, shed, 0, random);
        Yard.well(ward, random);
        Ward.Plot stable = ward.plot(5, 7, 6, random);
        if (stable != null) Halls.leanTo(ward, stable, 1, random);
        Yard.lamps(ward, random);
        Settle.joints(plan);
    }

    /** Beds along the walls, heads to them, as many as the garrison has. */
    static void household(Ward ward, Ward.Plot plot, VillagerVoice voice, int most) {
        Mason m = ward.mason;
        VillagerPalette p = voice.palette();
        Room r = Halls.shell(ward, plot, 5, 4, voice.slateStone());
        int level = ward.level, beds = 0;
        Shape inside = plot.shape().shrink(1);
        for (Run run : inside.runs()) {
            if (run.length() < (most > 2 ? 8 : 4)) continue;
            for (int u = 0; u < run.length() && beds < most; u += 2) {
                int x = run.x(u), z = run.z(u);
                if (r.nearDoor(x, z, 2) || r.nearDoor(run.x(u, -1), run.z(u, -1), 2)) continue;
                KitFurnish.bed(m.plan, new BlockPos(run.x(u, -1), level, run.z(u, -1)), run.out(), p.bed());
                beds++;
            }
        }
        for (int d = -r.length() + 2; d <= r.length() - 2; d += 3) {
            for (int a = -r.half(); a <= r.half() + 1; a++) if (inside.has(r.x(d, a), r.z(d, a))) m.set(r.x(d, a), level + 5, r.z(d, a), voice.beamAlong(r.across().getAxis()));
            m.set(r.x(d, 0), level + 4, r.z(d, 0), voice.lantern());
        }
    }
}
