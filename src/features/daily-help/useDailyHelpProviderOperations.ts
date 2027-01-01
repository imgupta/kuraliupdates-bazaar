import { useEffect, useMemo, useRef, useState } from 'react';
import { useApp } from '../../context/AppContext';
import { dailyHelpProviderApi, ProviderReadError, type AvailableHelpJob } from '../../services/domains/dailyHelpProviderApi';
import type { DailyHelpBooking, DailyHelpProfessional, DailyHelpProfessionalEarnings, DailyHelpSlot } from '../../types';

const indiaDateString = (date = new Date()) => new Intl.DateTimeFormat('en-CA', {
  timeZone: 'Asia/Kolkata', year: 'numeric', month: '2-digit', day: '2-digit',
}).format(date);

const ACTIVE_STATUSES = ['PROFESSIONAL_ASSIGNED', 'ARRIVING', 'READY_TO_START', 'IN_PROGRESS'];

export const useDailyHelpProviderOperations = () => {
  const { user, showToast } = useApp();
  const [professional, setProfessional] = useState<DailyHelpProfessional | null>(null);
  const [earnings, setEarnings] = useState<DailyHelpProfessionalEarnings | null>(null);
  const [availableJobs, setAvailableJobs] = useState<AvailableHelpJob[] | null>(null);
  const [jobs, setJobs] = useState<DailyHelpBooking[] | null>(null);
  const [readWarning, setReadWarning] = useState('');
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [otpInputs, setOtpInputs] = useState<Record<string, string>>({});
  const [completionOtpInputs, setCompletionOtpInputs] = useState<Record<string, string>>({});
  const [overrideReasons, setOverrideReasons] = useState<Record<string, string>>({});
  const [now, setNow] = useState(Date.now());
  const [slotDate, selectDate] = useState(indiaDateString());
  const [slotStart, setSlotStart] = useState('09:00');
  const [slotEnd, setSlotEnd] = useState('11:00');
  const providerId = professional?.professionalId;
  const [revision, setRevision] = useState(0);
  const [slotResult, setSlotResult] = useState<{ key: string; rows: DailyHelpSlot[] | null }>();
  const slotKey = JSON.stringify([providerId, slotDate, revision]);
  const mySlots = slotResult?.key === slotKey ? slotResult.rows : undefined;
  const retrySlots = () => setRevision(value => value + 1);
  const setSlotDate = (date: string) => { selectDate(date); retrySlots(); };
  const writing = useRef(false);
  const [slotBusy, setSlotBusy] = useState(false);
  const [registrationName, setRegistrationName] = useState(user.name || '');
  const [registrationWardNumber, setRegistrationWardNumber] = useState('');
  const [registering, setRegistering] = useState(false);

  const [profileError, setProfileError] = useState(false);
  // Keep terminal confirmations across lagging history reads within this session.
  const confirmed = useRef(new Set<string>());
  const inFlight = useRef(new Set<string>());
  const [completing, setCompleting] = useState(new Set<string>());
  const generation = useRef(0);
  const pending = useRef(false);
  const load = async (silent = false) => {
    const request = ++generation.current;
    pending.current = true;
    if (!silent) setLoading(true);
    try {
      if (!user.phone) throw new Error('Missing signed-in phone');
      const profile = await dailyHelpProviderApi.getDailyHelpProfessionalByPhone(user.phone);
      if (request !== generation.current) return;
      if (!profile) {
        setProfessional(null);
        setProfileError(false);
        return;
      }
      const [nextJobs, history, money] = await Promise.allSettled([
        dailyHelpProviderApi.getDailyHelpProfessionalAvailableJobs(profile.professionalId),
        dailyHelpProviderApi.getDailyHelpProfessionalJobs(profile.professionalId),
        dailyHelpProviderApi.getDailyHelpProfessionalEarnings(profile.professionalId),
      ]);
      if (request !== generation.current) return;
      setProfessional(profile);
      setAvailableJobs(nextJobs.status === 'fulfilled' ? nextJobs.value : null);
      setJobs(history.status === 'fulfilled' ? history.value.map(job => {
        const key = JSON.stringify([profile.professionalId, job.id]);
        if (job.status === 'COMPLETED') confirmed.current.add(key);
        return job.status === 'IN_PROGRESS' && confirmed.current.has(key)
          ? { ...job, status: 'COMPLETED' as const } : job;
      }) : null);
      setEarnings(money.status === 'fulfilled' ? money.value : null);
      const failures = [nextJobs, history, money].flatMap(result =>
        result.status === 'rejected' ? [result.reason instanceof ProviderReadError ? result.reason.status : 0] : []);
      setReadWarning(failures.includes(401) ? 'Sign in again to refresh your workspace.'
        : failures.includes(403) ? 'Access denied for part of your workspace. Check your active role.'
        : failures.length ? 'Some information is unavailable. Check your connection and retry.' : '');
      setProfileError(false);
    } catch {
      if (request === generation.current) setProfileError(true);
    } finally {
      if (request === generation.current) {
        pending.current = false;
        setLoading(false);
      }
    }
  };

  useEffect(() => {
    void load();
    setCompleting(new Set());
    return () => {
      generation.current++;
      confirmed.current.clear();
      inFlight.current = new Set();
    };
  }, [user.phone]);

  useEffect(() => {
    if (!providerId || !slotDate) return;
    let cancelled = false;
    dailyHelpProviderApi.getDailyHelpProfessionalSlots(providerId, slotDate).then(
      rows => { if (!cancelled) setSlotResult({ key: slotKey, rows }); },
      () => { if (!cancelled) setSlotResult({ key: slotKey, rows: null }); },
    );
    return () => { cancelled = true; };
  }, [providerId, slotDate, slotKey]);

  useEffect(() => {
    if (!professional?.professionalId) return;
    const interval = window.setInterval(() => { if (!pending.current) void load(true); }, 10000);
    return () => window.clearInterval(interval);
  }, [professional?.professionalId, user.phone]);

  useEffect(() => {
    const hasRunningTimer = () => jobs?.some(j =>
      j.status === 'IN_PROGRESS' && j.serviceStartedAt &&
      Date.now() < new Date(j.serviceStartedAt).getTime() + Math.max(0, Number(j.requestedHours || 0)) * 3600000
    );
    if (!hasRunningTimer()) return;
    const interval = window.setInterval(() => {
      setNow(Date.now());
      if (!hasRunningTimer()) window.clearInterval(interval);
    }, 1000);
    return () => window.clearInterval(interval);
  }, [jobs]);

  const activeJobs = useMemo(
    () => (jobs ?? []).filter(j => ACTIVE_STATUSES.includes(j.status)),
    [jobs]
  );

  const register = async () => {
    const name = registrationName.trim();
    const locality = user.locality?.trim() || 'Kurali';
    const wardNumber = registrationWardNumber.trim();
    const phone = user.phone?.trim() || '';
    if (!name || !phone || !wardNumber) {
      showToast('Enter your full name and ward number. Your signed-in mobile number is required.', 'error');
      return;
    }
    setRegistering(true);
    try {
      const created = await dailyHelpProviderApi.registerDailyHelpProfessional({ name, phone, locality, wardNumber });
      if (!created) {
        showToast('Profile was not created. Check your signed-in mobile number and try again.', 'error');
        return;
      }
      setProfessional(created);
      showToast('Professional profile created successfully.', 'success');
      await load(true);
    } catch (error: any) {
      showToast(error?.message || 'Unable to create Daily Help professional profile.', 'error');
    } finally {
      setRegistering(false);
    }
  };

  const toggleAvailability = async () => {
    if (!professional) return;
    setRefreshing(true);
    const next = professional.status === 'AVAILABLE' ? 'OFFLINE' : 'AVAILABLE';
    const updated = await dailyHelpProviderApi.updateDailyHelpProfessionalAvailability(
      professional.professionalId,
      next,
      professional.currentLocality
    );
    setRefreshing(false);
    if (!updated) {
      showToast('Unable to update availability.', 'error');
      return;
    }
    setProfessional(updated);
    showToast(next === 'AVAILABLE' ? 'You are now available for Daily Help jobs.' : 'You are now offline.', 'success');
    await load(true);
  };

  const accept = async (bookingId: string) => {
    if (!professional) return;
    const result = await dailyHelpProviderApi.acceptDailyHelpJob(professional.professionalId, bookingId);
    if (!result) {
      showToast('This job is no longer available.', 'error');
      await load(true);
      return;
    }
    showToast('Job accepted. Customer details are now available.', 'success');
    await load(true);
  };

  const setStatus = async (booking: DailyHelpBooking, status: 'ARRIVING' | 'READY_TO_START') => {
    if (!professional) return;
    const result = await dailyHelpProviderApi.updateDailyHelpBookingStatus(booking.id, professional.professionalId, status);
    if (!result) {
      showToast('Unable to update job status.', 'error');
      return;
    }
    showToast(status === 'ARRIVING' ? 'Customer notified that you are on the way.' : 'Arrival marked. Ask the customer for the OTP.', 'success');
    await load(true);
  };

  const start = async (booking: DailyHelpBooking) => {
    if (!professional) return;
    const otp = (otpInputs[booking.id] || '').replace(/\D/g, '');
    if (otp.length !== 4) {
      showToast('Enter the 4-digit customer OTP.', 'error');
      return;
    }
    const result = await dailyHelpProviderApi.startDailyHelpBooking(booking.id, professional.professionalId, otp);
    if (!result) {
      showToast('OTP verification failed or the booking is not ready.', 'error');
      return;
    }
    setOtpInputs(prev => ({ ...prev, [booking.id]: '' }));
    showToast('OTP verified. Service timer has started.', 'success');
    await load(true);
  };

  const complete = async (booking: DailyHelpBooking, useOverride = false) => {
    const requests = inFlight.current;
    const key = JSON.stringify([providerId, booking.id]);
    if (!providerId || booking.professionalId !== providerId || booking.status !== 'IN_PROGRESS' ||
        requests.has(booking.id) || confirmed.current.has(key)) return;
    const otp = (completionOtpInputs[booking.id] || '').replace(/\D/g, '');
    const overrideReason = (overrideReasons[booking.id] || '').trim();
    if (!useOverride && otp.length !== 4) {
      showToast('Enter the 4-digit customer completion OTP.', 'error');
      return;
    }
    if (useOverride && overrideReason.length < 10) {
      showToast('Enter at least 10 characters explaining why the customer OTP is unavailable.', 'error');
      return;
    }
    requests.add(booking.id);
    setCompleting(new Set(requests));
    try {
      const result = await dailyHelpProviderApi.completeDailyHelpBooking(
        booking.id, providerId, useOverride ? { overrideReason } : { otp }
      );
      if (requests !== inFlight.current) return;
      if (result?.id === booking.id && result.professionalId === providerId && result.status === 'COMPLETED') {
        confirmed.current.add(key);
        setJobs(rows => rows?.map(row => row.id === booking.id && row.professionalId === providerId
          ? { ...row, status: 'COMPLETED' as const } : row) ?? null);
        setCompletionOtpInputs(prev => ({ ...prev, [booking.id]: '' }));
        setOverrideReasons(prev => ({ ...prev, [booking.id]: '' }));
        showToast(useOverride ? 'Service completed with audited OTP override.' : 'Customer OTP verified. Service completed.', 'success');
      } else {
        showToast('Completion not confirmed. Check the booking status before retrying.', 'error');
      }
      await load(true);
    } finally {
      requests.delete(booking.id);
      if (requests === inFlight.current) setCompleting(new Set(requests));
    }
  };

  const openNavigation = (address: string) => {
    window.open(`https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(address)}`, '_blank', 'noopener,noreferrer');
  };

  const changeSlot = async (slotId?: string) => {
    if (!providerId || !mySlots || writing.current) return;
    if (slotId && !mySlots.some(row => row.slotId === slotId && row.status === 'AVAILABLE')) return;
    if (!slotId && slotEnd <= slotStart) {
      showToast('End time must be later than start time.', 'error');
      return;
    }
    writing.current = true;
    setSlotBusy(true);
    try {
      const result = slotId
        ? await dailyHelpProviderApi.cancelDailyHelpProfessionalSlot(providerId, slotId)
        : await dailyHelpProviderApi.createDailyHelpProfessionalSlot(providerId, slotDate, slotStart, slotEnd);
      if (!result?.slotId || result.professionalId !== providerId || result.slotDate !== slotDate ||
          (slotId ? result.slotId !== slotId || result.status !== 'CANCELLED' : result.status !== 'AVAILABLE')) {
        throw new Error('Availability change unconfirmed. Check the refreshed date before retrying.');
      }
      showToast(slotId ? 'Availability slot removed.' : 'Availability window added. Buyers can book available time within it.', 'success');
    } catch (error: unknown) {
      showToast(error instanceof Error ? error.message : 'Unable to confirm availability.', 'error');
    } finally {
      retrySlots();
      writing.current = false;
      setSlotBusy(false);
    }
  };
  const createSlot = () => changeSlot();
  const cancelSlot = (slotId: string) => changeSlot(slotId);

  return {
    professional, earnings, availableJobs, jobs, readWarning, loading, profileError, refreshing, setRefreshing, otpInputs, setOtpInputs, completionOtpInputs, setCompletionOtpInputs, overrideReasons, setOverrideReasons, now,
    slotDate, setSlotDate, slotStart, setSlotStart, slotEnd, setSlotEnd, mySlots, slotBusy, retrySlots,
    registrationName, setRegistrationName,
    registrationWardNumber, setRegistrationWardNumber, registering, activeJobs,
    register, toggleAvailability, accept, setStatus, start, complete, completing, openNavigation, createSlot, cancelSlot, load,
  };
};
