package com.pharmapack.qms.product;
import jakarta.validation.Valid; import org.springframework.http.*; import org.springframework.web.bind.annotation.*; import java.util.*;
@RestController @RequestMapping("/api/products") public class ProductController { private final ProductService s; private final YieldLimitService y; public ProductController(ProductService s,YieldLimitService y){this.s=s;this.y=y;}
 @GetMapping public List<Product> list(){return s.list();} @GetMapping("/{id}") public Product get(@PathVariable Long id){return s.get(id);}
 @PostMapping @ResponseStatus(HttpStatus.CREATED) public Product create(@Valid @RequestBody Product p){return s.create(p);} @PutMapping("/{id}") public Product update(@PathVariable Long id,@RequestBody Product p){return s.update(id,p);}
 @PutMapping("/{id}/yield-limits") public Product yieldLimits(@PathVariable Long id,@RequestBody YieldLimitService.Limits x){return y.set(id,x);}
 @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable Long id){s.delete(id);}
}
