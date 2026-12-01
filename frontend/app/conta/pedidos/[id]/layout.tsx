import type { Metadata } from 'next';

export const metadata: Metadata = {
  title: 'Detalhes do Pedido',
};

export default function Layout({ children }: { children: React.ReactNode }) {
  return children;
}
