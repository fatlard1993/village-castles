package com.villagecastles.gametest;

import com.villagecastles.generator.Drawing;
import com.villagecastles.generator.ancient.AncientCastleDesigner;
import com.villagecastles.generator.ancient.Condition;
import com.villagecastles.generator.ancient.HeightField;
import com.villagecastles.generator.ancient.Landform;
import com.villagecastles.generator.ancient.LandformSurvey;
import com.villagecastles.generator.ancient.Plan;
import com.villagecastles.generator.villager.VillagerCastleDesigner;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Someone on foot can walk in from outside and reach every chest and every bed, and a castle has the chests and beds
 * it should. Walked over the plan on open ground, no world needed. The first drawings sealed chests in, so they are
 * walked too and have to fail: a walk that passed them would be finding a way through walls.
 */
public final class CastlesWalked implements FabricClientGameTest {
	private static final long[] SEEDS = {1L, 7L, 13L, 42L, 9001L};

	@Override
	public void runTest(ClientGameTestContext context) {
		context.runOnClient(client -> {
			List<String> faults = faults(Drawing.SECOND);
			if (!faults.isEmpty()) throw new AssertionError(String.join("; ", faults));
			if (faults(Drawing.FIRST).isEmpty()) throw new AssertionError("the first drawings, which seal their chests in, passed: the walk goes through walls");
		});
	}

	private static List<String> faults(Drawing drawing) {
		List<String> faults = new ArrayList<>();
		HeightField land = PartlyMade.land();
		for (long seed : SEEDS) {
			for (Condition condition : new Condition[] {Condition.WEATHERED, Condition.CRUMBLING, Condition.RUINED}) {
				for (Landform landform : Landform.values()) {
					var site = new LandformSurvey.Site(landform, new BlockPos(0, 70, 0), landform.radius, Direction.SOUTH);
					Plan plan = AncientCastleDesigner.draw(site, condition, land, "temperate", seed, drawing);
					walk(faults, landform.id() + " castle " + condition.id() + " " + seed, plan, land, landform == Landform.PLATEAU ? 2 : 1, 0);
				}
			}
			for (VillagerCastleDesigner.Size size : VillagerCastleDesigner.Size.values()) {
				var site = new VillagerCastleDesigner.Site(new BlockPos(0, 70, 0), size, Direction.SOUTH);
				int beds = switch (size) { case SMALL -> 2; case MEDIUM -> 4; case LARGE -> 8; };
				walk(faults, size.id() + " village castle " + seed, VillagerCastleDesigner.draw(site, land, "plains", seed, drawing), land, size == VillagerCastleDesigner.Size.LARGE ? 2 : 1, beds);
			}
		}
		return faults;
	}

	private static void walk(List<String> faults, String name, Plan plan, HeightField land, int chests, int beds) {
		Walk walk = new Walk(plan, land);
		if (plan.chests().size() < chests) faults.add(name + " has " + plan.chests().size() + " chests");
		for (Plan.Chest chest : plan.chests()) if (!walk.beside(chest.pos())) faults.add(name + " has a chest nobody can reach at " + chest.pos().toShortString());
		int heads = 0;
		for (var entry : plan.blocks().entrySet()) {
			if (!(entry.getValue().getBlock() instanceof BedBlock) || entry.getValue().getValue(BedBlock.PART) != BedPart.HEAD) continue;
			heads++;
			if (!walk.beside(entry.getKey())) faults.add(name + " has a bed nobody can reach at " + entry.getKey().toShortString());
		}
		if (heads != beds) faults.add(name + " has " + heads + " beds");
	}

	/** Where a player gets to from outside: walking, jumping one up, dropping three, climbing, opening doors. */
	private static final class Walk {
		private final Plan plan;
		private final HeightField land;
		private final Set<BlockPos> seen = new HashSet<>();

		Walk(Plan plan, HeightField land) {
			this.plan = plan;
			this.land = land;
			ArrayDeque<BlockPos> next = new ArrayDeque<>();
			BlockPos outside = new BlockPos(0, land.surfaceY(0, 60) + 1, 60);
			seen.add(outside);
			next.add(outside);
			while (!next.isEmpty()) {
				BlockPos at = next.poll();
				if (climbs(at)) { go(next, at.above()); go(next, at.below()); }
				if (climbs(at.below())) go(next, at.below());
				for (Direction side : Direction.Plane.HORIZONTAL) {
					BlockPos to = at.relative(side);
					if (Math.abs(to.getX()) > 62 || Math.abs(to.getZ()) > 62) continue;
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

		private void go(ArrayDeque<BlockPos> next, BlockPos to) {
			if (stands(to) && seen.add(to)) next.add(to);
		}

		private BlockState at(BlockPos pos) {
			for (Plan.Chest chest : plan.chests()) if (chest.pos().equals(pos)) return Blocks.CHEST.defaultBlockState();
			BlockState planned = plan.get(pos);
			if (planned != null) return planned;
			return (pos.getY() <= land.surfaceY(pos.getX(), pos.getZ()) ? Blocks.STONE : Blocks.AIR).defaultBlockState();
		}

		private double top(BlockPos pos) {
			BlockState state = at(pos);
			if (state.getBlock() instanceof DoorBlock || state.getBlock() instanceof FenceGateBlock) return 0;
			var shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
			return shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
		}

		private boolean open(BlockPos pos) { return top(pos) <= 0.13; }

		private boolean climbs(BlockPos pos) { return at(pos).getBlock() instanceof LadderBlock || at(pos).is(Blocks.WATER); }

		private boolean stands(BlockPos pos) {
			if (climbs(pos)) return open(pos.above());
			if (!open(pos.above())) return false;
			double top = top(pos);
			if (at(pos).getBlock() instanceof StairBlock || top > 0.13 && top <= 0.51) return open(pos.above(2));
			if (top > 0.13) return false;
			double under = top(pos.below());
			return under >= 0.9 && under <= 1.01 || climbs(pos.below());
		}
	}
}
