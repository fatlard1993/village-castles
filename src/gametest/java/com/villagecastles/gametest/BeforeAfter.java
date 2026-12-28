package com.villagecastles.gametest;

import com.villagecastles.generator.Drawing;
import com.villagecastles.generator.ancient.AncientCastleDesigner;
import com.villagecastles.generator.ancient.Condition;
import com.villagecastles.generator.ancient.HeightField;
import com.villagecastles.generator.ancient.HeightSampler;
import com.villagecastles.generator.ancient.Landform;
import com.villagecastles.generator.ancient.LandformSurvey;
import com.villagecastles.generator.ancient.Plan;
import com.villagecastles.generator.villager.VillagerCastleDesigner;
import com.villagecastles.worldgen.AncientCastlePiece;
import justfatlard.pandorical.gametest.Pictures;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashMap;
import java.util.Map;

/** Old and new drawings of one castle on one piece of real ground, from the same spots. Pictures only. */
public final class BeforeAfter implements FabricClientGameTest {

	/** A view: where the eye is and what it looks at, both from the castle's anchor. */
	private record View(String name, double x, double y, double z, double tx, double ty, double tz) {}

	private final Map<BlockPos, BlockState> before = new LinkedHashMap<>();
	private Plan standing;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!Pictures.wanted()) return;
		// No villages: a castle never comes with the land where one stands, and this hill has one.
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(creation -> {
			creation.setSeed("2");
			creation.setGenerateStructures(false);
			creation.setAllowCommands(true);
			creation.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
		}).create()) {
			Pictures.stage(context, world.getServer(), 3500);
			BlockPos hill = new BlockPos(607, 127, 1650);
			Direction[] gate = new Direction[1];
			world.getServer().runOnServer(s -> gate[0] = gentlest(s.overworld(), hill));
			View[] outside = {
				new View("air", 50, 46, 58, 0, 6, 0), new View("eye", 14, 4, 60, 0, 13, 0)};
			for (Drawing drawing : Drawing.values()) {
				String tag = drawing == Drawing.FIRST ? "old" : "new";
				for (Condition condition : new Condition[] {Condition.WEATHERED, Condition.RUINED}) {
					raise(context, world, hill, true, level -> ancient(level, hill, gate[0], condition, drawing));
					shoot(context, world, hill, "citadel-" + condition.id() + "-" + tag, gate[0], outside);
					if (drawing == Drawing.SECOND && condition == Condition.WEATHERED) {
						shoot(context, world, hill, "citadel-inside", gate[0],
							new View("walk", -20, 13, 20, 0, 9, -14));
						stand(context, world, "citadel-inside-throne", Lookout.throne(standing, gate[0]));
					}
					inside(context, world, hill, "citadel-" + condition.id() + "-" + tag + "-court");
					clear(world);
				}
			}
			BlockPos[] flat = new BlockPos[1];
			world.getServer().runOnServer(s -> flat[0] = Pictures.flattest(s.overworld(), new BlockPos(0, 64, 0), "minecraft:plains", 1200, 44));
			if (flat[0] == null) throw new AssertionError("no plains within reach to stand a castle on");
			BlockPos field = flat[0].below();
			for (Drawing drawing : Drawing.values()) {
				raise(context, world, field, false, level -> villager(level, field, drawing));
				shoot(context, world, field, "seat-" + (drawing == Drawing.FIRST ? "old" : "new"), Direction.SOUTH,
					new View("air", 36, 34, 42, 0, 4, 0), new View("eye", 10, 3, 40, 0, 9, 0));
				inside(context, world, field, "seat-" + (drawing == Drawing.FIRST ? "old" : "new") + "-court");
				clear(world);
			}
		}
		context.waitTicks(10);
	}

	private static Plan ancient(ServerLevel level, BlockPos at, Direction gate, Condition condition, Drawing drawing) {
		LandformSurvey.Site site = new LandformSurvey.Site(Landform.PLATEAU, at, Landform.PLATEAU.radius, gate);
		HeightField field = LandformSurvey.sampleField(HeightSampler.live(level), site);
		return AncientCastleDesigner.draw(site, condition, field, "temperate", 7, drawing);
	}

	private static Plan villager(ServerLevel level, BlockPos at, Drawing drawing) {
		LandformSurvey.Site site = new LandformSurvey.Site(Landform.HILLTOP, at, 22, Direction.SOUTH);
		HeightField field = LandformSurvey.sampleField(HeightSampler.live(level), site);
		return VillagerCastleDesigner.draw(new VillagerCastleDesigner.Site(at, VillagerCastleDesigner.Size.LARGE, Direction.SOUTH), field, "plains", 7, drawing);
	}

	private void raise(ClientGameTestContext context, TestSingleplayerContext world, BlockPos at, boolean ancient, java.util.function.Function<ServerLevel, Plan> draw) {
		// The camera comes first, so the ground is there to be measured.
		Pictures.look(world.getServer(), Vec3.atCenterOf(at.above(40)), Vec3.atCenterOf(at));
		Pictures.settle(context, world.getConnection());
		world.getServer().runOnServer(s -> {
			ServerLevel level = s.overworld();
			for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) level.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
			Pictures.clearAround(level, at, 60, 50);
			draw.apply(level);
			long start = System.nanoTime();
			Plan plan = draw.apply(level);
			long drawn = System.nanoTime();
			standing = plan;
			before.clear();
			for (BlockPos pos : plan.blocks().keySet()) before.put(pos, level.getBlockState(pos));
			long placing = System.nanoTime();
			AncientCastlePiece.place(level, plan, new BoundingBox(at.getX() - 90, level.getMinY(), at.getZ() - 90, at.getX() + 90, level.getMaxY(), at.getZ() + 90),
				7, level.getRandom());
			System.out.printf("[BeforeAfter] %d blocks: drawn in %.0f ms, placed in %.0f ms%n", plan.blocks().size(), (drawn - start) / 1e6, (System.nanoTime() - placing) / 1e6);
		});
	}

	/** The ground put back as it was, for the next castle to stand on. */
	private void clear(TestSingleplayerContext world) {
		world.getServer().runOnServer(s -> {
			ServerLevel level = s.overworld();
			// Emptied first, or their loot lies about the next castle's yard.
			for (BlockPos pos : before.keySet()) if (level.getBlockEntity(pos) instanceof net.minecraft.world.Container box) box.clearContent();
			for (BlockPos pos : before.keySet()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
			before.forEach((pos, state) -> level.setBlock(pos, state, 2 | 16));
		});
	}

	/** The side the ground runs level on, where the road up would come. */
	private static Direction gentlest(ServerLevel level, BlockPos at) {
		Direction best = Direction.SOUTH;
		double least = Double.MAX_VALUE;
		HeightSampler land = HeightSampler.live(level);
		for (Direction way : Direction.Plane.HORIZONTAL) {
			double sum = 0;
			for (int out = 28; out <= 64; out += 4) sum += Math.abs(land.floor(at.getX() + way.getStepX() * out, at.getZ() + way.getStepZ() * out) - at.getY());
			if (sum < least) { least = sum; best = way; }
		}
		return best;
	}

	private void inside(ClientGameTestContext context, TestSingleplayerContext world, BlockPos at, String name) {
		Lookout.Stand[] found = new Lookout.Stand[1];
		world.getServer().runOnServer(s -> found[0] = Lookout.court(standing, at, 22, s.overworld()::getBlockState));
		stand(context, world, name, found[0]);
	}

	private static void stand(ClientGameTestContext context, TestSingleplayerContext world, String name, Lookout.Stand stand) {
		if (stand == null) throw new AssertionError("nowhere to stand for " + name);
		Pictures.look(world.getServer(), stand.feet(), stand.at());
		Pictures.shoot(context, world.getConnection(), name);
	}

	/** Views are given as if the gate faced south, and turned with it. */
	private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, BlockPos at, String name, Direction gate, View... views) {
		float turn = (float) Math.toRadians(-gate.toYRot());
		for (View v : views) {
			Vec3 o = Vec3.atBottomCenterOf(at);
			Vec3 from = o.add(new Vec3(v.x, v.y, v.z).yRot(turn));
			if (v.name.equals("eye")) {
				Vec3 spot = from;
				double[] ground = new double[1];
				world.getServer().runOnServer(s -> ground[0] = Pictures.ground(s.overworld(), (int) Math.floor(spot.x), (int) Math.floor(spot.z)).getY());
				from = new Vec3(from.x, Math.max(ground[0] + 1, from.y), from.z);
			}
			Pictures.look(world.getServer(), from, o.add(new Vec3(v.tx, v.ty, v.tz).yRot(turn)));
			Pictures.shoot(context, world.getConnection(), name + "-" + v.name);
		}
	}
}
