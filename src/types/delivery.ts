export type DeliveryRouteStopType = 'SELLER_PICKUP' | 'BUYER_DROPOFF';
export type DeliveryRouteStopStatus = 'PENDING' | 'COMPLETED';

export interface DeliveryRouteStop {
  stopId: string;
  sequence: number;
  type: DeliveryRouteStopType;
  orderId: string;
  buyerOrderKey: string;
  label: string | null;
  address: string | null;
  locality: string | null;
  latitude: number | null;
  longitude: number | null;
  status: DeliveryRouteStopStatus;
  completedAt: string | null;
}

export interface DeliveryRouteOrder {
  orderId: string;
  buyerOrderKey: string;
  status: string;
  checkoutGroupId: string | null;
  estimatedDeliveryMins: number | null;
  placedAt: string | null;
}

export interface DeliveryRouteSummary {
  routeId: string;
  status: 'OPEN' | 'IN_PROGRESS';
  totalDistanceKm: number | null;
  revision: number;
  createdAt: string | null;
  startedAt: string | null;
}

export type DeliveryRouteResponse =
  | { active: false; stops: []; orders: [] }
  | {
      active: true;
      route: DeliveryRouteSummary;
      stops: DeliveryRouteStop[];
      orders: DeliveryRouteOrder[];
    };
