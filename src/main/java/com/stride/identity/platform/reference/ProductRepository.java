package com.stride.identity.platform.reference;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

/** Spring Data repository for platform products. */
public interface ProductRepository extends JpaRepository<Product, Long> {
    Optional<Product> findByCodeAndDeletedFalse(String code);
}
