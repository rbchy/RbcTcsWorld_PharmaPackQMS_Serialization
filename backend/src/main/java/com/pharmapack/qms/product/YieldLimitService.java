package com.pharmapack.qms.product;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.CurrentUser;
import com.pharmapack.qms.esignature.SignatureService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static com.pharmapack.qms.common.Checks.*;

/** The accepted yield of a product is part of its specification: QA sets it, with a reason and a signature. */
@Service
public class YieldLimitService {

    private static final BigDecimal HIGHEST = new BigDecimal("110");

    private final ProductRepository products;
    private final SignatureService signatures;
    private final AuditTrailService audit;

    public YieldLimitService(ProductRepository products, SignatureService signatures, AuditTrailService audit) {
        this.products = products;
        this.signatures = signatures;
        this.audit = audit;
    }

    /** min and max both empty: back to the general limits. */
    public record Limits(BigDecimal min, BigDecimal max, String reason) {}

    /** Applies to lots closed from now on; a closing keeps the limits of its day. */
    @Transactional
    public Product set(Long id, Limits x) {
        CurrentUser.requireAnyRole("QA", "ADMIN");
        required(x.reason(), "reason");
        if ((x.min() == null) != (x.max() == null)) throw new IllegalArgumentException("Enter both limits, or none for the general limits");
        if (x.min() != null) {
            if (x.min().signum() <= 0 || x.min().compareTo(x.max()) >= 0 || x.max().compareTo(HIGHEST) > 0) {
                throw new IllegalArgumentException("The limits must be above 0, the lower below the upper, and the upper at most " + HIGHEST + " %");
            }
            if (x.min().stripTrailingZeros().scale() > 2 || x.max().stripTrailingZeros().scale() > 2) throw new IllegalArgumentException("The limits have at most 2 decimals");
        }
        Product p = products.findById(id).orElseThrow(() -> new IllegalArgumentException("Product not found: " + id));
        String old = text(p.getYieldMin(), p.getYieldMax()), now = text(x.min(), x.max());
        if (old.equals(now)) throw conflict("These limits already apply to " + p.getProductCode());
        p.setYieldMin(x.min());
        p.setYieldMax(x.max());
        Product saved = products.save(p);
        signatures.sign("Product", id, "YIELD_LIMITS", now + ": " + x.reason());
        audit.log("UPDATE", "Product", id, "yieldLimits", old, now + ": " + x.reason());
        return saved;
    }

    private static String text(BigDecimal min, BigDecimal max) {
        return min == null ? "general limits" : min.stripTrailingZeros().toPlainString() + "-" + max.stripTrailingZeros().toPlainString() + " %";
    }
}
