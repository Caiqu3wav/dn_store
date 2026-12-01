import api from '@/lib/axios';

export interface Address {
  id?: string;
  street: string;
  number: string;
  complement?: string;
  neighborhood?: string;
  city: string;
  state: string;
  zipCode: string;
}

export interface AccountProfile {
  id: string;
  name: string;
  email: string;
  phone?: string;
  role: 'USER' | 'ADMIN';
  emailMfaEnabled: boolean;
}

export interface CustomerOrderItem {
  id: string;
  productId: string | null;
  productName: string;
  imageUrl: string | null;
  size: string | null;
  color: string | null;
  quantity: number;
  unitPrice: number;
  subtotal: number;
}

export interface CustomerOrderTrackingEvent {
  id: string | null;
  status: string;
  title: string;
  description: string | null;
  location: string | null;
  occurredAt: string;
}

export interface CustomerOrderPayment {
  id: string | null;
  status: string | null;
  paymentMethod: string | null;
  installments: number | null;
  amount: number | null;
  paidAt: string | null;
  canResumePayment: boolean;
  pixQrCode: string | null;
  pixCopyPaste: string | null;
  boletoUrl: string | null;
  boletoBarcode: string | null;
}

export interface CustomerOrderSummary {
  id: string;
  createdAt: string;
  status: string;
  total: number;
  shippingCost: number;
  shippingType: string | null;
  shippingDeadlineDays: number | null;
  carrierName: string | null;
  trackingCode: string | null;
  trackingUrl: string | null;
  itemCount: number;
  itemsPreview: CustomerOrderItem[];
}

export interface CustomerOrderDetail {
  id: string;
  createdAt: string;
  status: string;
  itemsSubtotal: number;
  shippingCost: number;
  discountAmount: number;
  couponCode: string | null;
  total: number;
  shippingType: string | null;
  shippingDeadlineDays: number | null;
  carrierName: string | null;
  trackingCode: string | null;
  trackingUrl: string | null;
  trackingUpdatedAt: string | null;
  shippedAt: string | null;
  deliveredAt: string | null;
  manualPaymentConfirmed: boolean;
  address: Address | null;
  items: CustomerOrderItem[];
  payment: CustomerOrderPayment | null;
  timeline: CustomerOrderTrackingEvent[];
}

export const accountService = {
  getProfile: async () => (await api.get<AccountProfile>('/account/me')).data,
  updateProfile: async (data: { name: string; phone: string }) => (await api.put('/account/me', data)).data,
  setEmailMfaEnabled: async (enabled: boolean) => (await api.put<AccountProfile>('/account/me/email-mfa', { enabled })).data,
  getAddresses: async () => (await api.get<Address[]>('/account/addresses')).data,
  addAddress: async (data: Address) => (await api.post<Address>('/account/addresses', data)).data,
  deleteAddress: async (id: string) => api.delete(`/account/addresses/${id}`),
  getOrders: async () => (await api.get<CustomerOrderSummary[]>('/account/orders')).data,
  getOrderDetail: async (id: string) => (await api.get<CustomerOrderDetail>(`/account/orders/${id}`)).data,
};