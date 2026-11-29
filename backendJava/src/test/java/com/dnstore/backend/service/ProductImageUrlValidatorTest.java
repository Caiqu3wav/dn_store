package com.dnstore.backend.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ProductImageUrlValidatorTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "/assets/Images/products/camisa.png",
            "/assets/Images/products/Camiseta-DN-Poliamida-Azul-Verde-limão.jpeg",
            "/assets/Images/products/sub/pasta/foto.webp",
            "https://res.cloudinary.com/dn/image/upload/v1/camisa.jpg"
    })
    void validate_acceptsLocalAssetPathsAndHttpsUrls(String url) {
        assertThatCode(() -> ProductImageUrlValidator.validate(url)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "   " })
    void validate_rejectsBlank(String url) {
        assertThatThrownBy(() -> ProductImageUrlValidator.validate(url))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("obrigatória");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/assets/Images/products/../../secret.png",
            "/assets/Images/products/..",
            "/assets/Images/products/a/../b.png",
            "/assets/Images/products//camisa.png",
            "//evil.com/assets/Images/products/x.png",
            "/assets/Images/products/%2e%2e/secret.png",
            "/assets/Images/products/a\\b.png",
            "/assets/Images/products/a b.png",
            "/assets/Images/products/a\nb.png",
            "/assets/Images/products/",
            "/assets/Images/other/camisa.png",
            "/assets/Images/Products/camisa.png",
            "/assets/products/camisa.png",
            "/assets/Images/products",
            "assets/Images/products/camisa.png",
            "./assets/Images/products/camisa.png",
            "/etc/passwd"
    })
    void validate_rejectsInvalidLocalPaths(String url) {
        assertThatThrownBy(() -> ProductImageUrlValidator.validate(url))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("/assets/Images/products/");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "javascript:alert(1)",
            "JavaScript:alert(1)",
            "data:image/png;base64,AAAA",
            "http://example.com/camisa.png",
            "ftp://example.com/camisa.png",
            "file:///etc/passwd",
            "/assets/Images/products/x.png?x=javascript:alert(1)",
            "/assets/Images/products/http:x.png",
            "https://",
            "https://exa mple.com/a.png"
    })
    void validate_rejectsSchemesAndMalformedUrls(String url) {
        assertThatThrownBy(() -> ProductImageUrlValidator.validate(url))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = { "/assets/Images/products/x.png?v=2", "/assets/Images/products/x.png#frag" })
    void validate_rejectsQueryAndFragmentInLocalPath(String url) {
        assertThatThrownBy(() -> ProductImageUrlValidator.validate(url))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = { 501 })
    void validate_rejectsValuesLongerThanColumn(int length) {
        String url = "/assets/Images/products/" + "a".repeat(length - 24);
        assertThatThrownBy(() -> ProductImageUrlValidator.validate(url))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("500");
    }

    @ParameterizedTest
    @ValueSource(ints = { 500 })
    void validate_acceptsValuesAtColumnLimit(int length) {
        String url = "/assets/Images/products/" + "a".repeat(length - 24);
        assertThatCode(() -> ProductImageUrlValidator.validate(url)).doesNotThrowAnyException();
    }
}
