'use client';

import { useMemo, useState } from 'react';
import useSWR, { useSWRConfig } from 'swr';
import { Calendar, Edit, Plus, Save, Trash2 } from 'lucide-react';
import { toast } from 'react-hot-toast';
import {
    AdminCalendarEvent,
    AdminCalendarResponse,
    CalendarEventRequest,
    EventStatus,
    eventService,
} from '@/services/eventService';
import { fetcher } from '@/services/productService';
import { Badge, BadgeTone, Button, Card, EmptyState, ErrorState, IconButton, TableSkeletonRows } from '../../_components/ui';
import { Checkbox, Field, Input, Select, Textarea } from '../../_components/form';
import { Modal } from '../../_components/Modal';
import { useConfirm } from '../../_components/confirm';
import { Table, TableWrap, Tbody, Td, Th, Thead, rowClass } from '../../_components/table';

const STATUS_BADGE: Record<EventStatus, { label: string; tone: BadgeTone }> = {
    COMPLETED: { label: 'Realizado', tone: 'neutral' },
    NEXT: { label: 'Próxima etapa', tone: 'accent' },
    UPCOMING: { label: 'Em breve', tone: 'info' },
};

type FormState = {
    name: string;
    date: string;
    stageNumber: string;
    description: string;
    location: string;
    registrationUrl: string;
    coverageUrl: string;
    mapUrl: string;
    mapEmbedUrl: string;
    imageUrl: string;
    published: boolean;
};

const EMPTY: FormState = {
    name: '', date: '', stageNumber: '', description: '', location: '', registrationUrl: '',
    coverageUrl: '', mapUrl: '', mapEmbedUrl: '', imageUrl: '', published: true,
};

type TextField = Exclude<keyof FormState, 'published'>;

/** "2027-03-07" -> "07/03/2027" sem passar por Date (evita deslocar o dia por fuso). */
function formatDate(iso: string) {
    const [y, m, d] = iso.split('-');
    return `${d}/${m}/${y}`;
}

/** Quem copia o "Incorporar um mapa" do Google cola o <iframe ...>; guardamos só o src. */
function extractEmbedSrc(value: string) {
    const match = value.match(/src\s*=\s*"([^"]+)"/i);
    return match ? match[1] : value.trim();
}

function toRequest(form: FormState): CalendarEventRequest {
    return {
        name: form.name.trim(),
        date: form.date,
        stageNumber: form.stageNumber ? Number(form.stageNumber) : null,
        description: form.description,
        location: form.location,
        registrationUrl: form.registrationUrl,
        coverageUrl: form.coverageUrl,
        mapUrl: form.mapUrl,
        mapEmbedUrl: extractEmbedSrc(form.mapEmbedUrl),
        imageUrl: form.imageUrl,
        published: form.published,
    };
}

function fromEvent(e: AdminCalendarEvent): FormState {
    return {
        name: e.name,
        date: e.date,
        stageNumber: e.stageNumber ? String(e.stageNumber) : '',
        description: e.description ?? '',
        location: e.location ?? '',
        registrationUrl: e.registrationUrl ?? '',
        coverageUrl: e.coverageUrl ?? '',
        mapUrl: e.mapUrl ?? '',
        mapEmbedUrl: e.mapEmbedUrl ?? '',
        imageUrl: e.imageUrl ?? '',
        published: e.published,
    };
}

const FieldError = ({ message }: { message?: string }) =>
    message ? <span role="alert" className="text-adm-danger">{message}</span> : null;

export function CalendarTab() {
    const confirm = useConfirm();
    const currentYear = new Date().getFullYear();
    const [year, setYear] = useState(currentYear);
    const { data, error, isLoading, mutate } = useSWR<AdminCalendarResponse>(`/admin/events?year=${year}`, fetcher);
    const { mutate: mutateAny } = useSWRConfig();
    // Uma gravação pode mover a etapa para outro ano (e mudar a lista de anos e o "próxima etapa" de todos).
    // O mutate global força a revalidação de todas as chaves em cache, sem cair no dedupe de 10s do admin.
    const refreshAll = () => mutateAny(key => typeof key === 'string' && key.startsWith('/admin/events'));

    const [modal, setModal] = useState(false);
    const [editing, setEditing] = useState<AdminCalendarEvent | null>(null);
    const [form, setForm] = useState<FormState>(EMPTY);
    const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
    const [saving, setSaving] = useState(false);

    // Anos com etapas + o atual e os dois seguintes, para poder cadastrar 2027 e além antes de existir algo.
    const years = useMemo(() => {
        const all = new Set<number>([year, currentYear, currentYear + 1, currentYear + 2, ...(data?.availableYears ?? [])]);
        return [...all].sort((a, b) => a - b);
    }, [data?.availableYears, currentYear, year]);

    const set = <K extends keyof FormState>(field: K, value: FormState[K]) => {
        setForm(f => ({ ...f, [field]: value }));
        setFieldErrors(prev => {
            const next = { ...prev };
            delete next[field];
            return next;
        });
    };

    const openNew = () => {
        setEditing(null);
        setForm(EMPTY);
        setFieldErrors({});
        setModal(true);
    };

    const openEdit = (event: AdminCalendarEvent) => {
        setEditing(event);
        setForm(fromEvent(event));
        setFieldErrors({});
        setModal(true);
    };

    const handleSave = async () => {
        const errors: Record<string, string> = {};
        if (!form.name.trim()) errors.name = 'Informe o título.';
        if (!form.date) errors.date = 'Informe a data.';
        if (Object.keys(errors).length > 0) {
            setFieldErrors(errors);
            toast.error('Título e data são obrigatórios.');
            return;
        }

        setSaving(true);
        try {
            const request = toRequest(form);
            if (editing) {
                await eventService.updateCalendarEvent(editing.id, request);
                toast.success('Etapa atualizada!');
            } else {
                await eventService.createCalendarEvent(request);
                toast.success('Etapa criada!');
            }
            setModal(false);
            // Se a data caiu em outro ano, mostra esse ano para a etapa não "sumir" da lista.
            const savedYear = Number(form.date.slice(0, 4));
            await refreshAll();
            if (savedYear !== year) setYear(savedYear);
        } catch (err) {
            const apiErrors = (err as { response?: { data?: { errors?: Record<string, string>; message?: string } } })
                .response?.data;
            if (apiErrors?.errors) {
                setFieldErrors(apiErrors.errors);
                toast.error('Revise os campos destacados.');
            } else {
                toast.error(apiErrors?.message ?? 'Erro ao salvar etapa.');
            }
        } finally {
            setSaving(false);
        }
    };

    const handleDelete = async (event: AdminCalendarEvent) => {
        const confirmed = await confirm({
            title: 'Excluir etapa',
            message: `Excluir "${event.name}"? Esta ação não pode ser desfeita.`,
            confirmLabel: 'Excluir',
        });
        if (!confirmed) return;

        try {
            await eventService.deleteCalendarEvent(event.id);
            toast.success('Etapa excluída.');
            await refreshAll();
        } catch {
            toast.error('Erro ao excluir etapa.');
        }
    };

    const events = data?.events ?? [];

    const textField = (label: string, field: TextField, props: { type?: string; placeholder?: string; hint?: string; required?: boolean } = {}) => (
        <Field label={label} hint={fieldErrors[field] ? <FieldError message={fieldErrors[field]} /> : props.hint}>
            <Input
                type={props.type ?? 'text'}
                value={form[field]}
                placeholder={props.placeholder}
                aria-invalid={fieldErrors[field] ? true : undefined}
                required={props.required}
                onChange={e => set(field, e.target.value)}
            />
        </Field>
    );

    return (
        <div className="space-y-4">
            <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
                <Field label="Ano" className="w-full sm:w-40">
                    <Select value={year} onChange={e => setYear(Number(e.target.value))}>
                        {years.map(y => <option key={y} value={y}>{y}</option>)}
                    </Select>
                </Field>
                <Button variant="primary" size="lg" onClick={openNew}>
                    <Plus className="h-4 w-4" aria-hidden="true" /> Nova etapa
                </Button>
            </div>

            <Card className="overflow-hidden">
                {error && !data ? (
                    <ErrorState title="Não foi possível carregar o calendário." onRetry={() => { void mutate(); }} />
                ) : !isLoading && events.length === 0 ? (
                    <EmptyState
                        icon={Calendar}
                        title={`Nenhuma etapa em ${year}`}
                        description='Clique em "Nova etapa" para cadastrar.'
                        action={<Button variant="primary" onClick={openNew}><Plus className="h-4 w-4" aria-hidden="true" /> Nova etapa</Button>}
                    />
                ) : (
                    <TableWrap>
                        <Table aria-label={`Etapas de ${year}`} aria-busy={isLoading}>
                            <Thead>
                                <tr>
                                    <Th>Etapa</Th>
                                    <Th className="hidden sm:table-cell">Data</Th>
                                    <Th className="hidden sm:table-cell">Local</Th>
                                    <Th>Status</Th>
                                    <Th className="text-right">Ações</Th>
                                </tr>
                            </Thead>
                            <Tbody>
                                {isLoading ? <TableSkeletonRows columns={5} rows={4} /> : events.map(event => {
                                    const badge = STATUS_BADGE[event.status];
                                    return (
                                        <tr key={event.id} className={rowClass()}>
                                            <Td className="font-medium">
                                                {event.stageNumber && <span className="mr-2 text-adm-ink-subtle">#{event.stageNumber}</span>}
                                                {event.name}
                                                <span className="mt-0.5 block text-xs font-normal text-adm-ink-muted sm:hidden">
                                                    {formatDate(event.date)} · {event.location || 'Local a definir'}
                                                </span>
                                            </Td>
                                            <Td className="hidden whitespace-nowrap sm:table-cell">{formatDate(event.date)}</Td>
                                            <Td className="hidden sm:table-cell">
                                                {event.location || <span className="text-adm-ink-subtle">Local a definir</span>}
                                            </Td>
                                            <Td>
                                                <div className="flex flex-wrap gap-1.5">
                                                    <Badge tone={badge.tone} dot>{badge.label}</Badge>
                                                    {!event.published && <Badge tone="warning">Rascunho</Badge>}
                                                </div>
                                            </Td>
                                            <Td className="px-2 sm:px-4">
                                                <div className="flex justify-end gap-1">
                                                    <IconButton label={`Editar ${event.name}`} onClick={() => openEdit(event)}>
                                                        <Edit className="h-4 w-4" aria-hidden="true" />
                                                    </IconButton>
                                                    <IconButton label={`Excluir ${event.name}`} tone="danger" onClick={() => handleDelete(event)}>
                                                        <Trash2 className="h-4 w-4" aria-hidden="true" />
                                                    </IconButton>
                                                </div>
                                            </Td>
                                        </tr>
                                    );
                                })}
                            </Tbody>
                        </Table>
                    </TableWrap>
                )}
            </Card>

            <Modal
                open={modal}
                onClose={() => setModal(false)}
                title={editing ? 'Editar etapa' : 'Nova etapa'}
                description="Só título e data são obrigatórios."
                footer={
                    <>
                        <Button className="sm:flex-1" onClick={() => setModal(false)}>Cancelar</Button>
                        <Button variant="primary" className="sm:flex-1" onClick={handleSave} loading={saving}>
                            {!saving && <Save className="h-4 w-4" aria-hidden="true" />}
                            {saving ? 'Salvando...' : 'Salvar'}
                        </Button>
                    </>
                }
            >
                <div className="space-y-4">
                    {textField('Título *', 'name', { placeholder: 'Ex: 5ª Etapa - Passa Quatro' })}
                    <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                        {textField('Data *', 'date', { type: 'date' })}
                        {textField('Nº da etapa', 'stageNumber', { type: 'number', placeholder: 'Ex: 5' })}
                    </div>
                    {textField('Local', 'location', { placeholder: 'Ex: Passa Quatro - MG', hint: 'Vazio aparece como "Local a definir" no site.' })}
                    <Field label="Descrição" hint={fieldErrors.description ? <FieldError message={fieldErrors.description} /> : undefined}>
                        <Textarea rows={3} value={form.description} className="resize-none"
                            onChange={e => set('description', e.target.value)} />
                    </Field>
                    {textField('Link de inscrição', 'registrationUrl', { type: 'url', placeholder: 'https://...', hint: 'O botão "Inscreva-se" só aparece com link.' })}
                    {textField('Link de cobertura/fotos', 'coverageUrl', { type: 'url', placeholder: 'https://...', hint: 'Habilita o botão "Cobertura" depois do evento.' })}
                    {textField('Link do mapa', 'mapUrl', { type: 'url', placeholder: 'https://maps.app.goo.gl/...' })}
                    {textField('Mapa incorporado (Google Maps)', 'mapEmbedUrl', {
                        placeholder: 'https://www.google.com/maps/embed?...',
                        hint: 'No Google Maps: Compartilhar > Incorporar um mapa. Pode colar o código inteiro.',
                    })}
                    {textField('URL da imagem', 'imageUrl', { type: 'url', placeholder: 'https://...' })}
                    <Checkbox checked={form.published} onChange={e => set('published', e.target.checked)}>
                        Publicado no site
                    </Checkbox>
                </div>
            </Modal>
        </div>
    );
}
