package com.villagecastles.gametest;

import com.villagecastles.generator.ancient.HeightField;
import com.villagecastles.generator.ancient.Plan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

/** Where a player gets to from outside: walking, swimming, jumping one up, dropping three, climbing, opening doors. */
final class Walk {
	private final Function<BlockPos, BlockState> blocks;
	private final Set<BlockPos> seen = new HashSet<>();

	/** Over a plan drawn round 0, 0, on land that is not there. */
	static Walk over(Plan plan, HeightField land) {
		return new Walk(pos -> {
			for (Plan.Chest chest : plan.chests()) if (chest.pos().equals(pos)) return Blocks.CHEST.defaultBlockState();
			BlockState planned = plan.get(pos);
			if (planned != null) return planned;
			return (pos.getY() <= land.surfaceY(pos.getX(), pos.getZ()) ? Blocks.STONE : Blocks.AIR).defaultBlockState();
		}, BlockPos.ZERO, 62, List.of(new BlockPos(0, land.surfaceY(0, 60) + 1, 60)));
	}

	/** Through a world as it stands. Weed in the water is water to a swimmer. */
	static Walk through(ServerLevel level, BlockPos centre, int reach, List<BlockPos> starts) {
		return new Walk(pos -> {
			BlockState state = level.getBlockState(pos);
			boolean swum = !state.getFluidState().isEmpty() && state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
			return swum ? Blocks.WATER.defaultBlockState() : state;
		}, centre, reach, starts);
	}

	private Walk(Function<BlockPos, BlockState> blocks, BlockPos centre, int reach, List<BlockPos> starts) {
		this.blocks = blocks;
		ArrayDeque<BlockPos> next = new ArrayDeque<>(starts);
		seen.addAll(starts);
		while (!next.isEmpty()) {
			BlockPos at = next.poll();
			if (climbs(at)) { go(next, at.above()); go(next, at.below()); }
			if (climbs(at.below())) go(next, at.below());
			for (Direction side : Direction.Plane.HORIZONTAL) {
				BlockPos to = at.relative(side);
				if (Math.abs(to.getX() - centre.getX()) > reach || Math.abs(to.getZ() - centre.getZ()) > reach) continue;
				go(next, to);
				if (open(at.above(2))) go(next, to.above());
				if (!open(to) || !open(to.above())) continue;
				for (int drop = 1; drop <= 3; drop++) {
					if (stands(to.below(drop))) { go(next, to.below(drop)); break; }
					if (!open(to.below(drop))) break;
				}
			}
		}
	}

	boolean beside(BlockPos what) {
		for (Direction side : Direction.Plane.HORIZONTAL) for (int up = -1; up <= 1; up++) {
			if (seen.contains(what.relative(side).above(up))) return true;
		}
		return false;
	}

	/** Walls a chest in and walks again: a walk that still gets there goes through walls, and reaching anything said nothing. */
	static void stopsAtWalls(ServerLevel level, BlockPos chest, Supplier<Walk> again) {
		Map<BlockPos, BlockState> was = new LinkedHashMap<>();
		for (BlockPos pos : BlockPos.betweenClosed(chest.offset(-2, -2, -2), chest.offset(2, 3, 2))) {
			BlockPos off = pos.subtract(chest);
			if (Math.abs(off.getX()) == 2 || Math.abs(off.getZ()) == 2 || off.getY() == -2 || off.getY() == 3) was.put(pos.immutable(), level.getBlockState(pos));
		}
		was.keySet().forEach(pos -> level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2 | 16));
		boolean reached = again.get().beside(chest);
		was.forEach((pos, state) -> level.setBlock(pos, state, 2 | 16));
		if (reached) throw new AssertionError("a chest walled in on every side was reached all the same: the walk goes through walls");
	}

	private void go(ArrayDeque<BlockPos> next, BlockPos to) {
		if (stands(to) && seen.add(to)) next.add(to);
	}

	private double top(BlockPos pos) {
		BlockState state = blocks.apply(pos);
		if (state.getBlock() instanceof DoorBlock || state.getBlock() instanceof FenceGateBlock) return 0;
		var shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
		return shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
	}

	private boolean open(BlockPos pos) { return top(pos) <= 0.13; }

	private boolean climbs(BlockPos pos) {
		BlockState state = blocks.apply(pos);
		return state.getBlock() instanceof LadderBlock || state.is(Blocks.WATER);
	}

	private boolean stands(BlockPos pos) {
		if (climbs(pos)) return open(pos.above());
		if (!open(pos.above())) return false;
		double top = top(pos);
		if (blocks.apply(pos).getBlock() instanceof StairBlock || top > 0.13 && top <= 0.51) return open(pos.above(2));
		if (top > 0.13) return false;
		double under = top(pos.below());
		return under >= 0.9 && under <= 1.01 || climbs(pos.below());
	}
}
