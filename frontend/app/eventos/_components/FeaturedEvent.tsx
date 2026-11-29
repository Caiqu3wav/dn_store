'use client';

import { motion } from 'framer-motion';
import Link from 'next/link';
import { Calendar, MapPin, ExternalLink, Timer, ArrowRight, Users, CalendarClock } from 'lucide-react';
import { useNextEvent } from '../../../hooks/useEventCalendar';
import { LOCATION_TBD, formatEventDate, safeHttpUrl, safeMapsEmbedUrl } from '../../../lib/eventFormat';
import type { CalendarEvent } from '../../../services/eventService';

const cardClass = 'bg-white rounded-3xl p-8 md:p-12 shadow-2xl border border-gray-100 relative overflow-hidden';

function InfoRow({ icon: Icon, label, children }: { icon: typeof Calendar; label: string; children: React.ReactNode }) {
  return (
    <div className="flex items-center gap-4">
      <div className="w-14 h-14 bg-gray-50 rounded-2xl flex items-center justify-center shrink-0 border border-gray-100 shadow-sm">
        <Icon className="w-7 h-7 text-brand-red-primary" />
      </div>
      <div>
        <span className="block text-sm text-brand-red-primary font-bold uppercase tracking-wider mb-1">{label}</span>
        <span className="block text-lg font-bold text-foreground">{children}</span>
      </div>
    </div>
  );
}

function EventMap({ event }: { event: CalendarEvent }) {
  const embed = safeMapsEmbedUrl(event.mapEmbedUrl);
  const mapsLink = safeHttpUrl(event.mapUrl);
  const cover = safeHttpUrl(event.imageUrl);
  const place = event.location || LOCATION_TBD;

  return (
    <motion.div
      initial={{ opacity: 0, y: 20 }}
      whileInView={{ opacity: 1, y: 0 }}
      viewport={{ once: true }}
      transition={{ duration: 0.8, delay: 0.2 }}
      className="relative h-full min-h-[400px] lg:min-h-[600px] rounded-3xl overflow-hidden shadow-2xl group border-4 border-white"
    >
      {embed ? (
        <iframe
          src={embed}
          title={`Mapa: ${place}`}
          width="100%"
          height="100%"
          style={{ border: 0 }}
          allowFullScreen
          loading="lazy"
          referrerPolicy="no-referrer-when-downgrade"
          className="absolute inset-0 z-0"
        />
      ) : (
        <div className="absolute inset-0 z-0 bg-gray-100 flex items-center justify-center">
          <MapPin className="w-16 h-16 text-gray-300" aria-hidden="true" />
        </div>
      )}

      {embed && cover && (
        <div className="absolute inset-0 z-10 bg-white transition-opacity duration-500 group-hover:opacity-0 group-hover:pointer-events-none">
          {/* <img> de propósito: a URL é digitada pelo admin e pode ser de qualquer host (next/image só aceita os de next.config.ts). */}
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img src={cover} alt={`Local da ${event.name}`} className="absolute inset-0 w-full h-full object-cover" />
          <div className="absolute inset-0 bg-gradient-to-t from-black/80 via-black/30 to-transparent flex flex-col justify-end p-8">
            <div className="transform translate-y-4 group-hover:translate-y-0 transition-transform duration-300">
              <div className="flex items-center gap-2 text-white/80 mb-2">
                <MapPin className="w-5 h-5" />
                <span className="font-medium text-sm tracking-wide uppercase">Passe o mouse para explorar</span>
              </div>
              <h4 className="text-3xl font-black text-white">{place}</h4>
            </div>
          </div>
        </div>
      )}

      {mapsLink && (
        <div className="absolute top-4 right-4 z-20 opacity-100 lg:opacity-0 lg:group-hover:opacity-100 transition-opacity duration-300">
          <Link
            href={mapsLink}
            target="_blank"
            rel="noopener noreferrer"
            className="flex items-center gap-2 bg-white text-foreground font-bold px-4 py-2 rounded-lg shadow-lg hover:bg-gray-50 transition-colors text-sm"
          >
            Abrir no Maps
            <ExternalLink className="w-4 h-4" />
          </Link>
        </div>
      )}
    </motion.div>
  );
}

function ComingSoon() {
  return (
    <div className="max-w-2xl mx-auto">
      <div className={`${cardClass} text-center`}>
        <div className="w-16 h-16 mx-auto bg-brand-red-primary/10 rounded-full flex items-center justify-center mb-6">
          <CalendarClock className="w-8 h-8 text-brand-red-primary" />
        </div>
        <h3 className="text-3xl md:text-4xl font-black text-foreground mb-4 leading-tight">Novas etapas em breve</h3>
        <p className="text-gray-600 text-lg leading-relaxed">
          Estamos preparando as próximas etapas do circuito. Volte em breve para conferir as datas e garantir a sua vaga.
        </p>
      </div>
    </div>
  );
}

function Unavailable({ onRetry }: { onRetry: () => void }) {
  return (
    <div className="max-w-2xl mx-auto" role="alert">
      <div className={`${cardClass} text-center`}>
        <h3 className="text-2xl font-black text-foreground mb-3">Não conseguimos carregar o próximo evento</h3>
        <p className="text-gray-600 mb-6">Tente novamente em instantes.</p>
        <button
          type="button"
          onClick={onRetry}
          className="bg-brand-red-primary text-white font-bold px-6 py-3 rounded-xl hover:bg-brand-secondary transition-colors"
        >
          Tentar novamente
        </button>
      </div>
    </div>
  );
}

function Loading() {
  return (
    <div className="grid grid-cols-1 lg:grid-cols-2 gap-12 lg:gap-20" role="status" aria-label="Carregando próximo evento">
      <div className={`${cardClass} min-h-[420px] animate-pulse`} />
      <div className="rounded-3xl bg-gray-100 min-h-[400px] animate-pulse" />
    </div>
  );
}

export function FeaturedEvent() {
  const { data: event, error, isLoading, mutate } = useNextEvent();

  return (
    <section className="py-24 bg-brand-primary relative">
      <div className="container mx-auto px-4 lg:px-8">
        <motion.div
          initial={{ opacity: 0, y: 20 }}
          whileInView={{ opacity: 1, y: 0 }}
          viewport={{ once: true }}
          transition={{ duration: 0.8 }}
          className="mb-16 text-center"
        >
          <h2 style={{ fontFamily: 'DN' }} className="text-4xl md:text-5xl text-foreground tracking-tight">
            Nossos Eventos
          </h2>
          <div className="w-24 h-1 bg-brand-red-primary mx-auto mt-6 rounded-full" />
        </motion.div>

        {isLoading ? (
          <Loading />
        ) : error ? (
          <Unavailable onRetry={() => { void mutate(); }} />
        ) : !event ? (
          <ComingSoon />
        ) : (
          <FeaturedContent event={event} />
        )}
      </div>
    </section>
  );
}

function FeaturedContent({ event }: { event: CalendarEvent }) {
  const registration = safeHttpUrl(event.registrationUrl);
  const hasMap = Boolean(safeMapsEmbedUrl(event.mapEmbedUrl) || safeHttpUrl(event.mapUrl));

  return (
    <div className={hasMap ? 'grid grid-cols-1 lg:grid-cols-2 gap-12 lg:gap-20 items-center' : 'max-w-3xl mx-auto'}>
      <motion.div
        initial={{ opacity: 0, y: 20 }}
        whileInView={{ opacity: 1, y: 0 }}
        viewport={{ once: true }}
        transition={{ duration: 0.8 }}
      >
        <div className={cardClass}>
          <div className="absolute top-0 right-0 w-32 h-32 bg-brand-red-primary/5 rounded-bl-full -z-10" />
          <div className="absolute bottom-0 left-0 w-24 h-24 bg-brand-red-primary/5 rounded-tr-full -z-10" />

          <span className="inline-flex items-center gap-2 text-brand-red-primary font-bold text-sm tracking-[0.2em] uppercase mb-4">
            <Timer className="w-4 h-4" />
            {registration ? 'Inscrições Abertas' : 'Próxima Etapa'}
          </span>

          <h3 className="text-4xl md:text-5xl font-black text-foreground mb-6 leading-tight">{event.name}</h3>

          {event.description && (
            <p className="text-gray-600 text-lg mb-8 leading-relaxed">{event.description}</p>
          )}

          <div className={`space-y-6 ${registration ? 'mb-10' : ''}`}>
            <InfoRow icon={Calendar} label="Data">{formatEventDate(event.date)}</InfoRow>
            <InfoRow icon={MapPin} label="Localização">{event.location || LOCATION_TBD}</InfoRow>
            {registration && (
              <InfoRow icon={Users} label="Vagas">Limitadas - Garanta a sua!</InfoRow>
            )}
          </div>

          {registration && (
            <div className="flex flex-col sm:flex-row gap-4">
              <Link
                href={registration}
                target="_blank"
                rel="noopener noreferrer"
                className="flex-1 bg-brand-red-primary text-white font-black px-6 py-4 rounded-xl transition-all hover:bg-brand-secondary hover:shadow-lg hover:-translate-y-1 text-center text-lg flex items-center justify-center gap-2"
              >
                Garantir Inscrição
                <ArrowRight className="w-5 h-5" />
              </Link>
            </div>
          )}
        </div>
      </motion.div>

      {hasMap && <EventMap event={event} />}
    </div>
  );
}
