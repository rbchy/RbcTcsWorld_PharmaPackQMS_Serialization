package com.pharmapack.qms.dashboard;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class DashboardControllerTest {

    @Test
    void aPercentageIsRoundedToOneDecimal() {
        assertEquals(new BigDecimal("66.7"), DashboardController.percent(new BigDecimal("2"), new BigDecimal("3")));
    }

    @Test
    void nothingMeasuredIsNotZeroPercent() {
        assertNull(DashboardController.percent(BigDecimal.ZERO, BigDecimal.ZERO));
    }
}
