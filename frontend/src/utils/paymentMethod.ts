export type PaymentMethodCategory = 'CASH' | 'BANK_TRANSFER';

export const getPaymentMethodCategory = (method?: string): PaymentMethodCategory | string => {
  if (method === 'QR' || method === 'BANK_TRANSFER') return 'BANK_TRANSFER';
  if (method === 'CASH') return 'CASH';
  return method ?? '';
};

export const getPaymentMethodLabel = (method?: string): string => {
  const category = getPaymentMethodCategory(method);
  if (category === 'CASH') return 'Tiền mặt';
  if (category === 'BANK_TRANSFER') return 'Chuyển khoản';
  return method || '—';
};

export const PAYMENT_METHOD_FILTER_OPTIONS = [
  { value: 'CASH', label: 'Tiền mặt' },
  { value: 'BANK_TRANSFER', label: 'Chuyển khoản' },
];
