package com.pharmapack.qms.cleaning;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.TestLogin;
import com.pharmapack.qms.cleaning.ContainmentService.Oeb;
import com.pharmapack.qms.esignature.SignatureService;
import com.pharmapack.qms.master.LineRepository;
import com.pharmapack.qms.product.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ContainmentServiceTest {

    private final ProductRepository products = mock(ProductRepository.class);
    private final SignatureService signatures = mock(SignatureService.class);
    private final ContainmentService service = new ContainmentService(products, mock(LineRepository.class), signatures, mock(AuditTrailService.class));

    @BeforeEach
    void setUp() {
        when(products.findById(1L)).thenReturn(Optional.of(Product.builder().id(1L).productCode("P-1").build()));
        when(products.save(any())).thenAnswer(i -> i.getArgument(0));
        TestLogin.as("QA");
    }

    @AfterEach
    void tearDown() { TestLogin.clear(); }

    @Test
    void qaSetsAndSignsTheClass() {
        assertEquals(3, service.classify(1L, new Oeb(3, "EHS assessment 12")).getOeb());
        verify(signatures).sign("Product", 1L, "OEB_CLASS", "OEB 3: EHS assessment 12");
        assertThrows(ResponseStatusException.class, () -> service.classify(1L, new Oeb(3, "Again")));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 6})
    void onlyClasses1To5Exist(int oeb) { assertThrows(IllegalArgumentException.class, () -> service.classify(1L, new Oeb(oeb, "x"))); }

    @Test
    void aSupervisorCannotSetIt() {
        TestLogin.as("SUPERVISOR");
        assertThrows(ResponseStatusException.class, () -> service.classify(1L, new Oeb(1, "x")));
        verify(products, never()).save(any());
    }
}
