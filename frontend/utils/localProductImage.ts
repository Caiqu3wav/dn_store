// Espelha ProductImageUrlValidator (backend): o servidor é quem decide, aqui é só feedback imediato.
export const LOCAL_PRODUCT_IMAGE_PREFIX = '/assets/Images/products/';

const LOCAL_PATH = /^[\p{L}\p{M}\p{N}._/-]+$/u;

export function validateLocalProductImagePath(value: string): string | null {
    const path = value.trim();
    if (!path) return 'Informe o caminho da imagem.';
    if (path.length > 500) return 'O caminho deve ter no máximo 500 caracteres.';
    if (!path.startsWith(LOCAL_PRODUCT_IMAGE_PREFIX)) return `O caminho deve começar com ${LOCAL_PRODUCT_IMAGE_PREFIX}`;
    const rest = path.slice(LOCAL_PRODUCT_IMAGE_PREFIX.length);
    if (!rest || rest.endsWith('/')) return 'Informe o nome do arquivo depois da pasta.';
    if (path.includes('..')) return "O caminho não pode conter '..'.";
    if (path.includes('//')) return 'O caminho não pode conter barras duplas.';
    if (!LOCAL_PATH.test(path)) return 'O caminho tem caracteres inválidos (use letras, números, ponto, hífen, sublinhado e barras).';
    return null;
}
