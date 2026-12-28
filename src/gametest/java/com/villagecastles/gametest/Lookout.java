package com.villagecastles.gametest;

import com.villagecastles.generator.ancient.Plan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.function.Function;

/** Where to stand inside a castle to see it: found in the castle as built, since no two are laid out alike. */
final class Lookout {
	private Lookout() {}

	/** Feet, and what to look at. */
	record Stand(Vec3 feet, Vec3 at) {}

	/** In the open, on the ground, with the widest view of the most castle. */
	static Stand court(Plan plan, BlockPos anchor, int reach, Function<BlockPos, BlockState> world) {
		Stand best = null;
		double most = 0;
		for (int dx = -reach; dx <= reach; dx += 2) for (int dz = -reach; dz <= reach; dz += 2) {
			for (int dy = -2; dy <= 4; dy++) {
				BlockPos feet = anchor.offset(dx, dy, dz);
				if (!plan.has(feet) || !world.apply(feet).isAir() || !world.apply(feet.above()).isAir() || world.apply(feet.below()).isAir()) continue;
				boolean open = true;
				for (int up = 2; up < 30 && open; up++) open = world.apply(feet.above(up)).isAir();
				if (!open) continue;
				Vec3 eye = Vec3.atBottomCenterOf(feet).add(0, 1.62, 0);
				for (int turn = 0; turn < 360; turn += 15) {
					double sum = 0;
					boolean near = false;
					for (int side = -40; side <= 40; side += 10) for (int tilt = -10; tilt <= 40; tilt += 10) {
						double far = far(eye, turn + side, tilt, world);
						near |= far < 5 && tilt >= 0;
						// Sky is worth little: the picture is of the castle.
						sum += far > 40 ? 6 : Math.min(far, 26);
					}
					if (!near && sum > most) {
						most = sum;
						best = new Stand(Vec3.atBottomCenterOf(feet), eye.add(way(turn, 12).scale(20)).add(0, -1.62, 0));
					}
				}
			}
		}
		return best;
	}

	/** At the door end of the throne room, facing the throne. It is under the library, whose lectern is on its axis. */
	static Stand throne(Plan plan, Direction front) {
		Direction back = front.getOpposite();
		for (var entry : plan.blocks().entrySet()) {
			if (!entry.getValue().is(Blocks.LECTERN)) continue;
			BlockPos column = entry.getKey().relative(back, 7);
			for (int down = 1; down < 12; down++) {
				BlockState state = plan.get(column.below(down));
				if (state == null || !(state.getBlock() instanceof StairBlock)) continue;
				BlockPos throne = column.below(down);
				return new Stand(Vec3.atBottomCenterOf(throne.relative(front, 8).below()), Vec3.atBottomCenterOf(throne));
			}
		}
		return null;
	}

	private static Vec3 way(double turn, double tilt) {
		double yaw = Math.toRadians(turn), pitch = Math.toRadians(tilt);
		return new Vec3(-Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
	}

	private static double far(Vec3 eye, double turn, double tilt, Function<BlockPos, BlockState> world) {
		Vec3 way = way(turn, tilt);
		for (double d = 0.5; d <= 40; d += 0.5) if (!world.apply(BlockPos.containing(eye.add(way.scale(d)))).isAir()) return d;
		return 41;
	}
}
