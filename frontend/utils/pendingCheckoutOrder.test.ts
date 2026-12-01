import assert from 'node:assert/strict';
import { test } from 'node:test';
import { decidePendingOrderAction } from './pendingCheckoutOrder.ts';

test('sem pedido salvo não há o que retomar nem descartar', () => {
    assert.equal(
        decidePendingOrderAction({ savedOrderId: null, cartItemCount: 1, hasActiveOrder: false }),
        'none',
    );
});

test('carrinho com itens (ex.: camiseta M) nunca retoma o pedido salvo (ex.: camiseta P)', () => {
    assert.equal(
        decidePendingOrderAction({ savedOrderId: 'pedido-p', cartItemCount: 1, hasActiveOrder: false }),
        'discard',
    );
});

test('carrinho vazio (recarregou a tela do QR Code) retoma o pedido salvo', () => {
    assert.equal(
        decidePendingOrderAction({ savedOrderId: 'pedido-p', cartItemCount: 0, hasActiveOrder: false }),
        'resume',
    );
});

test('pedido criado nesta própria sessão de checkout não é descartado nem restaurado de novo', () => {
    assert.equal(
        decidePendingOrderAction({ savedOrderId: 'pedido-p', cartItemCount: 1, hasActiveOrder: true }),
        'none',
    );
    assert.equal(
        decidePendingOrderAction({ savedOrderId: 'pedido-p', cartItemCount: 0, hasActiveOrder: true }),
        'none',
    );
});
