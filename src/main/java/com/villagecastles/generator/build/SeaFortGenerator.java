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
 * The sea fort: a small ward whose walls stand in the water, a gabled great tower at its back, and a stone pier run
 * out from the gate, because there is no other way to come to it.
 */
public final class SeaFortGenerator {

    private static final int SEA = com.villagecastles.generator.ancient.IslandFortGenerator.SEA_LEVEL, PIER = 12;

    private SeaFortGenerator() {}

    public static void draw(Plan plan, LandformSurvey.Site site, HeightField land, AncientPalette palette,
                            Condition condition, RandomSource random) {
        AncientVoice voice = new AncientVoice(palette);
        Mason mason = new Mason(plan, land, voice);
        int cx = site.anchor().getX(), cz = site.anchor().getZ();
        Direction front = site.facing(), back = front.getOpposite(), right = front.getClockWise();
        int level = Math.max(SEA + 2, mason.groundUnder(Shape.square(cx, cz, 9), 0.6));

        Shape outline = Shape.square(cx, cz, 16);
        // Two corners taken off, whichever two, so the wall steps round the rock rather than boxing it.
        int notch = 7 + random.nextInt(2), first = random.nextInt(2) * 2 - 1;
        int nx = cx + right.getStepX() * first * 16 + front.getStepX() * 16, nz = cz + right.getStepZ() * first * 16 + front.getStepZ() * 16;
        outline = outline.minus(Shape.rect(nx, nz, nx - (right.getStepX() * first + front.getStepX()) * (notch - 1), nz - (right.getStepZ() * first + front.getStepZ()) * (notch - 1)));
        Ward ward = new Ward(mason, outline, level, front, new Ward.Build(6, 3, 5, 5, 8, 99, true, false));
        ward.raise(random, true);
        worn(plan, outline.grow(2));

        Donjon tower = new Donjon(mason, cx + back.getStepX() * 4 - right.getStepX() * first * 3, cz + back.getStepZ() * 4 - right.getStepZ() * first * 3, level, front, 2, Donjon.Crown.GABLE);
        ward.take(tower.shape.grow(2));
        tower.raise(back, Chamber.choose(random, false), Chamber.answer(random), false);
        tower.cell(palette);
        int[] gate = ward.gateInside();
        ward.path(gate[0], gate[1], tower.door[0], tower.door[1]);
        Yard.well(ward, random);
        Ward.Plot shed = ward.plot(4, 6, 6, random);
        if (shed != null) Halls.leanTo(ward, shed, 0, random);
        pier(mason, ward, condition);

        List<Ruin.Weak> weak = new ArrayList<>(ward.weak);
        weak.addAll(tower.weak);
        Ruin.apply(plan, land, voice, weak, level, mason.kept, random);
        tower.topple();
        Yard.digs(ward, plan, condition, random);
        Settle.joints(plan);
    }

    /** Stone the tide reaches is not the stone above it. */
    private static void worn(Plan plan, Shape works) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        works.each((x, z) -> {
            for (int y = SEA - 1; y <= SEA + 1; y++) {
                var state = plan.get(at.set(x, y, z));
                if (state == null || !state.isSolidRender()) continue;
                double roll = (com.villagecastles.generator.ancient.Erode.hash(911L, x, y, z) & 0xFF) / 256.0;
                if (roll < 0.45) plan.set(at.immutable(), (roll < 0.2 ? net.minecraft.world.level.block.Blocks.PRISMARINE_BRICKS : net.minecraft.world.level.block.Blocks.DARK_PRISMARINE).defaultBlockState());
            }
        });
    }

    /** Down from the gate to a deck just clear of the water, lamps at its end, a step into the sea on either side. */
    private static void pier(Mason mason, Ward ward, Condition condition) {
        Voice v = mason.voice;
        Run r = ward.gateRun;
        int g = ward.gateAt, deck = SEA + 1, drop = ward.level - deck;
        for (int out = 2; out <= 2 + drop + PIER; out++) {
            int y = Math.max(deck, ward.level - (out - 2));
            for (int w = -2; w <= 2; w++) {
                int x = r.x(g + w, out), z = r.z(g + w, out), ground = mason.land.surfaceY(x, z);
                boolean edge = Math.abs(w) == 2, pile = (out - drop) % 4 == 0;
                if (ground > y) y = ground;
                for (int h = 1; h <= 4; h++) mason.set(x, y + h, z, Mason.AIR);
                if (pile || edge && y > deck || out <= 3) for (int d = Math.min(ground, y) - 2; d < y; d++) mason.set(x, d, z, v.foot(x, d, z));
                boolean step = y > deck && out > 2;
                mason.set(x, y, z, step ? edge ? v.trimStone().block() : v.footStone().step(r.out().getOpposite()) : edge ? v.trimStone().block() : v.path(x, z));
                if (edge && (out == 2 + drop + PIER || pile && y == deck)) {
                    mason.set(x, y + 1, z, v.parapet());
                    if (out > drop + PIER - 2 || !condition.intact() && v.unit(x, 3, z, 47) < 0.5) mason.set(x, y + 2, z, v.lantern());
                }
            }
        }
        for (int side = -1; side <= 1; side += 2) for (int out = drop + PIER - 3; out <= drop + PIER - 1; out++) {
            int x = r.x(g + side * 3, out), z = r.z(g + side * 3, out);
            for (int d = mason.land.surfaceY(x, z) - 1; d < SEA; d++) mason.set(x, d, z, v.foot(x, d, z));
            mason.set(x, SEA, z, v.footStone().step(side > 0 ? r.along().getOpposite() : r.along()).setValue(net.minecraft.world.level.block.StairBlock.WATERLOGGED, true));
        }
    }
}
