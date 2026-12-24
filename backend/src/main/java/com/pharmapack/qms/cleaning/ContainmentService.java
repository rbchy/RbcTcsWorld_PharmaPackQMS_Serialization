package com.pharmapack.qms.cleaning;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.CurrentUser;
import com.pharmapack.qms.esignature.SignatureService;
import com.pharmapack.qms.master.*;
import com.pharmapack.qms.product.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.pharmapack.qms.common.Checks.conflict;
import static com.pharmapack.qms.common.Checks.required;

/** The occupational exposure band of a product, and the highest band a line is built for. QA signs both, after the assessment by EHS. */
@Service
public class ContainmentService {

    private final ProductRepository products;
    private final LineRepository lines;
    private final SignatureService signatures;
    private final AuditTrailService audit;

    public ContainmentService(ProductRepository products, LineRepository lines, SignatureService signatures, AuditTrailService audit) {
        this.products = products;
        this.lines = lines;
        this.signatures = signatures;
        this.audit = audit;
    }

    public record Oeb(Integer oeb, String reason) {}

    @Transactional
    public Product classify(Long productId, Oeb x) {
        int oeb = check(x);
        Product p = products.findById(productId).orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));
        Integer old = p.getOeb();
        if (old != null && old == oeb) throw conflict("Product " + p.getProductCode() + " is already OEB " + oeb);
        p.setOeb(oeb);
        Product saved = products.save(p);
        signatures.sign("Product", productId, "OEB_CLASS", "OEB " + oeb + ": " + x.reason());
        audit.log("UPDATE", "Product", productId, "oeb", old, oeb + ": " + x.reason());
        return saved;
    }

    @Transactional
    public PackagingLine approveLine(Long lineId, Oeb x) {
        int oeb = check(x);
        PackagingLine line = lines.findForUpdate(lineId).orElseThrow(() -> new IllegalArgumentException("Packaging line not found"));
        Integer old = line.getMaxOeb();
        if (old == oeb) throw conflict("Line " + line.getLineCode() + " is already approved up to OEB " + oeb);
        line.setMaxOeb(oeb);
        PackagingLine saved = lines.save(line);
        signatures.sign("PackagingLine", lineId, "MAX_OEB", "OEB " + oeb + ": " + x.reason());
        audit.log("UPDATE", "PackagingLine", lineId, "maxOeb", old, oeb + ": " + x.reason());
        return saved;
    }

    private static int check(Oeb x) {
        CurrentUser.requireAnyRole("QA", "ADMIN");
        int oeb = required(x.oeb(), "oeb");
        if (oeb < 1 || oeb > 5) throw new IllegalArgumentException("oeb must be between 1 and 5");
        required(x.reason(), "reason");
        return oeb;
    }
}
