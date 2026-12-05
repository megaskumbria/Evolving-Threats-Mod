package com.example.piglin;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The Nether band's wait only moves earlier. 14 days already booked must not become 16
 * because a later trip rolled a longer number.
 */
class NetherBandScheduleTest {

	@Test
	void firstAppointmentWhenNoneExists() {
		assertEquals(24L, NetherBandSchedule.shorten(-1L, 10L, 14));
	}

	@Test
	void secondTripPullsALongWaitForward() {
		assertEquals(15L, NetherBandSchedule.shorten(26L, 10L, 5));
	}

	@Test
	void doesNotPushAShorterWaitBack() {
		assertEquals(12L, NetherBandSchedule.shorten(12L, 10L, 6));
	}
}
