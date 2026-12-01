'use client';

import { useCallback, useEffect, useRef, useState } from 'react';
import { CheckCircle2, Clock, XCircle, Copy, Check, ExternalLink, Loader2 } from 'lucide-react';
import Image from 'next/image';
import Link from 'next/link';
import api from '@/lib/axios';
import { getApiErrorMessage } from '@/utils/apiError';
import { PENDING_ORDER_STORAGE_KEY } from '@/utils/pendingCheckoutOrder';

interface PaymentResult {
    status: string;
    orderStatus?: string;
    pixQrCode?: string;
    pixCopyPaste?: string;
    boletoUrl?: string;
    boletoBarcode?: string;
}

interface Props {
    orderId: string;
    paymentMethod: string;
    result: PaymentResult;
    onRetry: () => void;
    onBack: () => void;
}

export function StepConfirmation({ orderId, paymentMethod, result, onRetry, onBack }: Props) {
    const [status, setStatus] = useState(result.status);
    const [orderStatus, setOrderStatus] = useState(result.orderStatus);
    const [copied, setCopied] = useState(false);
    const [isRefreshing, setIsRefreshing] = useState(false);
    const [refreshError, setRefreshError] = useState('');
    const refreshInFlight = useRef(false);

    useEffect(() => {
        if (status === 'PAID' || status === 'FAILED' || status === 'REFUNDED') {
            sessionStorage.removeItem(PENDING_ORDER_STORAGE_KEY);
        }
    }, [status]);

    const refreshStatus = useCallback(async () => {
        if (refreshInFlight.current) return;
        refreshInFlight.current = true;
        setIsRefreshing(true);
        try {
            const { data } = await api.post(`/payment/order/${orderId}/sync`);
            setStatus(data.status);
            setOrderStatus(data.orderStatus);
            setRefreshError('');
        } catch (error: unknown) {
            setRefreshError(getApiErrorMessage(
                error,
                'Não foi possível consultar o pagamento agora. O pedido continua aguardando confirmação; tente novamente.',
            ));
        } finally {
            refreshInFlight.current = false;
            setIsRefreshing(false);
        }
    }, [orderId]);

    useEffect(() => {
        const terminal = status === 'PAID' || status === 'FAILED' || status === 'REFUNDED';
        if (terminal) return;

        let active = true;
        let timeout: ReturnType<typeof setTimeout> | undefined;
        const poll = async () => {
            await refreshStatus();
            if (active) timeout = setTimeout(poll, 8000);
        };
        void poll();

        return () => {
            active = false;
            if (timeout) clearTimeout(timeout);
        };
    }, [refreshStatus, status]);

    const copy = (text: string) => {
        navigator.clipboard.writeText(text);
        setCopied(true);
        setTimeout(() => setCopied(false), 2000);
    };

    if (status === 'PAID') {
        return (
            <div className="text-center space-y-4 py-8">
                <CheckCircle2 className="w-16 h-16 text-green-500 mx-auto" />
                <h2 className="text-2xl font-black text-black">Pagamento Confirmado</h2>
                <p className="text-gray-500">
                    {orderStatus === 'PAYMENT_REVIEW' || orderStatus === 'EXPIRED'
                        ? 'O pedido precisa de análise da loja. Ele não será preparado automaticamente.'
                        : 'Seu pedido foi aprovado.'}
                </p>
                <p className="text-xs text-gray-400">Pedido #{orderId}</p>
                <div className="flex flex-wrap items-center justify-center gap-3 pt-2">
                    <Link
                        href={`/conta/pedidos/${orderId}`}
                        className="inline-block bg-brand-red-primary text-white font-bold px-8 py-4 rounded-xl hover:bg-brand-secondary transition-colors"
                    >
                        Acompanhar meu pedido
                    </Link>
                    <Link
                        href="/"
                        className="inline-block border border-gray-300 text-gray-700 font-bold px-6 py-4 rounded-xl hover:bg-gray-50 transition-colors"
                    >
                        Voltar para a Loja
                    </Link>
                </div>
            </div>
        );
    }

    if (status === 'FAILED') {
        return (
            <div className="text-center space-y-4 py-8">
                <XCircle className="w-16 h-16 text-red-500 mx-auto" />
                <h2 className="text-2xl font-black">
                    {orderStatus === 'EXPIRED' || orderStatus === 'CANCELLED'
                        ? 'Prazo para pagamento encerrado'
                        : 'Pagamento Recusado'}
                </h2>
                {orderStatus === 'EXPIRED' || orderStatus === 'CANCELLED' ? (
                    <p className="text-gray-500">Este pedido não pode ser reativado. Inicie um novo checkout.</p>
                ) : (
                    <>
                        <p className="text-gray-500">Tente novamente no mesmo pedido ou selecione outra forma de pagamento.</p>
                        <button
                            type="button"
                            onClick={onRetry}
                            className="inline-block mt-4 border-2 border-brand-primary  font-bold px-8 py-4 rounded-xl hover:bg-gray-50 transition-colors"
                        >
                            Tentar Novamente
                        </button>
                    </>
                )}
            </div>
        );
    }

    return (
        <div className="space-y-6">
            <div className="flex items-center gap-3 mb-2">
                <div className="w-8 h-8 rounded-full bg-brand-primary text-white flex items-center justify-center text-sm font-bold">3</div>
                <h2 className="text-xl font-bold text-brand-primary">Acompanhe o pagamento</h2>
            </div>

            {refreshError && (
                <p role="alert" className="rounded-xl border border-red-100 bg-red-50 px-4 py-3 text-sm text-red-700">
                    {refreshError}
                </p>
            )}

            {['CREATING', 'RECONCILIATION_REQUIRED'].includes(status) && (
                <div role="status" className="rounded-xl border border-amber-100 bg-amber-50 px-4 py-3 text-sm text-amber-800">
                    Estamos confirmando o resultado com o provedor. Não tente pagar novamente enquanto essa verificação estiver em andamento.
                </div>
            )}

            {['REFUND_REQUESTED', 'PARTIALLY_REFUNDED', 'REFUNDED'].includes(status) && (
                <div role="status" className="rounded-xl border border-blue-100 bg-blue-50 px-4 py-3 text-sm text-blue-800">
                    O pagamento está em processo de estorno ou foi estornado. A situação logística do pedido não é alterada automaticamente.
                </div>
            )}

            {/* Pix */}
            {paymentMethod === 'PIX' && result.pixQrCode && (
                <div className="space-y-5">
                    <div className="flex items-center gap-2 text-sm text-amber-700 bg-amber-50 border border-amber-100 rounded-xl px-4 py-3">
                        <Clock className="w-4 h-4 shrink-0" />
                        Aguardando pagamento... <Loader2 className="w-3 h-3 animate-spin ml-auto" />
                    </div>

                    <div className="flex flex-col items-center gap-4 p-6 bg-gray-50 rounded-2xl border border-gray-100">
                        <p className="text-sm font-semibold text-gray-600">Escaneie o QR Code com seu banco</p>
                        <div className="relative w-48 h-48 bg-white rounded-xl p-2 shadow-sm border">
                            <Image
                                src={`data:image/png;base64,${result.pixQrCode}`}
                                alt="QR Code Pix"
                                fill
                                className="object-contain p-2"
                            />
                        </div>
                        <p className="text-xs text-gray-400">ou use o código copia e cola</p>
                    </div>

                    {result.pixCopyPaste && (
                        <div className="flex items-center gap-2 bg-white border border-gray-200 rounded-xl p-3">
                            <p className="text-xs text-gray-500 font-mono flex-1 truncate">{result.pixCopyPaste}</p>
                            <button
                                onClick={() => copy(result.pixCopyPaste!)}
                                className="shrink-0 flex items-center gap-1 text-xs font-semibold text-brand-secondary hover:text-brand-primary transition-colors"
                            >
                                {copied ? <Check className="w-4 h-4" /> : <Copy className="w-4 h-4" />}
                                {copied ? 'Copiado!' : 'Copiar'}
                            </button>
                        </div>
                    )}
                </div>
            )}

            {/* Boleto */}
            {paymentMethod === 'BOLETO' && (
                <div className="space-y-5">
                    <div className="flex items-center gap-2 text-sm text-blue-700 bg-blue-50 border border-blue-100 rounded-xl px-4 py-3">
                        <Clock className="w-4 h-4 shrink-0" />
                        Aguardando pagamento do boleto...
                    </div>

                    {result.boletoBarcode && (
                        <div className="flex items-center gap-2 bg-white border border-gray-200 rounded-xl p-3">
                            <p className="text-xs text-gray-500 font-mono flex-1 truncate">{result.boletoBarcode}</p>
                            <button
                                onClick={() => copy(result.boletoBarcode!)}
                                className="shrink-0 flex items-center gap-1 text-xs font-semibold text-brand-secondary hover:text-brand-primary transition-colors"
                            >
                                {copied ? <Check className="w-4 h-4" /> : <Copy className="w-4 h-4" />}
                                {copied ? 'Copiado!' : 'Copiar'}
                            </button>
                        </div>
                    )}

                    {result.boletoUrl && (
                        <a
                            href={result.boletoUrl}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="flex items-center justify-center gap-2 w-full bg-brand-red-primary text-white font-bold py-4 rounded-xl hover:bg-brand-secondary transition-colors"
                        >
                            <ExternalLink className="w-4 h-4" />
                            Abrir Boleto
                        </a>
                    )}

                    <p className="text-xs text-center text-gray-400">
                        Vencimento em 1 dia útil. Aprovação em até 3 dias após o pagamento.
                    </p>
                </div>
            )}

            {paymentMethod === 'CREDIT_CARD' && (
                <div role="status" className="flex items-center gap-2 text-sm text-amber-700 bg-amber-50 border border-amber-100 rounded-xl px-4 py-3">
                    <Clock className="w-4 h-4 shrink-0" />
                    Aguardando confirmação do pagamento no cartão...
                    <Loader2 className="w-3 h-3 animate-spin ml-auto" />
                </div>
            )}

            <button
                type="button"
                onClick={() => void refreshStatus()}
                disabled={isRefreshing}
                className="w-full rounded-xl border border-brand-secondary px-4 py-3 text-sm font-semibold text-brand-secondary transition hover:bg-brand-secondary/5 disabled:cursor-wait disabled:opacity-60"
            >
                {isRefreshing ? 'Consultando pagamento...' : 'Já paguei — consultar status'}
            </button>

            <button
                type="button"
                onClick={onBack}
                className="w-full border-2 border-gray-200 text-gray-600 font-bold py-4 rounded-xl hover:border-gray-300 transition"
            >
                ← Voltar às formas de pagamento
            </button>

        </div>
    );
}
