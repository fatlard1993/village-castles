package com.villagecastles.generator.ancient;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Everything one ancient castle places, resolved to absolute world positions before any of it is
 * written.
 *
 * <p>A castle is wider than a chunk. Its piece's {@code postProcess} is called once per overlapping
 * chunk and may only touch blocks inside the chunk it was handed, so the whole castle is drawn into
 * a plan from a stored seed and each chunk writes the subset that lands inside it. The plan is
 * rebuilt from scratch per structure load; the redundant work buys generators written as
 * straight-line code with an ordinary sequential {@code RandomSource} instead of forcing every
 * decision to be a pure function of its own coordinates.
 *
 * <p>The block map is a {@link LinkedHashMap} because both of its orderings carry meaning: a later
 * {@code set} at the same position wins, so a generator can draw a wall whole and then punch a
 * doorway through it, and iteration replays insertion order, so the write sequence is identical
 * from every chunk.
 */
public final class Plan {

    /** A chest, its facing, and the loot table it rolls. Tables vary per chest, not per castle. */
    public record Chest(BlockPos pos, Direction facing, ResourceKey<LootTable> table) {}

    /** A mob spawner and what it is set to produce. */
    public record Spawner(BlockPos pos, EntityType<?> entity) {}

    /** A brushable block (suspicious sand/gravel) and the archaeology table it holds. */
    public record Dig(BlockPos pos, BlockState block, ResourceKey<LootTable> table) {}

    /**
     * A spot for a model of the whole castle, where a mod that makes models is there to make one;
     * {@code cells} is filled in once the whole plan is known (indexed x, y, z from the plan's corner), null until then.
     */
    public record Model(BlockPos pos, BlockState[][][] cells) {}

    private final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
    private final List<Chest> chests = new ArrayList<>();
    private final List<Spawner> spawners = new ArrayList<>();
    private final List<Dig> digs = new ArrayList<>();
    private final List<Model> models = new ArrayList<>();

    public void set(int x, int y, int z, BlockState state) {
        blocks.put(new BlockPos(x, y, z), state);
    }

    public void set(BlockPos pos, BlockState state) {
        blocks.put(pos, state);
    }

    public BlockState get(BlockPos pos) {
        return blocks.get(pos);
    }

    public boolean has(BlockPos pos) {
        return blocks.containsKey(pos);
    }

    public void chest(BlockPos pos, Direction facing, ResourceKey<LootTable> table) {
        chests.add(new Chest(pos, facing, table));
    }

    public void spawner(BlockPos pos, EntityType<?> entity) {
        spawners.add(new Spawner(pos, entity));
    }

    public void dig(BlockPos pos, BlockState block, ResourceKey<LootTable> table) {
        digs.add(new Dig(pos, block, table));
    }

    public Map<BlockPos, BlockState> blocks() {
        return blocks;
    }

    public List<Chest> chests() {
        return chests;
    }

    public List<Spawner> spawners() {
        return spawners;
    }

    public void model(BlockPos pos, BlockState[][][] cells) {
        models.add(new Model(pos.immutable(), cells));
    }

    public List<Model> models() {
        return models;
    }

    /**
     * A model spot for a castle with no great hall to hold one: the floor of a room nearest the
     * castle's middle, meaning a solid block of the castle's own with two cells of air the castle
     * carved over it and a roof somewhere above those; failing any room, the open floor nearest the
     * middle, a courtyard's. Nothing only if the castle carved no floor at all.
     */
    public void modelInARoom() {
        if (!models.isEmpty() || blocks.isEmpty()) return;
        long sx = 0, sy = 0, sz = 0;
        for (BlockPos pos : blocks.keySet()) {
            sx += pos.getX(); sy += pos.getY(); sz += pos.getZ();
        }
        BlockPos middle = new BlockPos((int) (sx / blocks.size()), (int) (sy / blocks.size()), (int) (sz / blocks.size()));
        BlockPos best = nearestFloor(middle, true);
        if (best == null) best = nearestFloor(middle, false);
        if (best != null) model(best, null);
    }

    private BlockPos nearestFloor(BlockPos middle, boolean roofed) {
        BlockPos best = null;
        for (Map.Entry<BlockPos, BlockState> entry : blocks.entrySet()) {
            BlockPos floor = entry.getKey();
            if (entry.getValue().isAir() || !entry.getValue().canOcclude()) continue;
            BlockPos spot = floor.above();
            if (!carved(spot) || !carved(spot.above()) || roofed && !roofed(spot.above(2))) continue;
            if (best == null || spot.distSqr(middle) < best.distSqr(middle)) best = spot.immutable();
        }
        return best;
    }

    /** Air the castle itself put here, a room's inside, rather than space it says nothing about. */
    private boolean carved(BlockPos pos) {
        BlockState state = blocks.get(pos);
        return state != null && state.isAir();
    }

    private boolean roofed(BlockPos from) {
        for (int up = 0; up < 8; up++) {
            BlockState state = blocks.get(from.above(up));
            if (state != null && !state.isAir()) return true;
        }
        return false;
    }

    /** The whole plan as a model, indexed x, y, z from its lowest corner. */
    public BlockState[][][] asModel() {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos pos : blocks.keySet()) {
            minX = Math.min(minX, pos.getX()); minY = Math.min(minY, pos.getY()); minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX()); maxY = Math.max(maxY, pos.getY()); maxZ = Math.max(maxZ, pos.getZ());
        }
        if (blocks.isEmpty()) return new BlockState[0][0][0];
        BlockState[][][] cells = new BlockState[maxX - minX + 1][maxY - minY + 1][maxZ - minZ + 1];
        for (Map.Entry<BlockPos, BlockState> entry : blocks.entrySet()) {
            BlockPos pos = entry.getKey();
            cells[pos.getX() - minX][pos.getY() - minY][pos.getZ() - minZ] = entry.getValue();
        }
        return cells;
    }

    public List<Dig> digs() {
        return digs;
    }
}
