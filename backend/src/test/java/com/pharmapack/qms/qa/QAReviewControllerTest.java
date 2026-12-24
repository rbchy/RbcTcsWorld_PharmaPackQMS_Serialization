package com.pharmapack.qms.qa;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.batch.*;
import com.pharmapack.qms.product.Product;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** The release of a batch rests on its FINAL review: who may give it, and in whose name. */
class QAReviewControllerTest {

    private final QAReviewRepository reviews = mock(QAReviewRepository.class);
    private final BatchRepository batches = mock(BatchRepository.class);
    private final QAReviewController controller = new QAReviewController(reviews, batches, mock(AuditTrailService.class));
    private QAReview stored;

    @BeforeEach
    void setUp() {
        Product product = Product.builder().id(1L).productCode("P-1").productName("Tablet").build();
        when(batches.findById(7L)).thenReturn(Optional.of(Batch.builder().id(7L).batchNumber("B-7").product(product).build()));
        when(reviews.save(any())).thenAnswer(i -> { stored = i.getArgument(0); stored.setId(1L); return stored; });
        when(reviews.findById(1L)).thenAnswer(i -> Optional.ofNullable(stored));
    }

    @AfterEach
    void tearDown() { TestLogin.clear(); }

    private QAReviewResponse review(String type, String decision) { return controller.create(new QAReviewController.Create(7L, type, decision, null)); }

    @ParameterizedTest
    @ValueSource(strings = {"FINAL", "LINE_CLEARANCE"})
    void anInspectorCannotGiveAReviewThatOpensTheRelease(String type) {
        TestLogin.as("INSPECTOR");
        assertEquals(403, assertThrows(ResponseStatusException.class, () -> review(type, "PASS")).getStatusCode().value());
        verify(reviews, never()).save(any());
        assertEquals("IPQC", review("IPQC", "PASS").reviewType());
    }

    @Test
    void theReviewerIsTheLoggedInPerson() {
        TestLogin.as(User.builder().id(42L).username("qa").build(), "QA");
        assertEquals(42L, review("FINAL", "PASS").reviewerId());
    }

    @Test
    void unknownTypesAndDecisionsAreRefused() {
        TestLogin.as("QA");
        assertThrows(IllegalArgumentException.class, () -> review("final", "PASS"));
        assertThrows(IllegalArgumentException.class, () -> review("FINAL", "OK"));
        assertThrows(IllegalArgumentException.class, () -> controller.create(new QAReviewController.Create(null, "IPQC", "PASS", null)));
        assertEquals("PENDING", review("FINAL", null).decision());
    }
}
