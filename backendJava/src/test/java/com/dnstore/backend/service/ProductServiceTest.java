package com.dnstore.backend.service;

import com.dnstore.backend.exception.ResourceNotFoundException;
import com.dnstore.backend.model.Category;
import com.dnstore.backend.model.PhysicalProduct;
import com.dnstore.backend.model.Product;
import com.dnstore.backend.model.ProductImage;
import com.dnstore.backend.model.ProductVariant;
import com.dnstore.backend.model.enums.ProductRemovalOutcome;
import com.dnstore.backend.repository.CategoryRepository;
import com.dnstore.backend.repository.ProductRepository;
import com.dnstore.backend.repository.ProductVariantRepository;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private ProductVariantRepository productVariantRepository;

    @Mock
    private ProductDefaultsService productDefaultsService;

    @Mock
    private StockLedger stockLedger;

    @InjectMocks
    private ProductService productService;

    private Category category;

    @BeforeEach
    void setUp() {
        category = new Category();
        category.setId(UUID.randomUUID());
        category.setName("Roupas");
        category.setSlug("roupas");
        lenient().when(productVariantRepository.save(any(ProductVariant.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void create_validPhysicalProduct_shouldPersistAndCreateDefaultVariant() {
        PhysicalProduct product = new PhysicalProduct();
        product.setName("Camiseta");
        product.setDescription("Produto de teste");
        product.setPrice(new BigDecimal("99.90"));
        product.setStock(12);
        product.setActive(true);
        product.setCategory(category);

        when(categoryRepository.findById(category.getId())).thenReturn(Optional.of(category));
        when(productRepository.save(any(PhysicalProduct.class))).thenAnswer(invocation -> {
            PhysicalProduct saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });
        when(productVariantRepository.findByProductId(any(UUID.class))).thenReturn(List.of());

        PhysicalProduct saved = (PhysicalProduct) productService.create(product);

        assertThat(saved.getId()).isNotNull();
        verify(productVariantRepository)
                .save(argThat(variant -> "Único".equals(variant.getSize()) && variant.getStock() == 12));
    }

    @Test
    void create_whenPriceIsNegative_shouldFail() {
        PhysicalProduct product = new PhysicalProduct();
        product.setName("Camiseta");
        product.setPrice(new BigDecimal("-1.00"));
        product.setStock(5);
        product.setCategory(category);

        assertThatThrownBy(() -> productService.create(product))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Preço");
    }

    @Test
    void create_whenStockIsNegative_shouldFail() {
        PhysicalProduct product = new PhysicalProduct();
        product.setName("Camiseta");
        product.setPrice(new BigDecimal("50.00"));
        product.setStock(-1);
        product.setCategory(category);

        assertThatThrownBy(() -> productService.create(product))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Estoque");
    }

    @Test
    void create_whenCategoryDoesNotExist_shouldFail() {
        PhysicalProduct product = new PhysicalProduct();
        product.setName("Camiseta");
        product.setPrice(new BigDecimal("50.00"));
        product.setStock(5);
        product.setCategory(category);

        when(categoryRepository.findById(category.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.create(product))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Categoria");
    }

    @Test
    void create_whenDefaultVariantAlreadyExists_shouldReuseItWithoutDuplicate() {
        PhysicalProduct product = new PhysicalProduct();
        product.setId(UUID.randomUUID());
        product.setName("Camiseta");
        product.setDescription("Produto de teste");
        product.setPrice(new BigDecimal("80.00"));
        product.setStock(6);
        product.setCategory(category);

        ProductVariant existingVariant = new ProductVariant();
        existingVariant.setId(UUID.randomUUID());
        existingVariant.setProduct(product);
        existingVariant.setSize("Único");
        existingVariant.setStock(3);

        when(categoryRepository.findById(category.getId())).thenReturn(Optional.of(category));
        when(productRepository.save(any(PhysicalProduct.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(productVariantRepository.findByProductId(product.getId())).thenReturn(List.of(existingVariant));

        productService.create(product);

        verify(productVariantRepository).save(existingVariant);
        assertThat(existingVariant.getStock()).isEqualTo(3);
    }

    @Test
    void create_withExplicitVariant_shouldPersistSelectedSizeAndStock() {
        PhysicalProduct product = new PhysicalProduct();
        product.setName("Camiseta");
        product.setPrice(new BigDecimal("59.90"));
        product.setCategory(category);
        ProductVariant variant = new ProductVariant();
        variant.setSize("BL P");
        variant.setStock(0);
        product.setVariants(List.of(variant));

        when(categoryRepository.findById(category.getId())).thenReturn(Optional.of(category));
        when(productRepository.save(any(PhysicalProduct.class))).thenAnswer(invocation -> {
            PhysicalProduct saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        productService.create(product);

        assertThat(variant.getProduct()).isSameAs(product);
        assertThat(variant.getSize()).isEqualTo("BL P");
        assertThat(variant.getStock()).isZero();
        assertThat(variant.getSku()).startsWith("DN-");
        verify(productVariantRepository).save(variant);
    }

    @Test
    void create_withDuplicateVariantSizes_shouldFail() {
        PhysicalProduct product = new PhysicalProduct();
        product.setName("Camiseta");
        product.setPrice(new BigDecimal("59.90"));
        product.setCategory(category);
        ProductVariant first = new ProductVariant();
        first.setSize("P");
        ProductVariant second = new ProductVariant();
        second.setSize("P");
        product.setVariants(List.of(first, second));
        when(categoryRepository.findById(category.getId())).thenReturn(Optional.of(category));

        assertThatThrownBy(() -> productService.create(product))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("duplicados");
    }

    @Test
    void create_withInvalidVariantSize_shouldFail() {
        PhysicalProduct product = new PhysicalProduct();
        product.setName("Camiseta");
        product.setPrice(new BigDecimal("59.90"));
        product.setCategory(category);
        ProductVariant variant = new ProductVariant();
        variant.setSize("XXL");
        product.setVariants(List.of(variant));
        when(categoryRepository.findById(category.getId())).thenReturn(Optional.of(category));

        assertThatThrownBy(() -> productService.create(product))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Tamanho");
    }

    @Test
    void findActiveById_usesActiveProductLookup() {
        UUID productId = UUID.randomUUID();
        when(productRepository.findByIdAndActiveTrue(productId)).thenReturn(Optional.empty());

        assertThat(productService.findActiveById(productId)).isEmpty();

        verify(productRepository).findByIdAndActiveTrue(productId);
        verify(productRepository, never()).findById(productId);
    }

    @Test
    void search_addsActivePredicateToPublicCatalogQuery() {
        when(productRepository.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of());

        productService.search(null, null, null, null, null);

        ArgumentCaptor<Specification<Product>> specification = ArgumentCaptor.forClass(Specification.class);
        verify(productRepository).findAll(specification.capture(), eq(Sort.unsorted()));

        CriteriaBuilder criteriaBuilder = mock(CriteriaBuilder.class);
        Root<Product> root = mock(Root.class);
        Path<Boolean> activePath = mock(Path.class);
        Predicate activePredicate = mock(Predicate.class);
        when(root.<Boolean>get("active")).thenReturn(activePath);
        when(criteriaBuilder.isTrue(activePath)).thenReturn(activePredicate);

        assertThat(specification.getValue().toPredicate(root, mock(CriteriaQuery.class), criteriaBuilder))
                .isSameAs(activePredicate);
    }

    @Test
    void delete_whenProductHasNoReferences_shouldDeletePermanently() {
        UUID id = UUID.randomUUID();
        PhysicalProduct product = new PhysicalProduct();
        product.setId(id);
        product.setActive(true);
        when(productRepository.findById(id)).thenReturn(Optional.of(product));
        when(productRepository.isReferencedByOrders(id)).thenReturn(false);
        when(productRepository.isReferencedByCarts(id)).thenReturn(false);

        Optional<ProductRemovalOutcome> outcome = productService.delete(id);

        assertThat(outcome).contains(ProductRemovalOutcome.DELETED);
        verify(productRepository).delete(product);
    }

    @Test
    void delete_whenProductIsInOrders_shouldArchiveInsteadOfDeleting() {
        UUID id = UUID.randomUUID();
        PhysicalProduct product = new PhysicalProduct();
        product.setId(id);
        product.setActive(true);
        when(productRepository.findById(id)).thenReturn(Optional.of(product));
        when(productRepository.isReferencedByOrders(id)).thenReturn(true);

        Optional<ProductRemovalOutcome> outcome = productService.delete(id);

        assertThat(outcome).contains(ProductRemovalOutcome.ARCHIVED);
        assertThat(product.isActive()).isFalse();
        verify(productRepository).save(product);
        verify(productRepository, never()).delete(any(Product.class));
    }

    @Test
    void delete_whenProductIsInCarts_shouldArchiveInsteadOfDeleting() {
        UUID id = UUID.randomUUID();
        PhysicalProduct product = new PhysicalProduct();
        product.setId(id);
        product.setActive(true);
        when(productRepository.findById(id)).thenReturn(Optional.of(product));
        when(productRepository.isReferencedByOrders(id)).thenReturn(false);
        when(productRepository.isReferencedByCarts(id)).thenReturn(true);

        Optional<ProductRemovalOutcome> outcome = productService.delete(id);

        assertThat(outcome).contains(ProductRemovalOutcome.ARCHIVED);
        assertThat(product.isActive()).isFalse();
        verify(productRepository, never()).delete(any(Product.class));
    }

    @Test
    void delete_whenProductDoesNotExist_shouldReturnEmpty() {
        UUID id = UUID.randomUUID();
        when(productRepository.findById(id)).thenReturn(Optional.empty());

        assertThat(productService.delete(id)).isEmpty();
        verify(productRepository, never()).delete(any(Product.class));
    }

    private PhysicalProduct productWithImage(String imageUrl) {
        PhysicalProduct product = new PhysicalProduct();
        product.setName("Camiseta");
        product.setPrice(new BigDecimal("50.00"));
        product.setStock(5);
        ProductImage image = new ProductImage();
        image.setImageUrl(imageUrl);
        image.setMain(true);
        product.getImages().add(image);
        return product;
    }

    @Test
    void create_withLocalAssetImage_shouldPersistImage() {
        PhysicalProduct product = productWithImage("/assets/Images/products/camisa.png");
        when(productRepository.save(any(PhysicalProduct.class))).thenAnswer(invocation -> {
            PhysicalProduct saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });
        when(productVariantRepository.findByProductId(any(UUID.class))).thenReturn(List.of());

        Product saved = productService.create(product);

        assertThat(saved.getImages()).singleElement().satisfies(image -> {
            assertThat(image.getImageUrl()).isEqualTo("/assets/Images/products/camisa.png");
            assertThat(image.getProduct()).isSameAs(saved);
        });
    }

    @Test
    void create_withTraversalImagePath_shouldFailBeforeSaving() {
        PhysicalProduct product = productWithImage("/assets/Images/products/../../secret.png");

        assertThatThrownBy(() -> productService.create(product))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("/assets/Images/products/");
        verify(productRepository, never()).save(any());
    }

    @Test
    void create_withJavascriptImageUrl_shouldFailBeforeSaving() {
        PhysicalProduct product = productWithImage("javascript:alert(1)");

        assertThatThrownBy(() -> productService.create(product))
                .isInstanceOf(IllegalArgumentException.class);
        verify(productRepository, never()).save(any());
    }

    @Test
    void createAll_withInvalidImage_shouldFailBeforeSaving() {
        PhysicalProduct product = productWithImage("/assets/other/camisa.png");

        assertThatThrownBy(() -> productService.createAll(List.of(product)))
                .isInstanceOf(IllegalArgumentException.class);
        verify(productRepository, never()).save(any());
    }

    @Test
    void update_withInvalidImage_shouldFailBeforeLookup() {
        UUID id = UUID.randomUUID();
        PhysicalProduct updated = productWithImage("data:image/png;base64,AAAA");

        assertThatThrownBy(() -> productService.update(id, updated))
                .isInstanceOf(IllegalArgumentException.class);
        verify(productRepository, never()).findById(any());
    }
}
