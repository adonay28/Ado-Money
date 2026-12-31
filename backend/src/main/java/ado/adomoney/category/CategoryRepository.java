package ado.adomoney.category;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, String> {

    Optional<Category> findByIdAndDeletedAtIsNull(String id);

    List<Category> findByDeletedAtIsNullOrderByCreatedAtAsc();

    boolean existsByIdAndDeletedAtIsNull(String id);
}
