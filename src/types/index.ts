export type UserRole = 'buyer' | 'seller' | 'delivery' | 'professional' | 'admin';

export type SellerStatus = 'pending' | 'approved' | 'rejected';

export interface Seller {
  id: string;
  name: string;
  ownerName: string;
  email: string;
  phone: string;
  avatarUrl: string;
  category: string;
  address: string;
  locality: string; // e.g. "Main Bazaar, Kurali", "Morinda Road", "Railway Station Road"
  distanceKm: number; // distance from central Kurali Clock Tower / Main Chowk
  rating: number;
  reviewCount: number;
  status: SellerStatus;
  registeredAt: string;
  approvedAt?: string;
  bannerUrl: string;
  description: string;
  gstNumber?: string;
  fssaiNumber?: string;
  minOrderForFreeDelivery: number; // e.g. 499
  baseDeliveryFee: number; // e.g. 35
  billDiscounts: BillDiscountRule[];
}

export interface BillDiscountRule {
  id: string;
  minBillAmount: number;
  discountPercentage?: number;
  flatDiscount?: number;
  description: string;
}

export interface Coupon {
  id?: string;
  code: string;
  sellerId?: string; // 'all' for platform-wide or specific sellerId
  sellerName?: string;
  discountType?: 'percentage' | 'flat';
  discountValue?: number;
  discountPercentage?: number;
  flatDiscount?: number;
  minOrderValue: number;
  maxDiscount?: number;
  expiryDate?: string;
  description: string;
}

export interface Product {
  id: string;
  sellerId: string;
  sellerName: string;
  sellerLocality: string;
  sellerDistanceKm: number;
  sellerRating: number;
  baseDeliveryFee?: number;
  minOrderForFreeDelivery?: number;
  rating?: number;
  reviewCount?: number;
  isAvailable?: boolean;
  title: string;
  category: string;
  description: string;
  image: string;
  mrp: number; // Maximum Retail Price
  sellerPrice: number; // Base selling price
  additionalDiscountPercent: number; // Extra shop discount %
  stock: number;
  unit: string; // e.g. "1 kg", "500 ml", "1 Pack", "Piece"
  tags: string[];
  isFeatured?: boolean;
}

export interface CartItem {
  product: Product;
  quantity: number;
  negotiatedPrice?: number; // if acquired through bargaining
  acceptedOfferId?: string; // server-verified accepted offer; never trust negotiatedPrice alone
  bargainId?: string;
  bargainStatus?: 'PENDING_SELLER' | 'PENDING_BUYER' | 'ACCEPTED' | 'REJECTED' | 'EXPIRED' | 'CLOSED_PURCHASED';
  bargainOfferPrice?: number;
}

export interface DeliveryAgent {
  id: string;
  name: string;
  phone: string;
  email: string;
  avatarUrl: string;
  vehicleType: 'Bike' | 'Scooter' | 'Electric Bike' | 'Auto / Van';
  vehicleNumber: string;
  licenseNumber: string;
  status: 'active' | 'pending' | 'offline' | 'rejected';
  rating: number;
  totalTrips: number;
  todayEarnings: number;
  totalEarnings: number;
  currentLocality: string;
  registeredAt: string;
}

export type OrderStatus =
  | 'placed'
  | 'accepted_by_seller'
  | 'ready_for_pickup'
  | 'assigned_to_delivery'
  | 'picked_up'
  | 'out_for_delivery'
  | 'delivered'
  | 'cancelled';

export interface Order {
  id: string;
  buyerName: string;
  buyerPhone: string;
  buyerEmail: string;
  deliveryAddress: string;
  deliveryLocality: string;
  deliveryLatitude?: number;
  deliveryLongitude?: number;
  deliveryPlaceId?: string;
  items: CartItem[];
  checkoutGroupId?: string;
  trackingOrderId?: string;
  checkoutGroupOrderIds?: string[];
  checkoutGroupOrders?: Order[];
  sellerAddress?: string;
  fulfilmentMode?: 'DELIVERY' | 'STORE_PICKUP';
  sellerId: string;
  sellerName: string;
  sellerLocality: string;
  sellerIds?: string[];
  sellerNames?: string[];
  subtotal: number;
  itemSubtotal?: number;
  billDiscountAmount: number;
  billDiscount?: number;
  couponDiscountAmount: number;
  couponDiscount?: number;
  couponCode?: string;
  deliveryFee: number;
  isFreeDelivery: boolean;
  totalAmount: number;
  paymentMethod: 'UPI' | 'Card' | 'COD' | 'NetBanking' | 'StorePay';
  paymentStatus: 'paid' | 'pending_cod' | 'pending_upi' | 'payment_expired' | 'cancelled' | 'pending';
  status: OrderStatus;
  placedAt: string;
  deliveryAgentId?: string;
  combinedDeliveryBatchId?: string;
  deliveryAgentName?: string;
  deliveryAgentPhone?: string;
  deliveryAgentVehicle?: string;
  deliveryOtp: string;
  distanceKm: number;
  estimatedDeliveryMins?: number;
  estimatedDeliveryTime?: string;
  customerNotes?: string;
  statusUpdates: {
    status: OrderStatus;
    timestamp: string;
    note: string;
  }[];
}

export interface BargainOffer {
  id: string;
  productId: string;
  productTitle: string;
  productImage: string;
  originalPrice: number;
  offeredPrice: number;
  senderRole: 'buyer' | 'seller';
  quantity: number;
  status: 'pending' | 'accepted' | 'rejected' | 'countered';
}

export interface ChatMessage {
  id: string;
  chatId: string;
  senderRole: 'buyer' | 'seller';
  senderName: string;
  text: string;
  timestamp: string;
  offer?: BargainOffer;
}

export interface NegotiationChat {
  id: string;
  productId: string;
  productTitle: string;
  productImage: string;
  sellerId: string;
  sellerName: string;
  buyerName: string;
  buyerEmail: string;
  messages: ChatMessage[];
  lastUpdated: string;
  originalPrice?: number;
  currentAgreedPrice?: number;
  currentAgreedOfferId?: string;
  bargainStatus?: 'PENDING_SELLER' | 'PENDING_BUYER' | 'ACCEPTED' | 'REJECTED' | 'EXPIRED' | 'CLOSED_PURCHASED';
  expiresAt?: string;
}

export type DailyHelpBookingStatus =
  | 'SEARCHING'
  | 'CONFIRMED'
  | 'PROFESSIONAL_ASSIGNED'
  | 'ARRIVING'
  | 'READY_TO_START'
  | 'IN_PROGRESS'
  | 'COMPLETED'
  | 'CANCELLED'
  | 'CANCELLED_BY_BUYER';

export interface DailyHelpService {
  id: string;
  category: string;
  name: string;
  description: string;
  pricingUnit: 'HOUR';
  pricePerHour: number;
  minHours: number;
  imageUrl?: string;
  active: boolean;
}

export interface DailyHelpBooking {
  id: string;
  serviceId: string;
  serviceName: string;
  buyerName: string;
  buyerPhone: string;
  address: string;
  locality: string;
  scheduledStart: string;
  requestedHours: number;
  hourlyRate: number;
  estimatedTotal: number;
  status: DailyHelpBookingStatus;
  professionalId?: string;
  professionalName?: string;
  professionalPhone?: string;
  startOtp?: string;
  otpVerifiedAt?: string;
  serviceStartedAt?: string;
  serviceCompletedAt?: string;
  completionOtp?: string;
  completionOverrideReason?: string;
  completionOverrideAt?: string;
}


export interface DailyHelpProfessional {
  professionalId: string;
  fullName: string;
  phone: string;
  rating: string;
  reviewCount: number;
  currentLocality: string;
  status: 'AVAILABLE' | 'OFFLINE';
  verified: boolean;
}

export interface DailyHelpProfessionalEarnings {
  today: number;
  lifetime: number;
  completedBookings: number;
}

export interface DailyHelpSlot {
  slotId: string;
  professionalId: string;
  professionalName: string;
  locality?: string;
  slotDate: string;
  startTime: string;
  endTime: string;
  status: 'AVAILABLE' | 'BOOKED' | 'CANCELLED';
  bookingId?: string;
  rating: string;
}
