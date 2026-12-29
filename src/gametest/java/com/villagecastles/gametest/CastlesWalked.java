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
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;

import java.util.ArrayList;
import java.util.List;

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
		Walk walk = Walk.over(plan, land);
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
}
