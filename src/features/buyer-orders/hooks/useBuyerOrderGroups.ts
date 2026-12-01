import { useMemo } from 'react';
import type { Order } from '../../../types';
import { toBuyerOrderGroupViewModels } from '../model/orderGroupViewModel';

/** Memoized Buyer-facing checkout grouping; does not mutate or own server state. */
export const useBuyerOrderGroups = (orders: Order[]) =>
  useMemo(() => toBuyerOrderGroupViewModels(orders), [orders]);
