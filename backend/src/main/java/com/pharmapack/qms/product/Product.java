package com.pharmapack.qms.product;
import com.fasterxml.jackson.annotation.JsonProperty; import jakarta.persistence.*; import jakarta.validation.constraints.NotBlank; import lombok.*; import java.math.BigDecimal;
@Entity @Table(name="products") @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Product { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
 @NotBlank @Column(name="product_code",nullable=false,unique=true) String productCode;
 @NotBlank @Column(name="product_name",nullable=false) String productName;
 String strength; @Column(name="dosage_form") String dosageForm; @Column(name="pack_size") String packSize;
 @Builder.Default String status="ACTIVE";
 // Accepted batch yield in percent; both null: the general limits. Set only through PUT /api/products/{id}/yield-limits, which is signed.
 @JsonProperty(access=JsonProperty.Access.READ_ONLY) @Column(name="yield_min") BigDecimal yieldMin;
 @JsonProperty(access=JsonProperty.Access.READ_ONLY) @Column(name="yield_max") BigDecimal yieldMax;
 // Occupational exposure band 1 to 5; null: not assessed yet. Set only through PUT /api/products/{id}/oeb, which is signed.
 @JsonProperty(access=JsonProperty.Access.READ_ONLY) Integer oeb;
 public int requireOeb(){ if(oeb==null)throw com.pharmapack.qms.common.Checks.conflict("Product "+productCode+" has no OEB class; QA must set it first"); return oeb; }
}
