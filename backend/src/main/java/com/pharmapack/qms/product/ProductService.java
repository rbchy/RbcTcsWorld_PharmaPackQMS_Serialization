package com.pharmapack.qms.product;
import com.pharmapack.qms.audit.AuditTrailService; import org.springframework.stereotype.Service; import java.util.*;
@Service public class ProductService { private final ProductRepository repo; private final AuditTrailService at; public ProductService(ProductRepository r,AuditTrailService a){repo=r;at=a;}
 public List<Product> list(){return repo.findAll();} public Product get(Long id){return repo.findById(id).orElseThrow(()->new IllegalArgumentException("Product not found: "+id));}
 /** Always a new row: an id in the request would overwrite an existing product, with its signed yield limits. */
 public Product create(Product p){p.setId(null); if(repo.existsByProductCode(p.getProductCode()))throw new IllegalArgumentException("Duplicate product code"); Product saved=repo.save(p); at.log("CREATE","Product",saved.getId(),"productCode",null,saved.getProductCode()); return saved;}
 public Product update(Long id, Product req){Product p=get(id); String old=describe(p); if(req.getProductCode()!=null&&!req.getProductCode().equals(p.getProductCode())&&repo.existsByProductCode(req.getProductCode()))throw new IllegalArgumentException("Duplicate product code");
  if(req.getProductCode()!=null)p.setProductCode(req.getProductCode()); if(req.getProductName()!=null)p.setProductName(req.getProductName()); p.setStrength(req.getStrength()); p.setDosageForm(req.getDosageForm()); p.setPackSize(req.getPackSize()); if(req.getStatus()!=null)p.setStatus(req.getStatus()); Product saved=repo.save(p); at.log("UPDATE","Product",id,"product",old,describe(saved)); return saved; }
 public void delete(Long id){Product p=get(id); repo.delete(p); at.log("DELETE","Product",id,"productCode",p.getProductCode(),null);}
 private static String describe(Product p){return String.join(" | ",p.getProductCode(),p.getProductName(),String.valueOf(p.getStrength()),String.valueOf(p.getDosageForm()),String.valueOf(p.getPackSize()),p.getStatus());}
}
