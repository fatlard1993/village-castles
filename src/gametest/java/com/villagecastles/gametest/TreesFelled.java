package com.villagecastles.gametest;

import com.villagecastles.generator.ancient.HeightField;
import com.villagecastles.generator.ancient.HeightSampler;
import com.villagecastles.generator.ancient.Landform;
import com.villagecastles.generator.ancient.LandformSurvey;
import com.villagecastles.generator.ancient.Plan;
import com.villagecastles.generator.ancient.PlanPasses;
import com.villagecastles.generator.villager.VillagerCastleDesigner;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** A castle raised in a grown wood takes the trees that stand in its way, whole, and leaves the grass beside it. */
public final class TreesFelled implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runOnServer(server -> {
				var level = server.overworld();
				BlockPos anchor = level.getRespawnData().pos().below();
				var site = new VillagerCastleDesigner.Site(anchor, VillagerCastleDesigner.Size.LARGE, Direction.SOUTH);
				HeightField field = LandformSurvey.sampleField(HeightSampler.live(level),
					new LandformSurvey.Site(Landform.HILLTOP, anchor, 22, Direction.SOUTH));
				Plan plan = VillagerCastleDesigner.draw(site, field, "plains", 7L);
				// A tree in the court, taller than anything the court itself clears.
				BlockPos foot = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, anchor.offset(4, 0, 4));
				BlockPos crown = foot.above(24);
				for (int up = 0; up < 24; up++) level.setBlock(foot.above(up), Blocks.OAK_LOG.defaultBlockState(), 2);
				level.setBlock(crown, Blocks.OAK_LEAVES.defaultBlockState(), 2);
				if (plan.has(crown)) throw new AssertionError("the plan writes the tree's crown itself, so nothing here was put to the test");
				int before = plan.blocks().size();
				PlanPasses.fellTrees(plan, level);
				BlockState there = plan.get(crown);
				if (there == null || !there.isAir()) throw new AssertionError("a tree's crown is left hanging over the court");
				for (BlockPos pos : plan.blocks().keySet().stream().skip(before).toList()) {
					BlockState felled = level.getBlockState(pos);
					if (!felled.is(net.minecraft.tags.BlockTags.LOGS) && !felled.is(net.minecraft.tags.BlockTags.LEAVES)) {
						throw new AssertionError("felling took " + felled + " at " + pos.toShortString());
					}
				}
			});
		}
		context.waitTicks(10);
	}
}
