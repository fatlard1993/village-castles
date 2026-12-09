package com.villagecastles.gametest;

import com.villagecastles.generator.ancient.AncientCastleDesigner;
import com.villagecastles.generator.ancient.Condition;
import com.villagecastles.generator.ancient.HeightField;
import com.villagecastles.generator.ancient.Landform;
import com.villagecastles.generator.ancient.LandformSurvey;
import com.villagecastles.generator.ancient.Plan;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;

/**
 * An ancient castle in the snow dresses its trim and paving in polished calcite bricks, worked stone
 * like every other region's accent (tuff bricks, cut sandstone, mud bricks, mossy stone bricks),
 * rather than in raw calcite. Drawn as a plan on flat ground, no world needed.
 */
public final class SnowyAncientTrim implements FabricClientGameTest {
	private static final int GROUND = 70;

	@Override
	public void runTest(ClientGameTestContext context) {
		context.runOnClient(client -> {
			int width = 65, depth = 65;
			int[] ground = new int[width * depth];
			java.util.Arrays.fill(ground, GROUND);
			HeightField flat = new HeightField(-128, -128, 4, width, depth, ground, ground.clone());
			Plan plan = AncientCastleDesigner.draw(new LandformSurvey.Site(Landform.PLATEAU, new BlockPos(0, GROUND, 0),
				Landform.PLATEAU.radius, Direction.SOUTH), Condition.PRISTINE, flat, "snowy", 42L);
			long dressed = plan.blocks().values().stream().filter(s -> s.is(Blocks.POLISHED_CALCITE_BRICKS)).count();
			long raw = plan.blocks().values().stream().filter(s -> s.is(Blocks.CALCITE)).count();
			if (dressed == 0) throw new AssertionError("a snowy ancient castle has no polished calcite brick trim (raw calcite: " + raw + ")");
			if (raw > 0) throw new AssertionError("a snowy ancient castle still lays " + raw + " raw calcite");
		});
	}
}
