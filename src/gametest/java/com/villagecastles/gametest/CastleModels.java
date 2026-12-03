package com.villagecastles.gametest;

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

import java.util.ArrayList;
import java.util.List;

/**
 * Every castle has a spot for a model of itself, which Minicraft fills when it is installed: every
 * ancient landform and every size of villager castle, in every state of repair, over a few seeds.
 * Drawn as plans on flat ground, no world needed: a plan is what a castle is before it is placed.
 */
public final class CastleModels implements FabricClientGameTest {
	private static final int GROUND = 70;
	private static final long[] SEEDS = {1L, 42L, 9001L};

	@Override
	public void runTest(ClientGameTestContext context) {
		context.runOnClient(client -> {
			HeightField flat = flat();
			List<String> without = new ArrayList<>();
			for (Landform landform : Landform.values()) {
				for (Condition condition : Condition.values()) {
					for (long seed : SEEDS) {
						Plan plan = AncientCastleDesigner.draw(new LandformSurvey.Site(landform, new BlockPos(0, GROUND, 0), landform.radius, Direction.SOUTH),
							condition, flat, "temperate", seed);
						if (plan.models().isEmpty()) without.add(landform + " " + condition + " " + seed);
					}
				}
			}
			for (VillagerCastleDesigner.Size size : VillagerCastleDesigner.Size.values()) {
				for (long seed : SEEDS) {
					Plan plan = VillagerCastleDesigner.draw(new VillagerCastleDesigner.Site(new BlockPos(0, GROUND, 0), size, Direction.SOUTH), flat, "plains", seed);
					if (plan.models().isEmpty()) without.add("villager " + size + " " + seed);
				}
			}
			if (!without.isEmpty()) throw new AssertionError("castles with no spot for their model: " + without);
		});
	}

	private static HeightField flat() {
		int width = 65, depth = 65;
		int[] ground = new int[width * depth];
		java.util.Arrays.fill(ground, GROUND);
		return new HeightField(-128, -128, 4, width, depth, ground, ground.clone());
	}
}
