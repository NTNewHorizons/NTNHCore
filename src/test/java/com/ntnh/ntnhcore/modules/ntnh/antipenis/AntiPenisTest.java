package com.ntnh.ntnhcore.modules.ntnh.antipenis;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.world.ChunkPosition;

import org.junit.Test;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class AntiPenisTest {

    private static final int DIRT = 3 << 4;
    private static final Shape SHAPE = new Shape(new ChunkPosition(-16, 70, 32), false);
    private final Map<ChunkPosition, Integer> world = new HashMap<>();
    private BuildHistory history = new BuildHistory();

    private void build(Shape shape, int last) {
        for (int i = 1; i <= 5; i++) {
            ChunkPosition pos = shape.block((i + last) % 5);
            world.put(pos, DIRT);
            history.place(pos, 1, DIRT, i);
        }
    }

    private Shape check(long tick) {
        List<BuildHistory.Placement> ready = history.ready(tick);
        for (BuildHistory.Placement last : ready) {
            Shape match = history.match(last, pos -> world.getOrDefault(pos, -1), pos -> !world.containsKey(pos));
            if (match != null) return match;
        }
        return null;
    }

    @Test
    public void bothAxesAndEveryFinishingBlock() {
        for (boolean z : new boolean[] { false, true }) {
            Shape shape = new Shape(SHAPE.base, z);
            for (int last = 0; last < 5; last++) {
                world.clear();
                history = new BuildHistory();
                build(shape, last);
                Shape result = check(65);
                assertNotNull(result);
                assertEquals(shape.base, result.base);
                assertEquals(z, result.alongZ);
                assertNull(check(66));
            }
        }
    }

    @Test
    public void continuingToBuildCancelsPendingLaunch() {
        build(SHAPE, 4);
        assertNull(check(64));
        history.place(SHAPE.at(3, 0, 0), 1, DIRT, 64);
        assertNull(check(65));
        assertNull(check(124));
    }

    @Test
    public void rejectsFoundationAndRecentConstruction() {
        history.place(SHAPE.at(0, -1, 0), 1, DIRT, 0);
        build(SHAPE, 4);
        assertNull(check(65));
    }

    @Test
    public void rejectsMixedMaterialsAndInterruptedBuilds() {
        build(SHAPE, 4);
        history.place(SHAPE.block(2), 1, DIRT + 1, 6);
        world.put(SHAPE.block(2), DIRT + 1);
        assertNull(check(66));
        build(SHAPE, 4);
        history.place(SHAPE.at(4, 0, 0), 1, -1, 10);
        assertNull(check(70));
    }

    @Test
    public void neighbouringPlayersCanBuildIndependently() {
        build(SHAPE, 4);
        history.place(SHAPE.at(4, 0, 0), 2, DIRT, 6);
        assertNotNull(check(65));
    }

    @Test
    public void rejectsWallsRoofsDiagonalsAndLongerBases() {
        for (ChunkPosition obstruction : new ChunkPosition[] { SHAPE.at(1, 1, 0), SHAPE.at(0, 3, 0), SHAPE.at(1, 2, 1),
            SHAPE.at(-2, 0, 0), SHAPE.at(0, 1, -1) }) {
            world.clear();
            build(SHAPE, 4);
            world.put(obstruction, DIRT);
            assertNull(check(65));
        }
    }

    @Test
    public void rejectsOtherPlayersTerrainAndStaleOrReplacedBlocks() {
        build(SHAPE, 4);
        history.place(SHAPE.block(2), 2, DIRT, 6);
        assertNull(check(66));
        build(SHAPE, 4);
        history.remove(SHAPE.block(2));
        assertNull(check(65));
        build(SHAPE, 4);
        world.put(SHAPE.block(2), DIRT + 1);
        assertNull(check(65));
        build(SHAPE, 4);
        history.place(SHAPE.block(4), 1, DIRT, 300);
        assertNull(check(360));
    }

    @Test
    public void followsRunnerAndStopsFiringBeforeStrike() {
        Flight flight = new Flight(SHAPE);
        int shots = 0;
        for (int tick = 1; tick <= Flight.STRIKE; tick++) {
            double runnerX = SHAPE.base.chunkPosX + 4 + 0.3 * tick;
            flight.tick(runnerX, 71, 32.5);
            if (flight.firing()) {
                shots++;
                assertTrue(runnerX - flight.x < 5);
                assertTrue(flight.x > flight.prevX);
                assertTrue(flight.y > 74);
            }
            if (tick >= Flight.STRIKE - 4) assertFalse(flight.firing());
        }
        assertEquals(14, shots);
    }

    @Test
    public void startAndStrikePacketsRoundTrip() {
        ByteBuf buffer = Unpooled.buffer();
        try {
            new FlightMessage(21, SHAPE, 65535).toBytes(buffer);
            new FlightMessage(21, null, 0).toBytes(buffer);
            FlightMessage start = new FlightMessage();
            start.fromBytes(buffer);
            assertEquals(21, start.target);
            assertEquals(SHAPE.base, start.shape.base);
            assertEquals(65535, start.state);
            FlightMessage strike = new FlightMessage();
            strike.fromBytes(buffer);
            assertNull(strike.shape);
            assertEquals(21, strike.target);
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
    }
}
