'use client';

import { useState } from 'react';
import { PageHeader } from '../_components/ui';
import { cn } from '../../components/ui/Button';
import { NextStageTab } from './_components/NextStageTab';
import { CalendarTab } from './_components/CalendarTab';

const TABS = [
    { id: 'proxima', label: 'Próxima etapa' },
    { id: 'calendario', label: 'Calendário anual' },
] as const;

type TabId = (typeof TABS)[number]['id'];

export default function AdminEventosPage() {
    const [tab, setTab] = useState<TabId>('proxima');

    return (
        <div className="mx-auto max-w-7xl space-y-6">
            <PageHeader eyebrow="Calendário" title="Eventos" description="Gerencie as etapas do circuito." />

            <div role="tablist" aria-label="Seções de eventos" className="flex gap-1 border-b border-adm-line">
                {TABS.map(({ id, label }) => (
                    <button
                        key={id}
                        type="button"
                        role="tab"
                        id={`tab-${id}`}
                        aria-selected={tab === id}
                        aria-controls={`panel-${id}`}
                        onClick={() => setTab(id)}
                        className={cn(
                            '-mb-px border-b-2 px-4 py-2.5 text-sm font-medium transition-colors',
                            tab === id
                                ? 'border-adm-accent text-adm-ink'
                                : 'border-transparent text-adm-ink-muted hover:text-adm-ink',
                        )}
                    >
                        {label}
                    </button>
                ))}
            </div>

            <div role="tabpanel" id={`panel-${tab}`} aria-labelledby={`tab-${tab}`}>
                {tab === 'proxima' ? <NextStageTab /> : <CalendarTab />}
            </div>
        </div>
    );
}
