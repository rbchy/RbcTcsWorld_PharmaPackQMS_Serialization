package com.pharmapack.qms.product;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.esignature.SignatureService;
import com.pharmapack.qms.product.YieldLimitService.Limits;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class YieldLimitServiceTest {

    private final ProductRepository products = mock(ProductRepository.class);
    private final SignatureService signatures = mock(SignatureService.class);
    private final AuditTrailService audit = mock(AuditTrailService.class);
    private final YieldLimitService service = new YieldLimitService(products, signatures, audit);
    private final Product product = Product.builder().id(1L).productCode("P-1").productName("Tablet").build();

    @BeforeEach
    void setUp() {
        TestLogin.as("QA");
        when(products.findById(1L)).thenReturn(Optional.of(product));
        when(products.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @AfterEach
    void tearDown() { TestLogin.clear(); }

    private static Limits limits(String min, String max) {
        return new Limits(min == null ? null : new BigDecimal(min), max == null ? null : new BigDecimal(max), "Validation report");
    }

    @Test
    void limitsAreSignedAndCanBeRemoved() {
        service.set(1L, limits("97.5", "101"));
        assertEquals(new BigDecimal("97.5"), product.getYieldMin());
        verify(signatures).sign("Product", 1L, "YIELD_LIMITS", "97.5-101 %: Validation report");
        verify(audit).log("UPDATE", "Product", 1L, "yieldLimits", "general limits", "97.5-101 %: Validation report");
        assertThrows(ResponseStatusException.class, () -> service.set(1L, limits("97.50", "101.00")));
        assertNull(service.set(1L, limits(null, null)).getYieldMin());
    }

    @ParameterizedTest
    @CsvSource({"0, 100", "100, 95", "95, 95", "95, 111", "95,", ", 100", "95.001, 100"})
    void impossibleLimitsAreRefused(String min, String max) {
        assertThrows(IllegalArgumentException.class, () -> service.set(1L, limits(min, max)));
        verifyNoInteractions(signatures);
    }

    @Test
    void onlyQaSetsLimits() {
        TestLogin.as("SUPERVISOR");
        assertThrows(ResponseStatusException.class, () -> service.set(1L, limits("90", "100")));
        assertNull(product.getYieldMin());
    }

    @Test
    void theProductFormCannotSetLimits() throws Exception {
        Product sent = new ObjectMapper().readValue("{\"productCode\":\"P-2\",\"yieldMin\":1,\"yieldMax\":110}", Product.class);
        assertEquals("P-2", sent.getProductCode());
        assertNull(sent.getYieldMin());
        assertNull(sent.getYieldMax());
    }
}
