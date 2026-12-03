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
  | { active: true; route: DeliveryRouteSummary; stops: DeliveryRouteStop[]; orders: DeliveryRouteOrder[] };

export interface AvailableDeliveryJobResponse {
  orderId: string;
  deliveryLocality: string | null;
  sellerName: string | null;
  sellerAddress: string | null;
  sellerLocality: string | null;
  checkoutGroupId: string | null;
  fulfilmentStatus: string | null;
  fulfilmentMode: 'DELIVERY' | 'STORE_PICKUP' | null;
  status: string;
  distanceKm: number | null;
  estimatedDeliveryMins: number | null;
  placedAt: string | null;
}

export interface DeliveryJobItemResponse {
  productId: string | null;
  title: string | null;
  quantity: number | null;
}

export interface DeliveryJobResponse {
  orderId: string;
  buyerName: string | null;
  buyerPhone: string | null;
  deliveryAddress: string | null;
  deliveryLocality: string | null;
  deliveryLatitude: number | null;
  deliveryLongitude: number | null;
  sellerName: string | null;
  sellerAddress: string | null;
  sellerLocality: string | null;
  checkoutGroupId: string | null;
  fulfilmentStatus: string | null;
  fulfilmentMode: 'DELIVERY' | 'STORE_PICKUP' | null;
  status: string;
  deliveryAgentId: string | null;
  distanceKm: number | null;
  estimatedDeliveryMins: number | null;
  placedAt: string | null;
  updatedAt: string | null;
  items: DeliveryJobItemResponse[];
}

export interface DeliveryAgentProfile {
  agentId: string;
  fullName?: string | null;
  phone?: string | null;
  email?: string | null;
  available?: boolean;
  availableForJobs?: boolean;
  status?: string | null;
}
