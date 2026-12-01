export const PENDING_ORDER_STORAGE_KEY = 'dn-store-payment-order';

export type PendingOrderAction = 'none' | 'resume' | 'discard';

interface PendingOrderContext {
    savedOrderId: string | null;
    cartItemCount: number;
    /** Já existe um pedido criado nesta sessão de checkout (estado da página). */
    hasActiveOrder: boolean;
}

/**
 * O carrinho é esvaziado assim que o pedido é criado, então um carrinho com itens ao entrar no
 * checkout é sempre uma compra nova: o pedido salvo nunca pode ser mostrado (QR Code de outro
 * pedido). Só se retoma o pedido salvo quando o carrinho está vazio (recarga da tela do QR Code).
 */
export function decidePendingOrderAction({
    savedOrderId,
    cartItemCount,
    hasActiveOrder,
}: PendingOrderContext): PendingOrderAction {
    if (!savedOrderId || hasActiveOrder) return 'none';
    return cartItemCount > 0 ? 'discard' : 'resume';
}
