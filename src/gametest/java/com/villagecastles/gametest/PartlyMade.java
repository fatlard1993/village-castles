package com.villagecastles.gametest;

import com.villagecastles.generator.BiomePalette;
import com.villagecastles.generator.ancient.Condition;
import com.villagecastles.generator.ancient.HeightField;
import com.villagecastles.generator.ancient.Landform;
import com.villagecastles.generator.ancient.LandformSurvey;
import com.villagecastles.generator.ancient.Plan;
import com.villagecastles.generator.villager.VillagerCastleDesigner;
import com.villagecastles.worldgen.AncientCastlePiece;
import com.villagecastles.worldgen.VillagerCastlePiece;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A castle half in the ground when the drawings changed is finished as it was begun. A piece saved by 1.1.11 says
 * nothing about who drew it, so one read back without that has to come out block for block as 1.1.11 drew it;
 * the sums below were taken from 1.1.11 itself. And a castle begun now reads back as the same castle.
 */
public final class PartlyMade implements FabricClientGameTest {
	private static final long SEED = 42L;

	private static final Map<String, Long> AS_1_1_11 = Map.ofEntries(
		Map.entry("plateau ruined", 4447759519044071071L),
		Map.entry("plateau crumbling", 3483237717202635252L),
		Map.entry("plateau weathered", 6790622861072193481L),
		Map.entry("plateau pristine", 9009215937513703297L),
		Map.entry("hilltop ruined", -6513986969714496282L),
		Map.entry("hilltop crumbling", -6776040349841859173L),
		Map.entry("hilltop weathered", 8621771222056285003L),
		Map.entry("hilltop pristine", -3419711041755021365L),
		Map.entry("cliff_face ruined", -1072682745367441320L),
		Map.entry("cliff_face crumbling", 7640675875823507635L),
		Map.entry("cliff_face weathered", -3960331461228871670L),
		Map.entry("cliff_face pristine", 5105429443640583178L),
		Map.entry("island ruined", 1747721363773530234L),
		Map.entry("island crumbling", 8011677723445799594L),
		Map.entry("island weathered", -4199167023098415007L),
		Map.entry("island pristine", -267688906096673080L),
		Map.entry("headland ruined", 8749252863900178699L),
		Map.entry("headland crumbling", 6488465948605523156L),
		Map.entry("headland weathered", 5436244201978783253L),
		Map.entry("headland pristine", -4886194522801585838L),
		Map.entry("ridge ruined", 4401758284545632589L),
		Map.entry("ridge crumbling", 7066581366799099182L),
		Map.entry("ridge weathered", 8827211333811405351L),
		Map.entry("ridge pristine", 4046562414578135788L),
		Map.entry("eyrie ruined", 3693322470922874918L),
		Map.entry("eyrie crumbling", 6560082771337391617L),
		Map.entry("eyrie weathered", 1642891000181923538L),
		Map.entry("eyrie pristine", 1174986289791200988L),
		Map.entry("small plains", -6271473207296494404L),
		Map.entry("small taiga", 1953077856595524691L),
		Map.entry("medium plains", 4060410723960335098L),
		Map.entry("medium taiga", 514098176368951265L),
		Map.entry("large plains", -2529172496152025584L),
		Map.entry("large taiga", -5383920490128254737L));

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runOnServer(server -> {
				var saving = StructurePieceSerializationContext.fromLevel(server.overworld());
				List<String> wrong = new ArrayList<>();
				int redrawn = 0;
				for (Landform landform : Landform.values()) for (Condition condition : Condition.values()) {
					var piece = new AncientCastlePiece(new LandformSurvey.Site(landform, new BlockPos(0, 70, 0), landform.radius, Direction.SOUTH),
						condition, "snowy", land(), SEED);
					redrawn += check(wrong, landform.id() + " " + condition.id(), piece.createTag(saving), sum(piece.draw()),
						tag -> new AncientCastlePiece(tag).draw());
				}
				for (var size : VillagerCastleDesigner.Size.values()) for (String biome : new String[] {BiomePalette.PLAINS.id, BiomePalette.TAIGA.id}) {
					var piece = new VillagerCastlePiece(new VillagerCastleDesigner.Site(new BlockPos(0, 70, 0), size, Direction.SOUTH), biome, land(), SEED);
					redrawn += check(wrong, size.id() + " " + biome, piece.createTag(saving), sum(piece.draw()), tag -> new VillagerCastlePiece(tag).draw());
				}
				if (!wrong.isEmpty()) throw new AssertionError(String.join("; ", wrong));
				if (redrawn == 0) throw new AssertionError("no castle has a second drawing, so nothing here was put to the test");
			});
		}
		context.waitTicks(10);
	}

	/** @return 1 if the castle has been redrawn since 1.1.11 */
	private static int check(List<String> wrong, String name, CompoundTag saved, long now, java.util.function.Function<CompoundTag, Plan> read) {
		if (sum(read.apply(saved)) != now) wrong.add(name + " reads back as another castle than it was begun as");
		CompoundTag old = saved.copy();
		old.remove("Drawing");
		long before = AS_1_1_11.get(name);
		if (sum(read.apply(old)) != before) wrong.add(name + " begun by 1.1.11 would be finished by another hand");
		return now != before ? 1 : 0;
	}

	/** One number for everything a plan holds, whatever order it was written in. */
	private static long sum(Plan plan) {
		long sum = 0;
		for (var entry : plan.blocks().entrySet()) sum += mix(entry.getKey(), entry.getValue().toString());
		for (var chest : plan.chests()) sum += mix(chest.pos(), "chest" + chest.facing() + chest.table().identifier());
		for (var spawner : plan.spawners()) sum += mix(spawner.pos(), "spawner");
		for (var dig : plan.digs()) sum += mix(dig.pos(), "dig" + dig.table().identifier());
		return sum;
	}

	private static long mix(BlockPos pos, String what) {
		long hash = 1125899906842597L;
		for (int i = 0; i < what.length(); i++) hash = 31 * hash + what.charAt(i);
		hash = (hash ^ pos.asLong()) * 0x9E3779B97F4A7C15L;
		return hash ^ hash >>> 32;
	}

	/** Ground with a few steps in it, the same as the sums were taken on. */
	static HeightField land() {
		int[] ground = new int[65 * 65];
		for (int i = 0; i < ground.length; i++) ground[i] = 70 + (i / 65 / 8 + i % 65 / 11) % 3;
		return new HeightField(-128, -128, 4, 65, 65, ground, ground.clone());
	}
}
