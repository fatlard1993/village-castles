package com.villagecastles.gametest;

import com.villagecastles.generator.Drawing;
import com.villagecastles.generator.ancient.AncientCastleDesigner;
import com.villagecastles.generator.ancient.Condition;
import com.villagecastles.generator.ancient.HeightSampler;
import com.villagecastles.generator.ancient.Landform;
import com.villagecastles.generator.ancient.LandformSurvey;
import com.villagecastles.generator.villager.VillagerCastleDesigner;
import com.villagecastles.gametest.BeforeAfter.View;
import justfatlard.pandorical.gametest.Pictures;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pictures of the castles {@link BeforeAfter} leaves out, old and new, each on ground the survey itself would give it.
 * The grounds were found by looking through seeds, since no one world has them all within reach.
 */
public final class EveryCastle implements FabricClientGameTest {

	/** @param front the way its gate looks, which for a hold on a hillside is away from the high side */
	private record Ground(String seed, Landform landform, BlockPos at, Direction facing, Direction front) {}

	private static final List<Ground> GROUNDS = List.of(
		new Ground("2", Landform.CLIFF_FACE, new BlockPos(518, 78, -769), Direction.EAST, Direction.WEST),
		new Ground("3", Landform.HILLTOP, new BlockPos(-651, 134, 1243), Direction.EAST, Direction.EAST),
		new Ground("8", Landform.EYRIE, new BlockPos(-3773, 124, 1810), Direction.SOUTH, Direction.SOUTH),
		new Ground("10", Landform.HEADLAND, new BlockPos(-3267, 65, -5138), Direction.NORTH, Direction.NORTH),
		new Ground("67", Landform.RIDGE, new BlockPos(-2802, 69, 2897), Direction.WEST, Direction.WEST));

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!Pictures.wanted()) return;
		Map<String, List<Ground>> worlds = new LinkedHashMap<>();
		for (Ground ground : GROUNDS) worlds.computeIfAbsent(ground.seed, s -> new ArrayList<>()).add(ground);
		worlds.forEach((seed, grounds) -> {
			try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(creation -> {
				creation.setSeed(seed);
				creation.setGenerateStructures(false);
				creation.setAllowCommands(true);
				creation.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
			}).create()) {
				Pictures.stage(context, world.getServer(), 3500);
				for (Ground ground : grounds) ancient(context, world, ground);
				if (seed.equals("2")) village(context, world);
			}
			context.waitTicks(10);
		});
	}

	private static void ancient(ClientGameTestContext context, TestSingleplayerContext world, Ground g) {
		BeforeAfter stage = new BeforeAfter();
		var site = new LandformSurvey.Site(g.landform, g.at, g.landform.radius, g.facing);
		for (Drawing drawing : Drawing.values()) {
			for (Condition condition : new Condition[] {Condition.WEATHERED, Condition.RUINED}) {
				if (drawing == Drawing.FIRST && condition == Condition.RUINED) continue;
				stage.raise(context, world, g.at, true, level -> AncientCastleDesigner.draw(site, condition,
					LandformSurvey.sampleField(HeightSampler.live(level), site), "temperate", 7, drawing));
				BeforeAfter.shoot(context, world, g.at, g.landform.id() + "-" + condition.id() + (drawing == Drawing.FIRST ? "-old" : "-new"), g.front,
					new View("air", 36, 34, 48, 0, 10, 0));
				stage.clear(world);
			}
		}
	}

	private static void village(ClientGameTestContext context, TestSingleplayerContext world) {
		BlockPos[] flat = new BlockPos[1];
		world.getServer().runOnServer(s -> flat[0] = Pictures.flattest(s.overworld(), new BlockPos(0, 64, 0), "minecraft:plains", 1200, 44));
		if (flat[0] == null) throw new AssertionError("no plains within reach to stand a castle on");
		BlockPos field = flat[0].below();
		BeforeAfter stage = new BeforeAfter();
		for (var size : new VillagerCastleDesigner.Size[] {VillagerCastleDesigner.Size.SMALL, VillagerCastleDesigner.Size.MEDIUM}) for (Drawing drawing : Drawing.values()) {
			stage.raise(context, world, field, false, level -> BeforeAfter.villager(level, field, size, drawing));
			double far = size == VillagerCastleDesigner.Size.SMALL ? 0.6 : 0.85;
			BeforeAfter.shoot(context, world, field, size.id() + (drawing == Drawing.FIRST ? "-old" : "-new"), Direction.SOUTH,
				new View("air", 32 * far, 26 * far, 38 * far, 0, 7, 0));
			stage.clear(world);
		}
	}
}
