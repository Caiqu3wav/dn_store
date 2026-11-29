'use client';

import { useState } from 'react';
import { motion } from 'framer-motion';
import Link from 'next/link';
import { MapPin } from 'lucide-react';
import { useEventCalendar } from '../../../hooks/useEventCalendar';
import { LOCATION_TBD, formatEventDay, safeHttpUrl } from '../../../lib/eventFormat';
import type { CalendarEvent } from '../../../services/eventService';

const disabledButton = 'w-full cursor-not-allowed bg-white/10 text-white/60 font-bold py-3 rounded-lg text-sm';
const linkButton = 'block w-full font-bold py-3 rounded-lg transition-colors text-sm text-center';

function EventCard({ event, index }: { event: CalendarEvent; index: number }) {
  const isNext = event.status === 'NEXT';
  const isPast = event.status === 'COMPLETED';
  const registration = safeHttpUrl(event.registrationUrl);
  const coverage = safeHttpUrl(event.coverageUrl);

  return (
    <motion.div
      initial={{ opacity: 0, y: 20 }}
      whileInView={{ opacity: 1, y: 0 }}
      viewport={{ once: true }}
      transition={{ duration: 0.8, delay: index * 0.1 }}
      className={`relative rounded-3xl p-6 backdrop-blur-sm border flex flex-col h-full transition-all duration-300 ${
        isNext
          ? 'bg-brand-red-primary/10 border-brand-red-primary shadow-[0_0_30px_rgba(199,8,8,0.15)] hover:bg-brand-red-primary/20 hover:-translate-y-2'
          : isPast
            ? 'bg-white/5 border-white/5 opacity-60 grayscale hover:grayscale-0 hover:opacity-100'
            : 'bg-white/5 border-white/10 hover:bg-white/10 hover:border-white/20 hover:-translate-y-2'
      }`}
    >
      {isNext && (
        <div className="absolute -top-3 left-1/2 -translate-x-1/2 bg-brand-secondary text-white text-xs font-black px-4 py-1 rounded-full uppercase tracking-wider shadow-lg whitespace-nowrap">
          Próxima Etapa
        </div>
      )}
      {isPast && (
        <div className="absolute -top-3 left-1/2 -translate-x-1/2 bg-gray-600 text-white text-xs font-bold px-3 py-1 rounded-full uppercase tracking-wider">
          Realizado
        </div>
      )}
      {event.status === 'UPCOMING' && (
        <div className="absolute -top-3 left-1/2 -translate-x-1/2 bg-white/15 text-white text-xs font-bold px-3 py-1 rounded-full uppercase tracking-wider whitespace-nowrap">
          Em breve
        </div>
      )}

      <div className="mb-6 flex-1">
        <span className={`text-xs uppercase tracking-[0.2em] font-bold block mb-2 ${isNext ? 'text-brand-secondary' : 'text-gray-400'}`}>
          {formatEventDay(event.date)}
        </span>
        <h3 className="text-2xl font-black text-white mb-2 leading-tight">{event.name}</h3>
        {event.description && <p className="text-gray-400 text-sm line-clamp-3">{event.description}</p>}
      </div>

      <div className="mt-auto pt-6 border-t border-white/10">
        <div className="flex items-center gap-2 text-gray-300 mb-4">
          <MapPin className={`w-4 h-4 ${isNext ? 'text-brand-secondary' : ''}`} />
          <span className="text-sm font-medium">{event.location || LOCATION_TBD}</span>
        </div>

        {isPast ? (
          coverage ? (
            <Link href={coverage} target="_blank" rel="noopener noreferrer"
              className={`${linkButton} bg-white/10 text-white hover:bg-white/20`}>
              Cobertura
            </Link>
          ) : (
            <button className={disabledButton} disabled>Cobertura indisponível</button>
          )
        ) : registration ? (
          <Link href={registration} target="_blank" rel="noopener noreferrer"
            className={`${linkButton} ${isNext
              ? 'bg-brand-secondary text-white hover:bg-brand-red-primary'
              : 'bg-white/10 text-white hover:bg-white/20'}`}>
            Inscreva-se
          </Link>
        ) : (
          <button className={disabledButton} disabled
            aria-label={isNext ? `Inscrições em breve para ${event.name}` : `Informações indisponíveis para ${event.name}`}>
            {isNext ? 'Inscrições em breve' : 'Informações indisponíveis'}
          </button>
        )}
      </div>
    </motion.div>
  );
}

export function AnnualCalendar() {
  const [year, setYear] = useState<number | undefined>(undefined);
  const { data, error, isLoading, mutate } = useEventCalendar(year);
  const years = data?.availableYears ?? [];
  const shownYear = data?.year;

  return (
    <section className="py-24 bg-foreground relative">
      <div className="container mx-auto px-4 lg:px-8">
        <motion.div
          initial={{ opacity: 0, y: 20 }}
          whileInView={{ opacity: 1, y: 0 }}
          viewport={{ once: true }}
          transition={{ duration: 0.8 }}
          className="text-center mb-12"
        >
          <h2 style={{ fontFamily: 'DN' }} className="text-4xl md:text-5xl text-white tracking-tight">
            Calendário <span className="text-brand-secondary">Anual</span>
          </h2>
          <p className="text-gray-300 mt-4 max-w-2xl mx-auto text-lg">
            Programe-se para as próximas etapas do nosso circuito. Prepare sua bike e venha fazer história com a gente.
          </p>
        </motion.div>

        {years.length > 1 && (
          <div role="tablist" aria-label="Ano do calendário" className="flex flex-wrap justify-center gap-2 mb-12">
            {years.map(y => (
              <button
                key={y}
                type="button"
                role="tab"
                aria-selected={y === shownYear}
                onClick={() => setYear(y)}
                className={`px-5 py-2 rounded-full text-sm font-bold transition-colors ${
                  y === shownYear
                    ? 'bg-brand-secondary text-white'
                    : 'bg-white/10 text-gray-300 hover:bg-white/20'
                }`}
              >
                {y}
              </button>
            ))}
          </div>
        )}

        {error && !data ? (
          <div role="alert" className="text-center text-gray-300">
            <p className="text-lg mb-4">Não conseguimos carregar o calendário agora. Tente novamente em instantes.</p>
            <button
              type="button"
              onClick={() => { void mutate(); }}
              className="bg-brand-secondary text-white font-bold px-6 py-3 rounded-lg hover:bg-brand-red-primary transition-colors"
            >
              Tentar novamente
            </button>
          </div>
        ) : isLoading ? (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6" role="status" aria-label="Carregando calendário">
            {Array.from({ length: 4 }, (_, i) => (
              <div key={i} className="rounded-3xl bg-white/5 border border-white/10 min-h-64 animate-pulse" />
            ))}
          </div>
        ) : !data || data.events.length === 0 ? (
          <p className="text-center text-gray-300 text-lg">Novas etapas em breve.</p>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6">
            {data.events.map((event, index) => (
              <EventCard key={event.id} event={event} index={index} />
            ))}
          </div>
        )}
      </div>
    </section>
  );
}
