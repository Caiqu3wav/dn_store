import useSWR from 'swr';
import { eventService } from '../services/eventService';

/** Próxima etapa publicada. `data === null` = nenhuma; `undefined` = ainda carregando. */
export function useNextEvent() {
  return useSWR('events/next', () => eventService.getNext(), { revalidateOnFocus: false });
}

/** Calendário público; sem `year` o backend escolhe o ano mais relevante. */
export function useEventCalendar(year?: number) {
  return useSWR(
    ['events/calendar', year ?? 'default'],
    () => eventService.getCalendar(year),
    { revalidateOnFocus: false, keepPreviousData: true },
  );
}
