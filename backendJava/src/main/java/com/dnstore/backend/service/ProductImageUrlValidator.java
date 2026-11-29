package com.dnstore.backend.service;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.regex.Pattern;

/**
 * Regras para a URL de imagem de produto: caminho local da pasta de assets do frontend
 * ou URL https absoluta (upload no Cloudinary). Qualquer outro valor é rejeitado.
 */
final class ProductImageUrlValidator {

    static final String LOCAL_PREFIX = "/assets/Images/products/";
    static final int MAX_LENGTH = 500;

    private static final Pattern LOCAL_PATH = Pattern.compile(
            "^" + Pattern.quote(LOCAL_PREFIX) + "[\\p{L}\\p{M}\\p{N}._/-]+$");

    private static final String LOCAL_PATH_MESSAGE =
            "Caminho de imagem local inválido. Use um caminho iniciado por " + LOCAL_PREFIX
                    + " sem '..', sem barras duplas, sem esquema e sem parâmetros.";

    private ProductImageUrlValidator() {
    }

    static void validate(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) {
            throw new IllegalArgumentException("A URL da imagem é obrigatória.");
        }
        if (imageUrl.length() > MAX_LENGTH) {
            throw new IllegalArgumentException(
                    "A URL da imagem deve ter no máximo " + MAX_LENGTH + " caracteres.");
        }
        if (imageUrl.startsWith("/")) {
            validateLocalPath(imageUrl);
        } else if (imageUrl.startsWith("https://")) {
            validateHttpsUrl(imageUrl);
        } else {
            throw new IllegalArgumentException(
                    "URL de imagem inválida. Use uma URL https ou um caminho local iniciado por "
                            + LOCAL_PREFIX);
        }
    }

    private static void validateLocalPath(String path) {
        if (!LOCAL_PATH.matcher(path).matches() || path.contains("..") || path.contains("//")
                || path.endsWith("/")) {
            throw new IllegalArgumentException(LOCAL_PATH_MESSAGE);
        }
    }

    private static void validateHttpsUrl(String url) {
        try {
            URI uri = new URI(url);
            if (uri.getHost() == null || uri.getUserInfo() != null) {
                throw new IllegalArgumentException("URL de imagem https inválida.");
            }
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("URL de imagem https inválida.");
        }
    }
}
