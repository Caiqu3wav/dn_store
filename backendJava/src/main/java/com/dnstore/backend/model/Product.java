package com.dnstore.backend.model;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.AllArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.JdbcTypeCode;
import java.util.ArrayList;
import java.util.List;

/**
 * 📦 Classe Product
 *
 * Representa um produto genérico no sistema.
 * Esta classe é uma entidade JPA e serve como base para produtos concretos
 * (Físicos, Digitais).
 *
 * Conceitos de POO:
 * - Abstração: Define o modelo base.
 * - Encapsulamento: Atributos privados com Getters/Setters (via Lombok).
 */
@Setter
@Getter
@Entity
@Table(name = "products")
@Inheritance(strategy = InheritanceType.JOINED)
@DiscriminatorColumn(name = "product_type", length = 50)
@AllArgsConstructor
@NoArgsConstructor
public abstract class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @JdbcTypeCode(java.sql.Types.VARCHAR)
    private UUID id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "promotional_price", precision = 10, scale = 2)
    private BigDecimal promotionalPrice;

    @Column(length = 50)
    private String color;

    @ManyToOne
    @JoinColumn(name = "category_id")
    private Category category;

    // variants já vem por EntityGraph; images não pode entrar no mesmo fetch (duas List => MultipleBagFetchException).
    // O BatchSize carrega as imagens de até 50 produtos por SELECT em vez de um SELECT por produto.
    @BatchSize(size = 50)
    @JsonManagedReference
    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ProductImage> images = new ArrayList<>();

    @JsonManagedReference("product-variants")
    @OneToMany(mappedBy = "product", cascade = { CascadeType.PERSIST, CascadeType.MERGE })
    private List<ProductVariant> variants = new ArrayList<>();

    /**
     * Retorna o preço efetivo cobrado pelo produto (preço promocional válido, quando menor que o preço cheio).
     */
    @com.fasterxml.jackson.annotation.JsonIgnore
    public BigDecimal getEffectivePrice() {
        if (promotionalPrice != null
                && promotionalPrice.compareTo(BigDecimal.ZERO) > 0
                && price != null
                && promotionalPrice.compareTo(price) < 0) {
            return promotionalPrice;
        }
        return price;
    }

    /**
     * Método abstrato que força as subclasses a definir como calcular o peso para
     * frete.
     * Isso demonstra Polimorfismo: cada tipo de produto se comporta de um jeito.
     */
    public abstract double getShippingWeight();
}
