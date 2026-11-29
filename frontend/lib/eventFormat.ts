const MONTHS = [
  'Janeiro', 'Fevereiro', 'Março', 'Abril', 'Maio', 'Junho',
  'Julho', 'Agosto', 'Setembro', 'Outubro', 'Novembro', 'Dezembro',
];

export const LOCATION_TBD = 'Local a definir';

/** "2026-11-22" -> "22 de Novembro". Não usa Date para não deslocar o dia por fuso. */
export function formatEventDay(iso: string): string {
  const [, month, day] = iso.split('-').map(Number);
  return `${day} de ${MONTHS[month - 1]}`;
}

/** "2026-11-22" -> "22 de Novembro de 2026". */
export function formatEventDate(iso: string): string {
  return `${formatEventDay(iso)} de ${iso.slice(0, 4)}`;
}

/** Links vêm do admin: só http(s) vira href, qualquer outra coisa (javascript:, data:...) é descartada. */
export function safeHttpUrl(url?: string | null): string | null {
  return url && /^https?:\/\//i.test(url) ? url : null;
}

/** O mapa vira src de iframe: só o embed oficial do Google Maps. */
export function safeMapsEmbedUrl(url?: string | null): string | null {
  return url && url.startsWith('https://www.google.com/maps/embed?') ? url : null;
}
