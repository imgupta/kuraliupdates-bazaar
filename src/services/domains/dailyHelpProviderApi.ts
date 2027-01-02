import type { DailyHelpBooking, DailyHelpProfessional, DailyHelpProfessionalEarnings, DailyHelpSlot } from '../../types';
import type { DailyHelpProfessionalRegistrationRequest, DailyHelpProfessionalSlotRequest } from '../apiTypes';
import { API_BASE_URL } from '../http/apiConfig';

export type AvailableHelpJob = Pick<DailyHelpBooking,
  'id' | 'serviceId' | 'serviceName' | 'locality' | 'scheduledStart' | 'requestedHours' | 'estimatedTotal' | 'status'>;

export class ProviderReadError extends Error {
  constructor(readonly status: number) {
    super(`Provider dashboard request failed (HTTP ${status})`);
  }
}

const readDashboard = async (professionalId: string, path: 'jobs' | 'jobs/available' | 'earnings') => {
  const res = await fetch(`${API_BASE_URL}/daily-help/professionals/${encodeURIComponent(professionalId)}/${path}`, {
    headers: { Accept: 'application/json' },
  });
  if (!res.ok) throw new ProviderReadError(res.status);
  return res.json();
};

const readJobs = async (professionalId: string, path: 'jobs' | 'jobs/available'): Promise<DailyHelpBooking[]> => {
  const rows = await readDashboard(professionalId, path);
  if (!Array.isArray(rows) || rows.some(row =>
    typeof row?.id !== 'string' || !row.id.trim() ||
    typeof row.status !== 'string' || !row.status.trim() ||
    (path === 'jobs' ? row.professionalId !== professionalId
      : row.status !== 'SEARCHING' || row.professionalId != null)
  )) throw new Error('Invalid provider job list');
  return rows;
};

export const dailyHelpProviderApi = {
  async getDailyHelpProfessionalSlots(professionalId: string, date: string): Promise<DailyHelpSlot[]> {
    const res = await fetch(`${API_BASE_URL}/daily-help/professionals/${encodeURIComponent(professionalId)}/slots?date=${encodeURIComponent(date)}`, {
      headers: { Accept: 'application/json' },
    });
    if (!res.ok) throw new Error(`Availability request failed (HTTP ${res.status})`);
    const slots = await res.json();
    const time = /^(?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d(?:\.\d+)?)?$/;
    if (!Array.isArray(slots) || slots.some(row =>
      row?.professionalId !== professionalId || row.slotDate !== date ||
      typeof row.slotId !== 'string' || !row.slotId.trim() ||
      typeof row.startTime !== 'string' || !time.test(row.startTime) ||
      typeof row.endTime !== 'string' || !time.test(row.endTime) ||
      !['AVAILABLE', 'BOOKED', 'CANCELLED'].includes(row.status)
    )) throw new Error('Invalid availability response');
    return slots;
  },

  async createDailyHelpProfessionalSlot(professionalId: string, slotDate: string, startTime: string, endTime: string): Promise<DailyHelpSlot | null> {
      try {
        const token = '';
        const res = await fetch(`${API_BASE_URL}/daily-help/professionals/${encodeURIComponent(professionalId)}/slots`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', Accept: 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
          body: JSON.stringify({ slotDate, startTime, endTime } satisfies DailyHelpProfessionalSlotRequest),
        });
        const data = await res.json().catch(() => null);
        if (!res.ok) throw new Error(data?.message || data?.error || `HTTP ${res.status}`);
        return data;
      } catch (err: unknown) {
        console.warn('Backend createDailyHelpProfessionalSlot failed:', err);
        throw new Error(err instanceof Error ? err.message : 'Unable to add availability slot');
      }
    },

  async cancelDailyHelpProfessionalSlot(professionalId: string, slotId: string): Promise<DailyHelpSlot | null> {
      try {
        const token = '';
        const res = await fetch(`${API_BASE_URL}/daily-help/professionals/${encodeURIComponent(professionalId)}/slots/${encodeURIComponent(slotId)}`, {
          method: 'DELETE',
          headers: { Accept: 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
        });
        const data = await res.json().catch(() => null);
        if (!res.ok) throw new Error(data?.message || data?.error || `HTTP ${res.status}`);
        return data;
      } catch (err: unknown) {
        console.warn('Backend cancelDailyHelpProfessionalSlot failed:', err);
        throw new Error(err instanceof Error ? err.message : 'Unable to remove availability slot');
      }
    },

  async registerDailyHelpProfessional(payload: DailyHelpProfessionalRegistrationRequest): Promise<DailyHelpProfessional | null> {
      const token = '';

      const res = await fetch(`${API_BASE_URL}/daily-help/professionals/register`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Accept: 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify(payload),
      });
      const data = await res.json().catch(() => null);
      if (!res.ok) throw new Error(data?.message || data?.error || `Unable to create Daily Help profile (HTTP ${res.status}).`);
      return data;
    },

  async getDailyHelpProfessionalByPhone(phone: string): Promise<DailyHelpProfessional | null> {
    const res = await fetch(`${API_BASE_URL}/daily-help/professionals/by-phone/${encodeURIComponent(phone)}`, {
      headers: { Accept: 'application/json' }, cache: 'no-store',
    });
    const data = await res.json();
    // Only the authenticated service's missing-profile response permits registration.
    if (res.status === 404 && data?.code === 'NOT_FOUND'
      && data.message === 'Daily Help professional profile not found') return null;
    if (!res.ok || typeof data?.professionalId !== 'string' || !data.professionalId.trim()
      || typeof data.verified !== 'boolean') {
      throw new Error('Unable to verify professional profile.');
    }
    return data;
  },

  async updateDailyHelpProfessionalAvailability(
      professionalId: string,
      status: 'AVAILABLE' | 'OFFLINE',
      locality?: string
    ): Promise<DailyHelpProfessional | null> {
      try {
        const token = '';
        const res = await fetch(`${API_BASE_URL}/daily-help/professionals/${encodeURIComponent(professionalId)}/availability`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', Accept: 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
          body: JSON.stringify({ status, locality }),
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
      } catch (err) {
        console.warn('Backend updateDailyHelpProfessionalAvailability failed:', err);
        return null;
      }
    },

  async getDailyHelpProfessionalAvailableJobs(professionalId: string): Promise<AvailableHelpJob[]> {
    const rows = await readJobs(professionalId, 'jobs/available');
    // Discard extra fields from older servers before storing previews in the dashboard.
    return rows.map(({ id, serviceId, serviceName, locality, scheduledStart, requestedHours, estimatedTotal, status }) =>
      ({ id, serviceId, serviceName, locality, scheduledStart, requestedHours, estimatedTotal, status }));
  },

  async acceptDailyHelpJob(professionalId: string, bookingId: string): Promise<DailyHelpBooking | null> {
      try {
        const token = '';
        const res = await fetch(`${API_BASE_URL}/daily-help/professionals/${encodeURIComponent(professionalId)}/jobs/${encodeURIComponent(bookingId)}/accept`, {
          method: 'POST',
          headers: { Accept: 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
      } catch (err) {
        console.warn('Backend acceptDailyHelpJob failed:', err);
        return null;
      }
    },

  async getDailyHelpProfessionalJobs(professionalId: string): Promise<DailyHelpBooking[]> {
    return readJobs(professionalId, 'jobs');
  },

  async getDailyHelpProfessionalEarnings(professionalId: string): Promise<DailyHelpProfessionalEarnings> {
    const data = await readDashboard(professionalId, 'earnings');
    if (!Number.isFinite(data?.today) || !Number.isFinite(data?.lifetime) ||
        !Number.isSafeInteger(data?.completedBookings) || data.completedBookings < 0) {
      throw new Error('Invalid provider earnings');
    }
    return data;
  },

  async updateDailyHelpBookingStatus(bookingId: string, professionalId: string, status: 'ARRIVING' | 'READY_TO_START'): Promise<DailyHelpBooking | null> {
      try {
        const token = '';
        const res = await fetch(`${API_BASE_URL}/daily-help/bookings/${encodeURIComponent(bookingId)}/status`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', Accept: 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
          body: JSON.stringify({ professionalId, status }),
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
      } catch (err) {
        console.warn('Backend updateDailyHelpBookingStatus failed:', err);
        return null;
      }
    },

  async startDailyHelpBooking(bookingId: string, professionalId: string, otp: string): Promise<DailyHelpBooking | null> {
      try {
        const token = '';
        const res = await fetch(`${API_BASE_URL}/daily-help/bookings/${encodeURIComponent(bookingId)}/start`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', Accept: 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
          body: JSON.stringify({ professionalId, otp }),
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
      } catch (err) {
        console.warn('Backend startDailyHelpBooking failed:', err);
        return null;
      }
    },

  async completeDailyHelpBooking(bookingId: string, professionalId: string, payload: { otp?: string; overrideReason?: string }): Promise<DailyHelpBooking | null> {
      try {
        const token = '';
        const res = await fetch(`${API_BASE_URL}/daily-help/bookings/${encodeURIComponent(bookingId)}/complete`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', Accept: 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
          body: JSON.stringify({ professionalId, ...payload }),
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
      } catch (err) {
        console.warn('Backend completeDailyHelpBooking failed:', err);
        return null;
      }
    }
};
