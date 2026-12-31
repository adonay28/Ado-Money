package ado.adomoney.category;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "categories")
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 40)
    private String name;

    // Texto y no @Enumerated: Hibernate generaría un CHECK con los iconos actuales y SQLite
    // no permite ampliarlo sin reconstruir la tabla cuando se añadan otros.
    @Column(name = "icon", nullable = false, length = 20)
    private String icon;

    protected Category() {
    }

    public Category(String name, CategoryIcon icon) {
        update(name, icon);
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public CategoryIcon getIcon() {
        return CategoryIcon.valueOf(icon);
    }

    public void update(String name, CategoryIcon icon) {
        this.name = name;
        this.icon = icon.name();
    }
}
