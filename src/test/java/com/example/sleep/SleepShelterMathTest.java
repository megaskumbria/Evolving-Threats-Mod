package com.example.sleep;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Bed defense without a running game.
 * The bed is at (0, 1, 0) unless a test says otherwise. Ground is stone at y = 0.
 * Light defaults to night (0). A lit block is 8 or brighter.
 */
class SleepShelterMathTest {

	/** Past RADIUS, so the walk can leave the yard. Outside this the map is unloaded. */
	private static final int MAP = 64;

	@Test
	void wakeChanceFollowsTheThreeScores() {
		assertEquals(1.00, SleepShelterMath.wakeChance(0.0, 0.0, 0.0), 1.0e-9);
		assertEquals(1.00, SleepShelterMath.wakeChance(0.0, 0.0, 25.0), 1.0e-9);
		assertEquals(0.85, SleepShelterMath.wakeChance(15.0, 0.0, 0.0), 1.0e-9);
		assertEquals(0.75, SleepShelterMath.wakeChance(25.0, 0.0, 0.0), 1.0e-9);
		assertEquals(0.60, SleepShelterMath.wakeChance(25.0, 15.0, 0.0), 1.0e-9);
		assertEquals(0.50, SleepShelterMath.wakeChance(25.0, 25.0, 0.0), 1.0e-9);
		assertEquals(0.35, SleepShelterMath.wakeChance(25.0, 40.0, 0.0), 1.0e-9);
		assertEquals(0.10, SleepShelterMath.wakeChance(25.0, 40.0, 25.0), 1.0e-9);
		assertEquals(0.10, SleepShelterMath.wakeChance(25.0, 40.0, 80.0), 1.0e-9);
	}

	@Test
	void openGroundIsCertain() {
		SleepShelterMath.Defense defense = SleepShelterMath.evaluate(ground(), 0, 1, 0);
		assertEquals(0.0, defense.house(), 1.0e-9);
		assertEquals(0.0, defense.yard(), 1.0e-9);
		assertEquals(1.0, defense.wakeChance(), 1.0e-9);
		assertNull(defense.breach());
	}

	@Test
	void lightOnOpenGroundDoesNothing() {
		Grid grid = ground();
		lightAll(grid);
		SleepShelterMath.Defense defense = SleepShelterMath.evaluate(grid, 0, 1, 0);
		assertEquals(1.0, defense.wakeChance(), 1.0e-9);
		assertEquals(0.0, defense.light(), 1.0e-9);
	}

	@Test
	void aVillagerHutIsEightyFive() {
		Grid grid = ground();
		hut(grid, 3, SleepShelterMath.Kind.SOFT, SleepShelterMath.Kind.WOOD_DOOR);
		SleepShelterMath.Defense defense = SleepShelterMath.evaluate(grid, 0, 1, 0);
		assertEquals(15.0, defense.house(), 1.0e-9);
		assertEquals(0.0, defense.yard(), 1.0e-9);
		assertEquals(0.85, defense.wakeChance(), 1.0e-9);
		assertBreach(defense, 3, 1, 0, 3, 2, 0);
	}

	@Test
	void aStoneHouseWithAnIronDoorIsSeventyFive() {
		Grid grid = ground();
		hut(grid, 3, SleepShelterMath.Kind.STONE, SleepShelterMath.Kind.IRON_DOOR);
		SleepShelterMath.Defense defense = SleepShelterMath.evaluate(grid, 0, 1, 0);
		assertEquals(25.0, defense.house(), 1.0e-9);
		assertEquals(0.75, defense.wakeChance(), 1.0e-9);
		assertBreach(defense, 3, 1, 0, 3, 2, 0);
	}

	@Test
	void aWoodenDoorBeatsAStoneWall() {
		Grid grid = ground();
		hut(grid, 3, SleepShelterMath.Kind.STONE, SleepShelterMath.Kind.WOOD_DOOR);
		SleepShelterMath.Defense defense = SleepShelterMath.evaluate(grid, 0, 1, 0);
		assertEquals(15.0, defense.house(), 1.0e-9);
		assertEquals(0.85, defense.wakeChance(), 1.0e-9);
		assertBreach(defense, 3, 1, 0, 3, 2, 0);
	}

	@Test
	void aGapInTheWallBeatsTheDoor() {
		Grid grid = ground();
		hut(grid, 3, SleepShelterMath.Kind.STONE, SleepShelterMath.Kind.WOOD_DOOR);
		grid.set(3, 1, 2, SleepShelterMath.Kind.AIR);
		grid.set(3, 2, 2, SleepShelterMath.Kind.AIR);
		SleepShelterMath.Defense defense = SleepShelterMath.evaluate(grid, 0, 1, 0);
		assertEquals(0.0, defense.house(), 1.0e-9);
		assertEquals(1.0, defense.wakeChance(), 1.0e-9);
		assertNull(defense.breach());
	}

	@Test
	void aFenceAroundTheHouseAddsTheYard() {
		Grid grid = ground();
		hut(grid, 3, SleepShelterMath.Kind.STONE, SleepShelterMath.Kind.IRON_DOOR);
		ring(grid, 6, SleepShelterMath.Kind.FENCE);
		SleepShelterMath.Defense defense = SleepShelterMath.evaluate(grid, 0, 1, 0);
		assertEquals(25.0, defense.house(), 1.0e-9);
		assertEquals(15.0, defense.yard(), 1.0e-9);
		assertEquals(0.60, defense.wakeChance(), 1.0e-9);
	}

	@Test
	void aGapInTheFenceDropsTheYard() {
		Grid grid = ground();
		hut(grid, 3, SleepShelterMath.Kind.STONE, SleepShelterMath.Kind.IRON_DOOR);
		ring(grid, 6, SleepShelterMath.Kind.FENCE);
		grid.set(6, 1, 0, SleepShelterMath.Kind.AIR);
		grid.set(6, 2, 0, SleepShelterMath.Kind.AIR);
		SleepShelterMath.Defense defense = SleepShelterMath.evaluate(grid, 0, 1, 0);
		assertEquals(25.0, defense.house(), 1.0e-9);
		assertEquals(0.0, defense.yard(), 1.0e-9);
		assertEquals(0.75, defense.wakeChance(), 1.0e-9);
	}

	@Test
	void aStoneWallAroundTheHouseIsFifty() {
		Grid grid = ground();
		hut(grid, 3, SleepShelterMath.Kind.STONE, SleepShelterMath.Kind.IRON_DOOR);
		ring(grid, 6, SleepShelterMath.Kind.STONE);
		SleepShelterMath.Defense defense = SleepShelterMath.evaluate(grid, 0, 1, 0);
		assertEquals(25.0, defense.house(), 1.0e-9);
		assertEquals(25.0, defense.yard(), 1.0e-9);
		assertEquals(0.50, defense.wakeChance(), 1.0e-9);
	}

	@Test
	void aMoatOnTopOfTheWallFillsTheYard() {
		Grid grid = ground();
		hut(grid, 3, SleepShelterMath.Kind.STONE, SleepShelterMath.Kind.IRON_DOOR);
		ring(grid, 6, SleepShelterMath.Kind.STONE);
		moat(grid, 8);
		SleepShelterMath.Defense defense = SleepShelterMath.evaluate(grid, 0, 1, 0);
		assertEquals(25.0, defense.house(), 1.0e-9);
		assertEquals(40.0, defense.yard(), 1.0e-9);
		assertEquals(0.35, defense.wakeChance(), 1.0e-9);
	}

	@Test
	void aLitFortressBottomsAtTen() {
		Grid grid = ground();
		hut(grid, 3, SleepShelterMath.Kind.STONE, SleepShelterMath.Kind.IRON_DOOR);
		ring(grid, 6, SleepShelterMath.Kind.STONE);
		moat(grid, 8);
		lightAll(grid);
		SleepShelterMath.Defense defense = SleepShelterMath.evaluate(grid, 0, 1, 0);
		assertEquals(25.0, defense.house(), 1.0e-9);
		assertEquals(40.0, defense.yard(), 1.0e-9);
		assertEquals(25.0, defense.light(), 1.0e-9);
		assertEquals(0.10, defense.wakeChance(), 1.0e-9);
	}

	@Test
	void torchesWithoutAYardStopAtTen() {
		Grid grid = ground();
		hut(grid, 3, SleepShelterMath.Kind.STONE, SleepShelterMath.Kind.IRON_DOOR);
		lightAll(grid);
		SleepShelterMath.Defense defense = SleepShelterMath.evaluate(grid, 0, 1, 0);
		assertEquals(25.0, defense.house(), 1.0e-9);
		assertEquals(0.0, defense.yard(), 1.0e-9);
		assertEquals(10.0, defense.light(), 1.0e-9);
		assertEquals(0.65, defense.wakeChance(), 1.0e-9);
	}

	@Test
	void aDirtLidIsAVillagerHut() {
		Grid grid = dugout(SleepShelterMath.Kind.SOFT);
		SleepShelterMath.Defense defense = SleepShelterMath.evaluate(grid, 0, -2, 0);
		assertEquals(15.0, defense.house(), 1.0e-9);
		assertEquals(0.85, defense.wakeChance(), 1.0e-9);
		assertNotNull(defense.breach());
	}

	@Test
	void aStoneLidIsSeventyFiveAtAnyDepth() {
		Grid grid = dugout(SleepShelterMath.Kind.STONE);
		SleepShelterMath.Defense defense = SleepShelterMath.evaluate(grid, 0, -2, 0);
		assertEquals(25.0, defense.house(), 1.0e-9);
		assertEquals(0.75, defense.wakeChance(), 1.0e-9);
	}

	@Test
	void anOpenStairDownIsCertain() {
		Grid grid = dugout(SleepShelterMath.Kind.STONE);
		// Open the lid and a step so the walk can climb out.
		grid.set(0, 0, 0, SleepShelterMath.Kind.AIR);
		grid.set(1, 0, 0, SleepShelterMath.Kind.AIR);
		grid.set(1, -1, 0, SleepShelterMath.Kind.AIR);
		grid.set(1, -2, 0, SleepShelterMath.Kind.STONE);
		SleepShelterMath.Defense defense = SleepShelterMath.evaluate(grid, 0, -2, 0);
		assertEquals(0.0, defense.house(), 1.0e-9);
		assertEquals(1.0, defense.wakeChance(), 1.0e-9);
		assertNull(defense.breach());
	}

	@Test
	void upstairsWithALadderIsTheDoor() {
		Grid grid = twoStoreys(true);
		SleepShelterMath.Defense defense = SleepShelterMath.evaluate(grid, 0, 4, 0);
		assertEquals(15.0, defense.house(), 1.0e-9);
		assertEquals(0.85, defense.wakeChance(), 1.0e-9);
	}

	@Test
	void upstairsWithoutALadderBreaksTheFloorToo() {
		Grid grid = twoStoreys(false);
		SleepShelterMath.Defense defense = SleepShelterMath.evaluate(grid, 0, 4, 0);
		assertEquals(25.0, defense.house(), 1.0e-9);
		assertEquals(0.75, defense.wakeChance(), 1.0e-9);
	}

	private static void assertBreach(SleepShelterMath.Defense defense, int x, int y, int z, int x2, int y2, int z2) {
		SleepShelterMath.Breach breach = defense.breach();
		assertTrue(breach != null && breach.second());
		assertEquals(x, breach.x());
		assertEquals(y, breach.y());
		assertEquals(z, breach.z());
		assertEquals(x2, breach.x2());
		assertEquals(y2, breach.y2());
		assertEquals(z2, breach.z2());
	}

	private static Grid ground() {
		Grid grid = new Grid();
		for (int x = -MAP; x <= MAP; x++) {
			for (int z = -MAP; z <= MAP; z++) {
				grid.set(x, 0, z, SleepShelterMath.Kind.STONE);
			}
		}
		return grid;
	}

	/** Closed hut. Walls and roof, door on +X. Interior is open. */
	private static void hut(Grid grid, int wall, SleepShelterMath.Kind block, SleepShelterMath.Kind door) {
		for (int x = -wall; x <= wall; x++) {
			for (int z = -wall; z <= wall; z++) {
				grid.set(x, 3, z, block);
				if (Math.abs(x) == wall || Math.abs(z) == wall) {
					grid.set(x, 1, z, block);
					grid.set(x, 2, z, block);
				}
			}
		}
		grid.set(wall, 1, 0, door);
		grid.set(wall, 2, 0, door);
	}

	private static void ring(Grid grid, int at, SleepShelterMath.Kind kind) {
		for (int i = -at; i <= at; i++) {
			wall(grid, at, i, kind);
			wall(grid, -at, i, kind);
			wall(grid, i, at, kind);
			wall(grid, i, -at, kind);
		}
	}

	private static void wall(Grid grid, int x, int z, SleepShelterMath.Kind kind) {
		grid.set(x, 1, z, kind);
		grid.set(x, 2, z, kind);
	}

	/** One-block ditch: the floor is gone, so the night has to jump. */
	private static void moat(Grid grid, int at) {
		for (int i = -at; i <= at; i++) {
			grid.set(at, 0, i, SleepShelterMath.Kind.AIR);
			grid.set(-at, 0, i, SleepShelterMath.Kind.AIR);
			grid.set(i, 0, at, SleepShelterMath.Kind.AIR);
			grid.set(i, 0, -at, SleepShelterMath.Kind.AIR);
		}
	}

	private static void lightAll(Grid grid) {
		for (int x = -SleepShelterMath.LIGHT_RADIUS; x <= SleepShelterMath.LIGHT_RADIUS; x++) {
			for (int z = -SleepShelterMath.LIGHT_RADIUS; z <= SleepShelterMath.LIGHT_RADIUS; z++) {
				int y = grid.groundY(x, z);
				if (y != SleepShelterMath.View.NO_GROUND) {
					grid.light.put(key(x, y, z), 15);
				}
			}
		}
	}

	/** Solid ground, a 1-block room, lid on top. Bed at y = -2. */
	private static Grid dugout(SleepShelterMath.Kind lid) {
		Grid grid = new Grid();
		for (int x = -MAP; x <= MAP; x++) {
			for (int z = -MAP; z <= MAP; z++) {
				for (int y = -4; y <= 0; y++) {
					grid.set(x, y, z, y == 0 ? lid : SleepShelterMath.Kind.STONE);
				}
			}
		}
		grid.set(0, -2, 0, SleepShelterMath.Kind.AIR);
		grid.set(0, -1, 0, SleepShelterMath.Kind.AIR);
		return grid;
	}

	/**
	 * Wood house, bed upstairs. Ground floor has a wooden door.
	 * With a ladder the night walks down. Without one it breaks the floor.
	 */
	private static Grid twoStoreys(boolean ladder) {
		Grid grid = ground();
		hut(grid, 3, SleepShelterMath.Kind.SOFT, SleepShelterMath.Kind.WOOD_DOOR);
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				grid.set(x, 6, z, SleepShelterMath.Kind.SOFT);
				if (Math.abs(x) == 3 || Math.abs(z) == 3) {
					grid.set(x, 4, z, SleepShelterMath.Kind.SOFT);
					grid.set(x, 5, z, SleepShelterMath.Kind.SOFT);
				}
			}
		}
		if (ladder) {
			grid.set(0, 3, 0, SleepShelterMath.Kind.CLIMB);
			grid.set(0, 4, 0, SleepShelterMath.Kind.CLIMB);
		}
		return grid;
	}

	private static long key(int x, int y, int z) {
		return (((long) x & 0x3FFFFFFL) << 38) | (((long) y & 0xFFFL) << 26) | ((long) z & 0x3FFFFFFL);
	}

	private static final class Grid implements SleepShelterMath.View {
		final Map<Long, SleepShelterMath.Kind> kind = new HashMap<>();
		final Map<Long, Integer> light = new HashMap<>();
		final Map<Long, Integer> top = new HashMap<>();

		void set(int x, int y, int z, SleepShelterMath.Kind value) {
			kind.put(key(x, y, z), value);
			top.remove(column(x, z));
		}

		@Override
		public SleepShelterMath.Kind kind(int x, int y, int z) {
			if (Math.abs(x) > MAP || Math.abs(z) > MAP) {
				return SleepShelterMath.Kind.UNLOADED;
			}
			return kind.getOrDefault(key(x, y, z), SleepShelterMath.Kind.AIR);
		}

		@Override
		public int light(int x, int y, int z) {
			return light.getOrDefault(key(x, y, z), 0);
		}

		@Override
		public int topY(int x, int z) {
			if (Math.abs(x) > MAP || Math.abs(z) > MAP) {
				return NO_GROUND;
			}
			return top.computeIfAbsent(column(x, z), ignored -> {
				for (int y = 32; y >= -16; y--) {
					SleepShelterMath.Kind here = kind.getOrDefault(key(x, y, z), SleepShelterMath.Kind.AIR);
					if (here != SleepShelterMath.Kind.AIR) {
						return y + 1;
					}
				}
				return 1;
			});
		}

		@Override
		public int groundY(int x, int z) {
			int y = topY(x, z);
			if (y == NO_GROUND) {
				return NO_GROUND;
			}
			SleepShelterMath.Kind below = kind(x, y - 1, z);
			if (below == SleepShelterMath.Kind.AIR || below == SleepShelterMath.Kind.LAVA
					|| below == SleepShelterMath.Kind.UNLOADED) {
				return NO_GROUND;
			}
			return y;
		}

		private static long column(int x, int z) {
			return (((long) x) << 32) ^ (z & 0xffffffffL);
		}
	}
}
