import api from '../lib/axios';

export interface EventData {
    id: string;
    name: string;
    description: string;
    date: string;
    location: string;
    mapUrl?: string;
    imageUrl?: string;
    registrationUrl?: string;
    active: boolean;
}

export interface EventRequest {
    name: string;
    description?: string;
    date: string;
    location?: string;
    mapUrl?: string;
    imageUrl?: string;
    registrationUrl?: string;
    active?: boolean;
}

export type EventStatus = 'COMPLETED' | 'NEXT' | 'UPCOMING';

/** Etapa do calendário como o site público a recebe. O status vem calculado do backend. */
export interface CalendarEvent {
    id: string;
    name: string;
    stageNumber: number | null;
    date: string; // YYYY-MM-DD
    description: string | null;
    location: string | null;
    mapUrl: string | null;
    mapEmbedUrl: string | null;
    imageUrl: string | null;
    registrationUrl: string | null;
    coverageUrl: string | null;
    status: EventStatus;
}

export interface CalendarResponse {
    year: number;
    availableYears: number[];
    events: CalendarEvent[];
}

export interface AdminCalendarEvent extends CalendarEvent {
    published: boolean;
}

export interface AdminCalendarResponse {
    availableYears: number[];
    events: AdminCalendarEvent[];
}

export interface CalendarEventRequest {
    name: string;
    date: string;
    stageNumber?: number | null;
    description?: string;
    location?: string;
    mapUrl?: string;
    mapEmbedUrl?: string;
    imageUrl?: string;
    registrationUrl?: string;
    coverageUrl?: string;
    published: boolean;
}

export const eventService = {
    getCalendar: async (year?: number): Promise<CalendarResponse> => {
        const res = await api.get('/events/calendar', { params: year ? { year } : undefined });
        return res.data;
    },

    /** Próxima etapa publicada; o backend responde 204 (sem corpo) quando não há nenhuma. */
    getNext: async (): Promise<CalendarEvent | null> => {
        const res = await api.get('/events/next');
        return res.status === 204 || !res.data ? null : res.data;
    },

    createCalendarEvent: async (data: CalendarEventRequest): Promise<AdminCalendarEvent> => {
        const res = await api.post('/admin/events', data);
        return res.data;
    },

    updateCalendarEvent: async (id: string, data: CalendarEventRequest): Promise<AdminCalendarEvent> => {
        const res = await api.put(`/admin/events/${id}`, data);
        return res.data;
    },

    deleteCalendarEvent: async (id: string): Promise<void> => {
        await api.delete(`/admin/events/${id}`);
    },

    getActive: async (): Promise<EventData[]> => {
        const res = await api.get('/events');
        return res.data;
    },

    getAll: async (): Promise<EventData[]> => {
        const res = await api.get('/events/all');
        return res.data;
    },

    getById: async (id: string): Promise<EventData> => {
        const res = await api.get(`/events/${id}`);
        return res.data;
    },

    create: async (data: EventRequest): Promise<EventData> => {
        const res = await api.post('/events', data);
        return res.data;
    },

    update: async (id: string, data: EventRequest): Promise<EventData> => {
        const res = await api.put(`/events/${id}`, data);
        return res.data;
    },

    delete: async (id: string): Promise<void> => {
        await api.delete(`/events/${id}`);
    },
};
