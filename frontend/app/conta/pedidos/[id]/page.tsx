'use client';

import { useCallback, useEffect, useState } from 'react';
import Link from 'next/link';
import Image from 'next/image';
import { useParams, useRouter } from 'next/navigation';
import {
  AlertTriangle,
  ArrowLeft,
  Check,
  CheckCircle2,
  Clock,
  Copy,
  CreditCard,
  ExternalLink,
  Loader2,
  MapPin,
  Package,
  PackageCheck,
  RefreshCw,
  ShoppingBag,
  Truck,
  XCircle,
} from 'lucide-react';
import { toast } from 'react-hot-toast';
import { useAuth } from '@/app/context/AuthContext';
import { accountService, CustomerOrderDetail } from '@/services/accountService';
import api from '@/lib/axios';
import { getApiErrorMessage } from '@/utils/apiError';
import {
  orderProcessSummary,
  orderStatusLabel,
  orderStatusLightBadgeStyle,
  paymentMethodLabel,
} from '@/utils/orderStatus';
import { getProductImageUrl } from '@/utils/productImage';

const formatBrl = (value?: number | null) =>
  new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' }).format(Number(value ?? 0));

const PROCESS_STEPS = [
  { key: 'PENDING_PAYMENT', label: 'Pedido realizado', icon: ShoppingBag },
  { key: 'PAID', label: 'Pagamento confirmado', icon: CheckCircle2 },
  { key: 'PROCESSING', label: 'Em preparação', icon: Package },
  { key: 'SHIPPED', label: 'Enviado', icon: Truck },
  { key: 'DELIVERED', label: 'Entregue', icon: PackageCheck },
] as const;

const STEP_INDEX: Record<string, number> = {
  PENDING_PAYMENT: 0,
  PAYMENT_FAILED: 0,
  PAID: 1,
  PROCESSING: 2,
  SHIPPED: 3,
  DELIVERED: 4,
};

function buildDefaultCarrierUrl(trackingCode: string | null, carrierName: string | null, trackingUrl: string | null): string | null {
  if (trackingUrl) return trackingUrl;
  if (!trackingCode) return null;
  const carrier = (carrierName ?? '').toLowerCase();
  if (carrier.includes('correios') || /^[A-Z]{2}\d{9}[A-Z]{2}$/i.test(trackingCode.trim())) {
    return `https://rastreamento.correios.com.br/app/index.php`;
  }
  return `https://www.melhorrastreio.com.br/rastreio/${encodeURIComponent(trackingCode.trim())}`;
}

export default function CustomerOrderDetailPage() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const { user, loading: authLoading } = useAuth();

  const [order, setOrder] = useState<CustomerOrderDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [copiedTracking, setCopiedTracking] = useState(false);
  const [copiedPix, setCopiedPix] = useState(false);
  const [syncingPayment, setSyncingPayment] = useState(false);

  const loadOrder = useCallback(async () => {
    if (!id) return;
    setLoading(true);
    setError('');
    try {
      const detail = await accountService.getOrderDetail(id);
      setOrder(detail);
    } catch (err) {
      setError(getApiErrorMessage(err, 'Não foi possível carregar os detalhes deste pedido.'));
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    if (authLoading) return;
    if (!user) {
      router.replace(`/auth?next=${encodeURIComponent(`/conta/pedidos/${id}`)}`);
      return;
    }
    void loadOrder();
  }, [authLoading, id, loadOrder, router, user]);

  const copyText = async (text: string, kind: 'tracking' | 'pix') => {
    try {
      await navigator.clipboard.writeText(text);
      if (kind === 'tracking') {
        setCopiedTracking(true);
        setTimeout(() => setCopiedTracking(false), 2000);
      } else {
        setCopiedPix(true);
        setTimeout(() => setCopiedPix(false), 2000);
      }
      toast.success(kind === 'tracking' ? 'Código de rastreio copiado!' : 'Código Pix copiado!');
    } catch {
      toast.error('Não foi possível copiar para a área de transferência.');
    }
  };

  const handleSyncPayment = async () => {
    if (!order || syncingPayment) return;
    setSyncingPayment(true);
    try {
      await api.post(`/payment/order/${order.id}/sync`);
      await loadOrder();
      toast.success('Status do pagamento atualizado.');
    } catch (err) {
      toast.error(getApiErrorMessage(err, 'Não foi possível consultar o pagamento agora.'));
    } finally {
      setSyncingPayment(false);
    }
  };

  const handleResumeCheckoutPayment = () => {
    if (!order) return;
    sessionStorage.setItem('dn-store-payment-order', order.id);
    router.push('/checkout');
  };

  if (authLoading || (!user && !error)) {
    return (
      <div className="min-h-screen bg-gray-100 pt-32 pb-20 text-center text-gray-600">
        Verificando sua sessão...
      </div>
    );
  }

  if (loading) {
    return (
      <div className="min-h-screen bg-gray-100 pt-28 pb-20">
        <div className="mx-auto max-w-5xl px-4">
          <div className="flex items-center justify-center gap-3 rounded-2xl bg-white p-12 shadow-sm">
            <Loader2 className="h-6 w-6 animate-spin text-brand-red-primary" />
            <span className="text-sm font-medium text-gray-600">Carregando detalhes do pedido...</span>
          </div>
        </div>
      </div>
    );
  }

  if (error || !order) {
    return (
      <div className="min-h-screen bg-gray-100 pt-28 pb-20">
        <div className="mx-auto max-w-3xl px-4">
          <div className="rounded-2xl bg-white p-8 text-center shadow-sm">
            <AlertTriangle className="mx-auto mb-3 h-10 w-10 text-amber-500" />
            <h1 className="text-xl font-bold text-gray-900">Pedido indisponível</h1>
            <p className="mt-2 text-sm text-gray-600">{error || 'Pedido não encontrado.'}</p>
            <Link
              href="/conta#pedidos"
              className="mt-6 inline-flex items-center gap-2 rounded-lg bg-brand-red-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-brand-secondary"
            >
              <ArrowLeft className="h-4 w-4" />
              Voltar para meus pedidos
            </Link>
          </div>
        </div>
      </div>
    );
  }

  const isExceptionState = ['CANCELLED', 'EXPIRED', 'PAYMENT_REVIEW', 'PAYMENT_FAILED'].includes(order.status);
  const currentStepIdx = STEP_INDEX[order.status] ?? 0;
  const externalTrackingHref = buildDefaultCarrierUrl(order.trackingCode, order.carrierName, order.trackingUrl);

  return (
    <div className="min-h-screen bg-gray-100 pt-28 pb-20 text-gray-900">
      <div className="mx-auto max-w-5xl space-y-6 px-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <Link
            href="/conta#pedidos"
            className="inline-flex items-center gap-2 text-sm font-semibold text-gray-600 transition hover:text-brand-red-primary"
          >
            <ArrowLeft className="h-4 w-4" />
            Voltar para meus pedidos
          </Link>
          <span className="font-mono text-xs text-gray-500">ID completo: {order.id}</span>
        </div>

        {/* Cabeçalho e Progresso Atual */}
        <section className="rounded-2xl bg-white p-6 shadow-sm ring-1 ring-gray-200/70">
          <div className="flex flex-wrap items-start justify-between gap-4 border-b border-gray-100 pb-5">
            <div>
              <div className="flex flex-wrap items-center gap-3">
                <h1 className="text-2xl font-black text-gray-900">Pedido #{order.id.slice(0, 8)}</h1>
                <span className={`inline-flex items-center rounded-full border px-3 py-1 text-xs font-bold ${orderStatusLightBadgeStyle(order.status)}`}>
                  {orderStatusLabel(order.status)}
                </span>
              </div>
              <p className="mt-1 text-sm text-gray-500">
                Realizado em {new Date(order.createdAt).toLocaleString('pt-BR', { dateStyle: 'long', timeStyle: 'short' })}
              </p>
              <p className="mt-2 text-sm font-medium text-gray-700">{orderProcessSummary(order.status)}</p>
            </div>
            <div className="text-left sm:text-right">
              <span className="text-xs font-semibold uppercase tracking-wide text-gray-500">Valor total</span>
              <p className="text-2xl font-black text-gray-900 tabular-nums">{formatBrl(order.total)}</p>
            </div>
          </div>

          {/* Stepper visual do processo */}
          {isExceptionState ? (
            <div
              role="status"
              className={`mt-5 flex items-start gap-3 rounded-xl border p-4 text-sm ${
                order.status === 'PAYMENT_REVIEW'
                  ? 'border-amber-200 bg-amber-50 text-amber-900'
                  : 'border-red-200 bg-red-50 text-red-900'
              }`}
            >
              {order.status === 'PAYMENT_REVIEW' ? (
                <Clock className="mt-0.5 h-5 w-5 shrink-0 text-amber-600" />
              ) : (
                <XCircle className="mt-0.5 h-5 w-5 shrink-0 text-red-600" />
              )}
              <div>
                <p className="font-bold">{orderStatusLabel(order.status)}</p>
                <p className="mt-0.5 text-xs opacity-90">{orderProcessSummary(order.status)}</p>
              </div>
            </div>
          ) : (
            <div className="mt-6">
              <ol className="grid grid-cols-1 gap-4 sm:grid-cols-5">
                {PROCESS_STEPS.map((step, index) => {
                  const Icon = step.icon;
                  const completed = index < currentStepIdx || order.status === 'DELIVERED';
                  const current = index === currentStepIdx && order.status !== 'DELIVERED';
                  return (
                    <li
                      key={step.key}
                      className={`flex items-center gap-3 rounded-xl border p-3 sm:flex-col sm:items-start sm:gap-2 ${
                        completed
                          ? 'border-green-200 bg-green-50/70 text-green-900'
                          : current
                            ? 'border-brand-red-primary bg-red-50/60 text-brand-red-primary ring-1 ring-brand-red-primary/30'
                            : 'border-gray-200 bg-gray-50/70 text-gray-400'
                      }`}
                    >
                      <div
                        className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-full ${
                          completed
                            ? 'bg-green-600 text-white'
                            : current
                              ? 'bg-brand-red-primary text-white'
                              : 'bg-gray-200 text-gray-500'
                        }`}
                      >
                        {completed ? <Check className="h-4 w-4" /> : <Icon className="h-4 w-4" />}
                      </div>
                      <div>
                        <p className="text-xs font-bold leading-tight">{step.label}</p>
                        <p className="mt-0.5 text-[11px] opacity-80">
                          {completed ? 'Concluído' : current ? 'Etapa atual' : 'Aguardando'}
                        </p>
                      </div>
                    </li>
                  );
                })}
              </ol>
            </div>
          )}
        </section>

        <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
          {/* Coluna principal: Rastreio + Itens */}
          <div className="space-y-6 lg:col-span-2">
            {/* Entrega e Rastreio */}
            <section className="rounded-2xl bg-white p-6 shadow-sm ring-1 ring-gray-200/70">
              <h2 className="mb-4 flex items-center gap-2 text-lg font-bold">
                <Truck className="h-5 w-5 text-brand-red-primary" />
                Entrega e rastreio
              </h2>

              <div className="grid grid-cols-1 gap-4 rounded-xl bg-gray-50 p-4 text-sm sm:grid-cols-2">
                <div>
                  <span className="text-xs font-semibold uppercase text-gray-500">Modalidade</span>
                  <p className="mt-0.5 font-semibold text-gray-900">
                    {order.carrierName ? `${order.carrierName} · ` : ''}
                    {order.shippingType || 'Entrega padrão'}
                  </p>
                  {order.shippingDeadlineDays && (
                    <p className="text-xs text-gray-600">
                      Prazo estimado: {order.shippingDeadlineDays}{' '}
                      {order.shippingDeadlineDays === 1 ? 'dia útil' : 'dias úteis'} após a postagem
                    </p>
                  )}
                </div>

                {order.address && (
                  <div>
                    <span className="flex items-center gap-1 text-xs font-semibold uppercase text-gray-500">
                      <MapPin className="h-3.5 w-3.5" />
                      Endereço de entrega
                    </span>
                    <p className="mt-0.5 text-gray-800">
                      {order.address.street}, {order.address.number}
                      {order.address.complement ? ` — ${order.address.complement}` : ''}
                    </p>
                    <p className="text-xs text-gray-600">
                      {order.address.neighborhood ? `${order.address.neighborhood}, ` : ''}
                      {order.address.city}/{order.address.state} · CEP {order.address.zipCode}
                    </p>
                  </div>
                )}
              </div>

              {/* Código de Rastreio */}
              <div className="mt-4 rounded-xl border border-gray-200 p-4">
                {order.trackingCode ? (
                  <div className="flex flex-wrap items-center justify-between gap-3">
                    <div>
                      <span className="text-xs font-semibold uppercase text-gray-500">Código de rastreio</span>
                      <p className="mt-0.5 font-mono text-base font-bold text-gray-900">{order.trackingCode}</p>
                    </div>
                    <div className="flex flex-wrap items-center gap-2">
                      <button
                        type="button"
                        onClick={() => { void copyText(order.trackingCode!, 'tracking'); }}
                        className="inline-flex items-center gap-1.5 rounded-lg border border-gray-300 bg-white px-3 py-2 text-xs font-semibold text-gray-700 hover:bg-gray-50"
                      >
                        {copiedTracking ? <Check className="h-3.5 w-3.5 text-green-600" /> : <Copy className="h-3.5 w-3.5" />}
                        {copiedTracking ? 'Copiado' : 'Copiar código'}
                      </button>
                      {externalTrackingHref && (
                        <a
                          href={externalTrackingHref}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="inline-flex items-center gap-1.5 rounded-lg bg-brand-red-primary px-3 py-2 text-xs font-semibold text-white hover:bg-brand-secondary"
                        >
                          Rastrear na transportadora
                          <ExternalLink className="h-3.5 w-3.5" />
                        </a>
                      )}
                    </div>
                  </div>
                ) : (
                  <p className="text-sm text-gray-600">
                    {['PAID', 'PROCESSING'].includes(order.status)
                      ? 'Seu pedido está em preparação. Assim que for despachado, o código de rastreio aparecerá aqui.'
                      : order.status === 'SHIPPED'
                        ? 'Pedido despachado pela loja. Em caso de dúvida sobre a entrega, entre em contato pelo suporte.'
                        : 'Nenhum código de rastreio disponível para este pedido.'}
                  </p>
                )}
              </div>

              {/* Linha do tempo */}
              <div className="mt-6">
                <h3 className="mb-3 text-sm font-bold uppercase tracking-wide text-gray-500">
                  Histórico do pedido
                </h3>
                {order.timeline.length === 0 ? (
                  <p className="text-sm text-gray-500">Nenhuma movimentação registrada ainda.</p>
                ) : (
                  <ol className="relative space-y-4 border-l-2 border-gray-200 pl-5">
                    {order.timeline.map((event, idx) => {
                      const isLatest = idx === order.timeline.length - 1;
                      return (
                        <li key={event.id ?? `${event.status}-${idx}`} className="relative">
                          <span
                            className={`absolute -left-[27px] top-1 h-3 w-3 rounded-full border-2 border-white ${
                              isLatest ? 'bg-brand-red-primary ring-2 ring-brand-red-primary/30' : 'bg-gray-400'
                            }`}
                          />
                          <div className="flex flex-wrap items-baseline justify-between gap-2">
                            <p className="text-sm font-bold text-gray-900">{event.title}</p>
                            <time className="text-xs text-gray-500">
                              {new Date(event.occurredAt).toLocaleString('pt-BR', { dateStyle: 'short', timeStyle: 'short' })}
                            </time>
                          </div>
                          {event.description && (
                            <p className="mt-0.5 text-sm text-gray-600">{event.description}</p>
                          )}
                          {event.location && (
                            <p className="mt-0.5 text-xs text-gray-500">Local: {event.location}</p>
                          )}
                        </li>
                      );
                    })}
                  </ol>
                )}
              </div>
            </section>

            {/* Itens comprados */}
            <section className="rounded-2xl bg-white p-6 shadow-sm ring-1 ring-gray-200/70">
              <h2 className="mb-4 flex items-center gap-2 text-lg font-bold">
                <Package className="h-5 w-5 text-brand-red-primary" />
                Itens da compra ({order.items.reduce((acc, item) => acc + item.quantity, 0)})
              </h2>
              <div className="divide-y divide-gray-100">
                {order.items.map((item) => {
                  const img = item.imageUrl || getProductImageUrl(item.productName);
                  return (
                    <div key={item.id} className="flex items-center justify-between gap-4 py-4 first:pt-0 last:pb-0">
                      <div className="flex min-w-0 items-center gap-4">
                        {img ? (
                          <div
                            className="h-16 w-16 shrink-0 rounded-xl bg-gray-100 bg-cover bg-center ring-1 ring-gray-200"
                            style={{ backgroundImage: `url(${img})` }}
                          />
                        ) : (
                          <div className="flex h-16 w-16 shrink-0 items-center justify-center rounded-xl bg-gray-100 text-gray-400">
                            <Package className="h-6 w-6" />
                          </div>
                        )}
                        <div className="min-w-0">
                          {item.productId ? (
                            <Link
                              href={`/produtos/${item.productId}`}
                              className="font-bold text-gray-900 hover:text-brand-red-primary hover:underline"
                            >
                              {item.productName}
                            </Link>
                          ) : (
                            <p className="font-bold text-gray-900">{item.productName}</p>
                          )}
                          <p className="mt-0.5 text-xs text-gray-500">
                            {item.size ? `Tamanho: ${item.size}` : ''}
                            {item.size && item.color ? ' · ' : ''}
                            {item.color ? `Cor: ${item.color}` : ''}
                          </p>
                          <p className="mt-0.5 text-xs text-gray-600">
                            {item.quantity} × {formatBrl(item.unitPrice)}
                          </p>
                        </div>
                      </div>
                      <span className="shrink-0 font-bold text-gray-900 tabular-nums">
                        {formatBrl(item.subtotal)}
                      </span>
                    </div>
                  );
                })}
              </div>
            </section>
          </div>

          {/* Coluna lateral: Resumo financeiro e Pagamento */}
          <aside className="space-y-6">
            <section className="rounded-2xl bg-white p-6 shadow-sm ring-1 ring-gray-200/70">
              <h2 className="mb-4 flex items-center gap-2 text-lg font-bold">
                <CreditCard className="h-5 w-5 text-brand-red-primary" />
                Pagamento e valores
              </h2>

              <dl className="space-y-2.5 text-sm">
                <div className="flex justify-between text-gray-600">
                  <dt>Subtotal dos itens</dt>
                  <dd className="tabular-nums">{formatBrl(order.itemsSubtotal)}</dd>
                </div>
                <div className="flex justify-between text-gray-600">
                  <dt>Frete</dt>
                  <dd className="tabular-nums">{formatBrl(order.shippingCost)}</dd>
                </div>
                {Number(order.discountAmount) > 0 && (
                  <div className="flex justify-between text-green-700">
                    <dt>Desconto {order.couponCode ? `(${order.couponCode})` : ''}</dt>
                    <dd className="tabular-nums">- {formatBrl(order.discountAmount)}</dd>
                  </div>
                )}
                <div className="flex justify-between border-t border-gray-200 pt-3 text-base font-black text-gray-900">
                  <dt>Total</dt>
                  <dd className="tabular-nums">{formatBrl(order.total)}</dd>
                </div>
              </dl>

              {order.payment && (
                <div className="mt-5 space-y-3 border-t border-gray-100 pt-4 text-sm">
                  <div className="flex justify-between">
                    <span className="text-gray-500">Forma de pagamento</span>
                    <span className="font-semibold text-gray-900">
                      {order.manualPaymentConfirmed
                        ? 'Confirmado pela loja'
                        : paymentMethodLabel(order.payment.paymentMethod)}
                    </span>
                  </div>
                  {order.payment.installments && order.payment.installments > 1 && (
                    <div className="flex justify-between">
                      <span className="text-gray-500">Parcelas</span>
                      <span className="font-medium text-gray-900">{order.payment.installments}x</span>
                    </div>
                  )}
                  {order.payment.paidAt && (
                    <div className="flex justify-between">
                      <span className="text-gray-500">Confirmado em</span>
                      <span className="font-medium text-gray-900">
                        {new Date(order.payment.paidAt).toLocaleString('pt-BR', { dateStyle: 'short', timeStyle: 'short' })}
                      </span>
                    </div>
                  )}

                  {order.payment.canResumePayment && (
                    <div className="mt-4 space-y-3 rounded-xl border border-amber-200 bg-amber-50 p-4">
                      <p className="text-xs font-semibold text-amber-900">
                        Este pedido ainda aguarda pagamento.
                      </p>

                      {order.payment.pixQrCode && (
                        <div className="flex flex-col items-center gap-2 rounded-lg bg-white p-3">
                          <div className="relative h-36 w-36">
                            <Image
                              src={`data:image/png;base64,${order.payment.pixQrCode}`}
                              alt="QR Code Pix"
                              fill
                              className="object-contain"
                            />
                          </div>
                          {order.payment.pixCopyPaste && (
                            <button
                              type="button"
                              onClick={() => { void copyText(order.payment!.pixCopyPaste!, 'pix'); }}
                              className="inline-flex w-full items-center justify-center gap-1.5 rounded-lg border border-gray-300 px-3 py-2 text-xs font-semibold text-gray-800 hover:bg-gray-50"
                            >
                              {copiedPix ? <Check className="h-3.5 w-3.5 text-green-600" /> : <Copy className="h-3.5 w-3.5" />}
                              {copiedPix ? 'Pix copiado!' : 'Copiar Pix copia e cola'}
                            </button>
                          )}
                        </div>
                      )}

                      {order.payment.boletoUrl && (
                        <a
                          href={order.payment.boletoUrl}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="inline-flex w-full items-center justify-center gap-1.5 rounded-lg bg-gray-900 px-3 py-2 text-xs font-semibold text-white hover:bg-gray-800"
                        >
                          Abrir boleto bancário
                          <ExternalLink className="h-3.5 w-3.5" />
                        </a>
                      )}

                      {!order.payment.pixQrCode && !order.payment.boletoUrl && (
                        <button
                          type="button"
                          onClick={handleResumeCheckoutPayment}
                          className="w-full rounded-lg bg-brand-red-primary px-4 py-2.5 text-xs font-bold text-white hover:bg-brand-secondary"
                        >
                          Escolher forma de pagamento
                        </button>
                      )}

                      {order.payment.id && (
                        <button
                          type="button"
                          onClick={() => { void handleSyncPayment(); }}
                          disabled={syncingPayment}
                          className="inline-flex w-full items-center justify-center gap-1.5 rounded-lg border border-amber-300 bg-white px-3 py-2 text-xs font-semibold text-amber-900 hover:bg-amber-100/60 disabled:opacity-60"
                        >
                          <RefreshCw className={`h-3.5 w-3.5 ${syncingPayment ? 'animate-spin' : ''}`} />
                          {syncingPayment ? 'Consultando...' : 'Já paguei — atualizar status'}
                        </button>
                      )}
                    </div>
                  )}
                </div>
              )}
            </section>
          </aside>
        </div>
      </div>
    </div>
  );
}
