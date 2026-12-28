package com.villagecastles.generator.build;

import com.villagecastles.generator.ancient.Plan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.block.state.properties.WallSide;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A plan is written block by block with nobody updating the neighbours, so the shapes a player's own
 * placing would have made are worked out here from the plan: steps turn at corners, walls join up.
 */
public final class Settle {

    private Settle() {}

    public static void joints(Plan plan) {
        Map<BlockPos, BlockState> turned = new LinkedHashMap<>();
        for (Map.Entry<BlockPos, BlockState> entry : plan.blocks().entrySet()) {
            BlockState state = entry.getValue();
            if (state.getBlock() instanceof StairBlock) {
                StairsShape shape = shape(plan, entry.getKey(), state);
                if (shape != state.getValue(StairBlock.SHAPE)) turned.put(entry.getKey(), state.setValue(StairBlock.SHAPE, shape));
            } else if (state.getBlock() instanceof WallBlock) {
                turned.put(entry.getKey(), wall(plan, entry.getKey(), state));
            }
        }
        turned.forEach(plan::set);
    }

    /** The game's own rule for a stair's corner, asked of the plan. */
    private static StairsShape shape(Plan plan, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(StairBlock.FACING);
        BlockState behind = plan.get(pos.relative(facing));
        if (joins(state, behind)) {
            Direction other = behind.getValue(StairBlock.FACING);
            if (other.getAxis() != facing.getAxis() && free(plan, pos, state, other.getOpposite())) {
                return other == facing.getCounterClockWise() ? StairsShape.OUTER_LEFT : StairsShape.OUTER_RIGHT;
            }
        }
        BlockState front = plan.get(pos.relative(facing.getOpposite()));
        if (joins(state, front)) {
            Direction other = front.getValue(StairBlock.FACING);
            if (other.getAxis() != facing.getAxis() && free(plan, pos, state, other)) {
                return other == facing.getCounterClockWise() ? StairsShape.INNER_LEFT : StairsShape.INNER_RIGHT;
            }
        }
        return StairsShape.STRAIGHT;
    }

    private static boolean joins(BlockState state, BlockState other) {
        return other != null && other.getBlock() instanceof StairBlock
            && other.getValue(StairBlock.HALF) == state.getValue(StairBlock.HALF);
    }

    private static boolean free(Plan plan, BlockPos pos, BlockState state, Direction side) {
        BlockState other = plan.get(pos.relative(side));
        return !joins(state, other) || other.getValue(StairBlock.FACING) != state.getValue(StairBlock.FACING);
    }

    private static BlockState wall(Plan plan, BlockPos pos, BlockState state) {
        int sides = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState other = plan.get(pos.relative(side));
            boolean joined = other != null && !other.isAir() && (other.getBlock() instanceof WallBlock
                || other.getBlock() instanceof CrossCollisionBlock
                || other.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, side.getOpposite()));
            state = state.setValue(WallBlock.PROPERTY_BY_DIRECTION.get(side), joined ? WallSide.LOW : WallSide.NONE);
            if (joined) sides |= side.getAxis() == Direction.Axis.X ? side.getStepX() > 0 ? 1 : 2 : side.getStepZ() > 0 ? 4 : 8;
        }
        BlockState above = plan.get(pos.above());
        return state.setValue(WallBlock.UP, above != null && !above.isAir() || sides != 3 && sides != 12);
    }
}
