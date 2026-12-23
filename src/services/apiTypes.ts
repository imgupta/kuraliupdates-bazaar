/** Stable wire-response types shared by the domain API modules. */
export interface BackendHealthResponse {
  status: string;
  service: string;
  database: string;
  timestamp?: number;
}

export interface BackendProduct {
  productId: string;
  sellerId?: string;
  seller?: {
    sellerId: string;
    name: string;
    locality: string;
    distanceKm: number;
    rating: number;
    baseDeliveryFee?: number;
    minOrderForFreeDelivery?: number;
  };
  name?: string;
  title?: string;
  category: string;
  description?: string;
  image?: string;
  imageUrl?: string;
  price: number;
  sellerPrice?: number;
  originalPrice?: number;
  mrp?: number;
  additionalDiscountPercent?: number;
  stockQty?: number;
  stock?: number;
  unit: string;
  locality?: string;
  approved?: boolean;
  featured?: boolean;
  isFeatured?: boolean;
  tags?: string[] | string;
}

/** Daily Help administrator projections; field names and nullability mirror backend records. */
export interface AdminDailyHelpProfessionalResponse {
  professionalId: string;
  userId: string;
  fullName: string;
  phone: string;
  rating: string;
  reviewCount: number | null;
  currentLocality: string | null;
  status: string;
  verified: boolean;
  registeredAt: string | null;
  updatedAt: string | null;
}

export interface AdminDailyHelpServiceRequest {
  category: string;
  name: string;
  description?: string | null;
  pricingUnit: string;
  pricePerHour: number;
  minHours: number;
  imageUrl?: string | null;
  active: number;
}

export interface AdminDailyHelpServiceResponse extends AdminDailyHelpServiceRequest {
  id: string;
  description: string | null;
  imageUrl: string | null;
  createdAt: string | null;
  updatedAt: string | null;
}

export interface AdminDailyHelpConfigurationResponse {
  turnaroundBufferMinutes: number;
}

export interface AdminReturnPolicyResponse {
  category: string;
  returnable: boolean;
  returnWindowDays: number;
}

export interface SellerServiceAreaResponse {
  centerLatitude: number;
  centerLongitude: number;
  radiusKm: number;
  enabled: boolean;
  version: number;
  updatedAt: string | null;
}
