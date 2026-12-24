package com.pharmapack.qms.product;

import com.pharmapack.qms.audit.AuditTrailService;
import org.junit.jupiter.api.*;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ProductServiceTest {

    private final ProductRepository repo = mock(ProductRepository.class);
    private final AuditTrailService audit = mock(AuditTrailService.class);
    private final ProductService service = new ProductService(repo, audit);

    @BeforeEach
    void setUp() {
        when(repo.save(any())).thenAnswer(i -> { Product p = i.getArgument(0); if (p.getId() == null) p.setId(50L); return p; });
        when(repo.findById(3L)).thenReturn(Optional.of(Product.builder().id(3L).productCode("P-3").productName("Tablet").build()));
    }

    @Test
    void anIdInTheRequestNeverOverwritesAnExistingProduct() {
        Product saved = service.create(Product.builder().id(3L).productCode("P-NEW").productName("New").build());
        assertEquals(50L, saved.getId());
        verify(audit).log("CREATE", "Product", 50L, "productCode", null, "P-NEW");
    }

    @Test
    void aProductCodeIsUsedOnce() {
        when(repo.existsByProductCode("P-3")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.create(Product.builder().productCode("P-3").productName("Copy").build()));
        verify(repo, never()).save(any());
    }

    @Test
    void aChangeKeepsTheOldAndTheNewValuesInTheAuditTrail() {
        service.update(3L, Product.builder().productName("Tablet 10 mg").strength("10 mg").build());
        verify(audit).log(eq("UPDATE"), eq("Product"), eq(3L), eq("product"), contains("P-3 | Tablet | null"), contains("P-3 | Tablet 10 mg | 10 mg"));
    }

    @Test
    void aDeletedProductLeavesItsCodeInTheAuditTrail() {
        service.delete(3L);
        verify(audit).log("DELETE", "Product", 3L, "productCode", "P-3", null);
    }
}
