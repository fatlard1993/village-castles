package com.villagecastles.generator.build;

import com.villagecastles.generator.ancient.Condition;
import com.villagecastles.generator.ancient.Plan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/** What stands in the open: a well with a roof over it, and the ground worth brushing. */
final class Yard {

    private Yard() {}

    static Shape well(Ward ward, RandomSource random) {
        Shape spot = ward.place(5, 5, -2, random);
        if (spot == null) return null;
        Mason m = ward.mason;
        int x = spot.midX(), z = spot.midZ(), y = ward.level;
        m.layer(spot, y, m.voice.trimStone().block());
        for (int d = 1; d <= 6; d++) {
            int depth = y - d;
            Shape.square(x, z, 1).each((px, pz) -> m.set(px, depth, pz, m.voice.foot(px, depth, pz)));
            m.set(x, depth, z, Blocks.WATER.defaultBlockState());
        }
        m.set(x, y, z, Blocks.WATER.defaultBlockState());
        for (Direction d : Direction.Plane.HORIZONTAL) {
            m.set(x + d.getStepX(), y + 1, z + d.getStepZ(), m.voice.footStone().slab());
            int px = x + d.getStepX() + d.getClockWise().getStepX(), pz = z + d.getStepZ() + d.getClockWise().getStepZ();
            m.set(px, y + 1, pz, m.voice.footStone().block());
            for (int h = 2; h <= 3; h++) m.set(px, y + h, pz, m.voice.parapet());
        }
        Roofs.spire(m, Shape.square(x, z, 1), y + 4, 1, m.voice.slateStone());
        return spot;
    }

    /** Lamp posts where the court is widest, so nobody crosses it in the dark. */
    static void lamps(Ward ward, RandomSource random) {
        Mason m = ward.mason;
        // A soul lantern throws less light than a flame, so a yard lit by them has more posts.
        int posts = m.voice.lantern().getLightEmission() < 12 ? 10 : 6;
        for (int i = 0; i < posts; i++) {
            Shape spot = ward.place(1, 1, 0, random);
            if (spot == null) return;
            int x = spot.midX(), z = spot.midZ();
            for (int h = 1; h <= 2; h++) m.set(x, ward.level + h, z, m.voice.railing());
            m.set(x, ward.level + 3, z, m.voice.lantern());
            ward.take(spot.grow(posts > 6 ? 3 : 4));
        }
    }

    /** The garrison's other cells, buried under the court clear of every way a visitor walks below it. */
    static void garrison(Ward ward, Plan plan, com.villagecastles.generator.ancient.AncientPalette palette, Condition condition,
                         RandomSource random, Shape below) {
        int count = condition.minSpawners + (condition.maxSpawners > condition.minSpawners
            ? random.nextInt(condition.maxSpawners - condition.minSpawners + 1) : 0) - 1;
        Shape used = below;
        for (int tries = 0; count > 0 && tries < 200; tries++) {
            int x = ward.court.minX() + random.nextInt(ward.court.maxX() - ward.court.minX() + 1);
            int z = ward.court.minZ() + random.nextInt(ward.court.maxZ() - ward.court.minZ() + 1);
            if (!ward.court.has(x, z) || used.has(x, z)) continue;
            used = used.and(Shape.square(x, z, 5));
            com.villagecastles.generator.ancient.AncientRooms.spawnerCell(plan, new BlockPos(x, ward.level - 4, z), palette,
                com.villagecastles.generator.ancient.AncientCastleDesigner.garrison(palette));
            count--;
        }
    }

    /** Ground worth brushing, only ever where there is open yard over it. */
    static void digs(Ward ward, Plan plan, Condition condition, RandomSource random) {
        digs(ward.court, ward::free, ward.level, plan, condition, random);
    }

    static void digs(Shape open, int level, Plan plan, Condition condition, RandomSource random) {
        digs(open, open::has, level, plan, condition, random);
    }

    private interface Open { boolean at(int x, int z); }

    private static void digs(Shape within, Open open, int level, Plan plan, Condition condition, RandomSource random) {
        int count = condition.minDigs + (condition.maxDigs > condition.minDigs ? random.nextInt(condition.maxDigs - condition.minDigs + 1) : 0);
        for (int tries = 0; count > 0 && tries < 200; tries++) {
            int x = within.minX() + random.nextInt(within.maxX() - within.minX() + 1);
            int z = within.minZ() + random.nextInt(within.maxZ() - within.minZ() + 1);
            boolean rare = random.nextInt(10) < 3;
            if (!open.at(x, z)) continue;
            plan.dig(new BlockPos(x, level, z), Blocks.SUSPICIOUS_GRAVEL.defaultBlockState(),
                rare ? BuiltInLootTables.TRAIL_RUINS_ARCHAEOLOGY_RARE : BuiltInLootTables.TRAIL_RUINS_ARCHAEOLOGY_COMMON);
            count--;
        }
    }
}
