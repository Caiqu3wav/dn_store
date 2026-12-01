// Os valores são os status reais do backend (OrderStatus).
export const ORDER_STATUS_LABELS: Record<string, string> = {
    PENDING_PAYMENT: 'Aguardando pagamento',
    PAID: 'Pago',
    PAYMENT_FAILED: 'Pagamento falhou',
    PAYMENT_REVIEW: 'Revisar pagamento',
    PROCESSING: 'Em separação',
    SHIPPED: 'Enviado',
    DELIVERED: 'Entregue',
    CANCELLED: 'Cancelado',
    EXPIRED: 'Expirado',
};

export const orderStatusLabel = (status: string) => ORDER_STATUS_LABELS[status] ?? status;

export const orderStatusStyle = (status: string) => {
    switch (status) {
        case 'PENDING_PAYMENT':
        case 'PAYMENT_REVIEW':
            return 'bg-yellow-500/10 text-yellow-500 border-yellow-500/20';
        case 'PAID':
        case 'PROCESSING':
            return 'bg-blue-500/10 text-blue-400 border-blue-500/20';
        case 'SHIPPED':
            return 'bg-purple-500/10 text-purple-400 border-purple-500/20';
        case 'DELIVERED':
            return 'bg-green-500/10 text-green-500 border-green-500/20';
        default:
            return 'bg-red-500/10 text-red-500 border-red-500/20';
    }
};

export const orderStatusLightBadgeStyle = (status: string) => {
    switch (status) {
        case 'PENDING_PAYMENT':
        case 'PAYMENT_REVIEW':
            return 'bg-amber-50 text-amber-800 border-amber-200';
        case 'PAID':
        case 'PROCESSING':
            return 'bg-blue-50 text-blue-800 border-blue-200';
        case 'SHIPPED':
            return 'bg-purple-50 text-purple-800 border-purple-200';
        case 'DELIVERED':
            return 'bg-green-50 text-green-800 border-green-200';
        default:
            return 'bg-red-50 text-red-800 border-red-200';
    }
};

export const orderProcessSummary = (status: string): string => {
    switch (status) {
        case 'PENDING_PAYMENT':
            return 'Aguardando confirmação do pagamento para iniciar a preparação.';
        case 'PAID':
            return 'Pagamento aprovado! Seu pedido entrou na fila de separação.';
        case 'PROCESSING':
            return 'Nossa equipe está separando e embalando os produtos para envio.';
        case 'SHIPPED':
            return 'Pedido despachado! Acompanhe a entrega pelo rastreio abaixo.';
        case 'DELIVERED':
            return 'Pedido entregue no endereço cadastrado.';
        case 'PAYMENT_FAILED':
            return 'A tentativa de pagamento não foi aprovada.';
        case 'PAYMENT_REVIEW':
            return 'Pagamento em análise pela equipe da DN Store.';
        case 'EXPIRED':
            return 'O prazo para pagamento foi encerrado e os itens voltaram ao estoque.';
        case 'CANCELLED':
            return 'Pedido cancelado.';
        default:
            return '';
    }
};

export const paymentMethodLabel = (method?: string | null): string => {
    switch (method?.toUpperCase()) {
        case 'PIX':
            return 'Pix';
        case 'BOLETO':
            return 'Boleto bancário';
        case 'CREDIT_CARD':
            return 'Cartão de crédito';
        default:
            return method || 'Não selecionado';
    }
};

// Pedidos em que o pagamento nunca foi concluído (carrinho que chegou ao "Confirmar pagamento" e parou,
// PIX não pago, expirado). Ficam no banco para reserva/liberação de estoque e conciliação, mas não são
// vendas, então o painel admin os esconde por padrão.
export const UNPAID_ORDER_STATUSES = ['PENDING_PAYMENT', 'PAYMENT_FAILED', 'EXPIRED'];

export const isUnpaidOrder = (status: string) => UNPAID_ORDER_STATUSES.includes(status);
