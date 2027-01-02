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

/** Explicit admin directory and analytics projections from backend admin DTO records. */
export interface AdminBuyerResponse {
  userId: string;
  name: string | null;
  email: string | null;
  phone: string | null;
  locality: string | null;
  address: string | null;
  formattedAddress: string | null;
  isVerified: number | null;
  createdAt: string | null;
  lastLogin: string | null;
}

export interface AdminSellerResponse {
  sellerId: string;
  userId: string;
  storeName: string | null;
  ownerName: string | null;
  email: string | null;
  phone: string | null;
  avatarUrl: string | null;
  category: string | null;
  address: string | null;
  locality: string | null;
  distanceKm: number | null;
  latitude: number | null;
  longitude: number | null;
  locationVerified: boolean | null;
  rating: number | null;
  reviewCount: number | null;
  status: string | null;
  storeOpen: boolean | null;
  gstNumber: string | null;
  fssaiNumber: string | null;
  minOrderForFreeDelivery: number | null;
  baseDeliveryFee: number | null;
  description: string | null;
  registeredAt: string | null;
  approvedAt: string | null;
  businessType: string | null;
  registeredBusinessName: string | null;
  shopNumber: string | null;
  wardNumber: string | null;
  streetLocality: string | null;
  pinCode: string | null;
  landmark: string | null;
  gstVerificationStatus: string | null;
  fssaiVerificationStatus: string | null;
  fssaiLicenseType: string | null;
  fssaiExpiryDate: string | null;
  openingTime: string | null;
  closingTime: string | null;
  weeklyClosedDay: string | null;
  preparationMinutes: number | null;
  agreementVersion: string | null;
  agreementAcceptedAt: string | null;
}

export interface AdminDeliveryAgentResponse {
  agentId: string;
  userId: string;
  fullName: string | null;
  phone: string | null;
  email: string | null;
  avatarUrl: string | null;
  vehicleType: string | null;
  vehicleNumber: string | null;
  licenseNumber: string | null;
  status: string | null;
  availableForJobs: boolean | null;
  rating: number | null;
  totalTrips: number | null;
  todayEarnings: number | null;
  totalEarnings: number | null;
  currentLocality: string | null;
  wardNumber: string | null;
  currentLatitude: number | null;
  currentLongitude: number | null;
  locationUpdatedAt: string | null;
  registeredAt: string | null;
}

export interface AdminAnalyticsResponse {
  totalStores: number;
  approvedStores: number;
  totalProducts: number;
  totalOrders: number;
  totalGmv: number;
  totalBuyers: number;
  activeDeliveryAgents: number;
  categories: Array<{ category: string; productCount: number; orderCount: number; revenue: number }>;
  localities: Array<{ locality: string; sellerCount: number; productCount: number; orderCount: number }>;
}

export interface AdminSearchTrendResponse {
  query: string;
  searchCount: number;
}

/** Admin order wire projections mirrored from OrderResponse and AdminOrderReadService. */
export interface AdminOrderItemResponse {
  itemId: string;
  productId: string;
  title: string;
  quantity: number;
  unitPrice: number;
  negotiatedPrice: number | null;
  totalPrice: number;
}

export interface AdminOrderResponse {
  orderId: string;
  buyerName: string | null;
  buyerPhone: string | null;
  buyerEmail: string | null;
  deliveryAddress: string | null;
  deliveryLocality: string | null;
  deliveryLatitude: number | null;
  deliveryLongitude: number | null;
  deliveryPlaceId: string | null;
  sellerId: string | null;
  sellerName: string | null;
  sellerAddress: string | null;
  sellerLocality: string | null;
  checkoutGroupId: string | null;
  fulfilmentStatus: string | null;
  fulfilmentMode: string | null;
  subtotal: number | null;
  billDiscountAmount: number | null;
  couponDiscountAmount: number | null;
  couponCode: string | null;
  deliveryFee: number | null;
  isFreeDelivery: number | null;
  totalAmount: number | null;
  paymentMethod: string | null;
  paymentStatus: string | null;
  status: string | null;
  deliveryAgentId: string | null;
  distanceKm: number | null;
  estimatedDeliveryMins: number | null;
  placedAt: string | null;
  updatedAt: string | null;
  items: AdminOrderItemResponse[];
}

export interface AdminOrderHistoryEntry {
  EVENT_TYPE: string;
  DETAILS: string | null;
  ACTOR_EMAIL: string | null;
  OCCURRED_AT: string | null;
}

export interface AdminOrderNote {
  NOTE_ID: string;
  NOTE_TEXT: string;
  CREATED_BY: string | null;
  CREATED_AT: string | null;
}

export interface AdminOrderNoteCreated {
  noteId: string;
  note: string;
  createdBy: string;
  createdAt: string;
}

export interface AdminOrderRefund {
  REFUND_ID: string;
  AMOUNT: number;
  COMMISSION_REFUND_BASIS: number | null;
  STATUS: string;
  REASON: string | null;
  TRANSACTION_REFERENCE: string | null;
  REQUESTED_BY: string | null;
  REQUESTED_AT: string | null;
  PROCESSED_BY: string | null;
  PROCESSED_AT: string | null;
}

export interface AdminOrderRefundResult {
  refundId: string;
  amount?: number;
  commissionRefundBasis: number | string;
  status: 'REQUESTED' | 'PROCESSED';
  transactionReference?: string;
}

/** Read-only administrator diagnostics projection. */
export interface AdminDiagnosticsResponse {
  checkedAt: string;
  database: { status: 'UP' | 'DEGRADED'; schema: string };
  identityCheck: { currentAdminAccountPresent: boolean | 'UNKNOWN' };
  tableCounts: Record<string, { status: 'OK' | 'ERROR'; count: number | null }>;
  tableCountErrors: string[];
  migrations: {
    historyStatus: 'OK' | 'ERROR';
    historyReason?: 'NOT_FOUND' | 'SCHEMA_MISMATCH' | 'AMBIGUOUS' | 'READ_FAILED';
    latest: Array<{ version: string | null; description: string | null; success: boolean | null; installedOn: string | null }>;
    v13Status: 'NOT_FOUND' | 'SUCCESS' | 'FAILED' | 'UNKNOWN';
  };
  readOnly: true;
  databaseWorkspaceEnabled?: boolean;
}

export type AdminDatabasePreset = 'FIXTURE_PROFILES' | 'SCHEMA_SUMMARY' | 'TABLE_INVENTORY' | 'TABLE_COLUMNS';
export interface AdminDatabaseQueryResult {
  preset: AdminDatabasePreset;
  columns: string[];
  rows: Array<Array<string | number | null>>;
  truncated: boolean;
  limit: number;
  readOnly: true;
  checkedAt: string;
}

/** Unified admin account directory projection. */
export interface AdminAccountDirectoryEntry {
  userId: string;
  name: string | null;
  email: string | null;
  phone: string | null;
  locality: string | null;
  roles: string[];
  accountStatus: string;
  statusReason: string | null;
  statusUpdatedAt: string | null;
  createdAt: string | null;
  lastLogin: string | null;
}

export interface AdminBuyerUpdateResponse {
  userId: string;
  name: string | null;
  email: string | null;
  phone: string | null;
  locality: string | null;
  address: string | null;
  formattedAddress: string | null;
}

export interface AdminAccountStatusResponse {
  userId: string;
  accountStatus: 'ACTIVE' | 'SUSPENDED' | 'REVOKED';
  statusReason: string | null;
  statusUpdatedAt: string | null;
  sessionsRevoked: boolean;
}

export interface AdminAccountSessionRevocationResponse {
  userId: string;
  sessionsRevoked: number;
}

export interface AdminAccountAuditEntry {
  auditId: string;
  actorUserId: string | null;
  actorEmail: string | null;
  targetUserId: string;
  targetEmail: string | null;
  action: string;
  previousStatus: string | null;
  newStatus: string | null;
  reason: string | null;
  occurredAt: string | null;
}

export interface AdminSellerLocationReviewResponse {
  sellerId: string;
  latitude: number | string;
  longitude: number | string;
  locationVerified: boolean;
  reviewStatus: 'APPROVED' | 'REJECTED';
}

export interface AdminDeliveryConfigurationResponse {
  nearbyRadiusKm: number;
  maxSellersPerBatch: number;
  maxRouteKm: number;
  customerBaseFee: number;
  customerPerKmFee: number;
  riderBasePayout: number;
  riderPerKmPayout: number;
  maxWaitMinutes: number;
  batchEnabled: number;
  flexibleFallback: number;
  storePickupEnabled: number;
  otpResendTimeoutSeconds: number;
  estimatedDeliveryMins: number | null;
  maxActiveOrders: number;
  maxPickupStops: number;
  maxRouteDetourKm: number;
  multiOrderBatchingEnabled: number;
  independentCheckoutBatchingEnabled: number;
  addOrdersAfterRouteStartEnabled: number;
  maxDeliveryWindowGapMins: number | null;
  updatedAt: string | null;
}

export interface AdminDeliveryConfigurationRequest {
  nearbyRadiusKm: number;
  maxSellersPerBatch: number;
  maxRouteKm: number;
  customerBaseFee: number;
  customerPerKmFee: number;
  riderBasePayout: number;
  riderPerKmPayout: number;
  maxWaitMinutes: number;
  batchEnabled: number | boolean;
  flexibleFallback: number | boolean;
  storePickupEnabled: number | boolean;
  otpResendTimeoutSeconds: number;
  estimatedDeliveryMins: number;
  maxActiveOrders?: number;
  maxPickupStops?: number;
  maxRouteDetourKm?: number;
  multiOrderBatchingEnabled?: number | boolean;
  independentCheckoutBatchingEnabled?: number | boolean;
  addOrdersAfterRouteStartEnabled?: number | boolean;
  maxDeliveryWindowGapMins?: number | null;
}

export interface AdminOrderIssueResponse {
  issueId: string;
  orderId: string;
  buyerEmail: string | null;
  issueType: string;
  description: string | null;
  status: 'OPEN' | 'IN_REVIEW' | 'RESOLVED' | 'CLOSED';
  priority: string | null;
  firstResponseDueAt: string | null;
  escalationDueAt: string | null;
  escalatedAt: string | null;
  sellerResponse: string | null;
  sellerRespondedAt: string | null;
  createdAt: string | null;
  updatedAt: string | null;
  sellerId: string;
}

export interface AdminComplaintSuspensionPolicyResponse {
  threshold: number;
  updatedBy: string | null;
  updatedAt: string | null;
  suspendedSellerCount: number;
  unresolvedComplaintCount: number;
}

export interface AdminComplaintSuspensionPolicyHistoryEntry {
  auditId: string;
  previousThreshold: number;
  newThreshold: number;
  changedBy: string | null;
  changedAt: string | null;
}

export interface AdminSellerDocumentMetadata {
  documentId: string;
  documentType: string;
  fileName: string;
  contentType: string;
  fileSize: number;
  verificationStatus: string;
  scanStatus: string;
  scanResult: string | null;
  scannedAt: string | null;
  uploadedAt: string | null;
  verifiedAt: string | null;
  rejectionReason: string | null;
}

export interface AdminSellerDocumentScanResponse {
  success: boolean;
  scanStatus: string;
  message: string;
}

export interface AdminSellerDocumentVerificationResponse {
  success: boolean;
  verificationStatus: 'VERIFIED' | 'REJECTED';
}

export interface AdminOrderIssueStatusResponse {
  issueId: string;
  status: 'OPEN' | 'IN_REVIEW' | 'RESOLVED' | 'CLOSED';
}

export interface SellerPurchaseInvoiceListItem {
  INVOICE_ID: string;
  FILE_NAME: string;
  OCR_STATUS: string;
  INVOICE_STATUS: string;
  CREATED_AT: string;
}

export interface SellerPurchaseInvoiceLine {
  ITEM_ID: string;
  LINE_NUMBER: number;
  EXTRACTED_NAME: string;
  EXTRACTED_QUANTITY: number;
  UNIT: string;
  PURCHASE_UNIT_COST: number | null;
  MRP: number | null;
  SELLER_PRICE: number | null;
  DISCOUNT_PERCENT: number | null;
  CONFIDENCE: number | null;
  REVIEW_STATUS: string;
}

export interface SellerPurchaseInvoiceDetail extends SellerPurchaseInvoiceListItem {
  CONTENT_TYPE: string;
  FILE_SIZE: number;
  items: SellerPurchaseInvoiceLine[];
  documentType: string;
  reviewMessage?: string;
  message?: string;
}

export interface SellerPurchaseInvoiceManualItemRequest {
  name: string;
  quantity: number;
  unit: string;
  purchaseCost?: number;
}

export interface SellerPurchaseInvoiceReviewRequest {
  quantity: number;
  mrp: number;
  sellerPrice: number;
}

export interface SellerPurchaseInvoiceRetryResult {
  invoiceId: string;
  ocrStatus: 'EXTRACTED' | 'MANUAL_REVIEW';
  documentType: string;
  message: string;
}

export interface SellerPurchaseInvoiceManualItemResult {
  itemId: string;
  status: 'PENDING_REVIEW';
}

export interface SellerPurchaseInvoiceReviewResult {
  itemId: string;
  purchaseCost: number;
  sellerPrice: number;
  discountPercent: number;
  estimatedGrossMargin: number;
}

export interface SellerPurchaseInvoiceSkipResult {
  itemId: string;
  status: 'SKIPPED';
}

export interface SellerPurchaseInvoiceInventoryResult {
  invoiceId: string;
  productsAdded: number;
  status: 'POSTED';
}

export interface SellerCommercialTermsResponse {
  pricingModel: string;
  commissionRate: number;
  monthlyFee: number;
  effectiveFrom?: string;
  status?: 'AWAITING_ADMIN_CONFIGURATION';
}

export interface SellerCommissionLedgerEntry {
  ENTRY_TYPE: string;
  BASIS_AMOUNT: number;
  RATE: number;
  AMOUNT: number;
  DESCRIPTION: string;
  PERIOD_START: string | null;
  PERIOD_END: string | null;
  CREATED_AT: string;
}

export interface SellerSubscriptionInvoice {
  INVOICE_ID: string;
  SELLER_ID: string;
  PERIOD_START: string;
  PERIOD_END: string;
  AMOUNT: number;
  STATUS: string;
  DUE_DATE: string;
  PAYMENT_METHOD: string | null;
  PAYMENT_REFERENCE: string | null;
  PAID_AT: string | null;
  CREATED_AT: string;
}


/** Seller-owned wire projections from SellerEntity, ProductResponse and OrderResponse. */
export interface SellerProfileResponse {
  sellerId: string;
  userId: string;
  storeName: string;
  ownerName: string;
  email: string;
  phone: string;
  avatarUrl: string | null;
  category: string;
  address: string;
  locality: string;
  distanceKm: number | null;
  latitude: number | null;
  longitude: number | null;
  locationVerified: boolean;
  rating: number | null;
  reviewCount: number | null;
  status: string | null;
  storeOpen: boolean;
  complaintSuspended: boolean;
  complaintSuspendedAt: string | null;
  complaintSuspensionReason: string | null;
  codEnabled: boolean;
  gstNumber: string | null;
  fssaiNumber: string | null;
  minOrderForFreeDelivery: number | null;
  baseDeliveryFee: number | null;
  description: string | null;
  registeredAt: string | null;
  approvedAt: string | null;
  businessType: string | null;
  registeredBusinessName: string | null;
  shopNumber: string | null;
  wardNumber: string | null;
  streetLocality: string | null;
  pinCode: string | null;
  landmark: string | null;
  gstVerificationStatus: string | null;
  fssaiVerificationStatus: string | null;
  fssaiLicenseType: string | null;
  fssaiExpiryDate: string | null;
  openingTime: string | null;
  closingTime: string | null;
  weeklyClosedDay: string | null;
  preparationMinutes: number | null;
  agreementVersion: string | null;
  agreementAcceptedAt: string | null;
  agreementAcceptedIp?: string | null;
  e2eRunId?: string | null;
}

export interface SellerProductRequest {
  title: string;
  category: string;
  description?: string | null;
  imageUrl?: string | null;
  mrp: number;
  sellerPrice: number;
  additionalDiscountPercent?: number | null;
  stock?: number | null;
  unit?: string | null;
  tags?: string[];
  isFeatured?: boolean | null;
}

export interface SellerProductResponse {
  productId: string;
  sellerId: string | null;
  seller: {
    sellerId: string;
    name: string;
    locality: string;
    distanceKm: number | null;
    rating: number | null;
    baseDeliveryFee: number | null;
    minOrderForFreeDelivery: number | null;
  } | null;
  title: string;
  category: string;
  description: string | null;
  imageUrl: string | null;
  mrp: number;
  sellerPrice: number;
  additionalDiscountPercent: number;
  effectivePrice: number;
  stock: number | null;
  unit: string | null;
  tags: string[];
  isFeatured: number;
}

export interface SellerDiscountRequest {
  minBillAmount: number;
  discountPercentage?: number | null;
  flatDiscount?: number | null;
  description: string;
}

export interface SellerDiscountResponse {
  ruleId: string;
  minBillAmount: number;
  discountPercentage: number | null;
  flatDiscount: number | null;
  description: string;
  createdAt: string | null;
}

export interface SellerRegistrationDraftPayload extends Record<string, unknown> {
  currentStep?: number;
}

export interface SellerRegistrationDraftResponse extends Record<string, unknown> {
  exists?: boolean;
  currentStep?: number;
  updatedAt?: string | null;
}

export interface SellerRegistrationDraftSaveResponse {
  success: boolean;
  currentStep: number;
  updatedAt: string;
}

export interface SellerOnboardingStatusResponse {
  success: boolean;
  role: 'SELLER' | string;
  status: string;
}

export interface SellerDocumentUploadResponse {
  success: boolean;
  documentId: string;
  verificationStatus: string;
  scanStatus: string;
  message: string;
}

export interface SellerOrderAdjustmentItemResponse {
  itemId: string;
  productId: string;
  title: string;
  unavailableQuantity: number;
  itemValueRemoved: number;
}

export interface SellerOrderAdjustmentCase {
  batchId: string;
  orderId: string;
  buyerUserId?: string;
  status: string;
  paymentMethod: string;
  itemValueRemoved: number;
  deliveryFeeRefund: number;
  refundAmount: number;
  adjustedTotalAmount: number;
  destinationType: string | null;
  destinationMasked: string | null;
  destinationVersion?: string;
  refundReference: string | null;
  reason: string | null;
  createdAt: string | null;
  updatedAt: string | null;
  items: SellerOrderAdjustmentItemResponse[];
}

export interface SellerOrderRefundDestinationRevealResponse {
  type: string;
  masked: string;
  updatedAt: string | null;
  destinationVersion: string;
  [field: string]: string | null;
}


export interface AddressResponse {
  addressId: string;
  label: string | null;
  addressLine1: string;
  landmark: string | null;
  formattedAddress: string | null;
  placeId: string | null;
  latitude: number | null;
  longitude: number | null;
  isDefault: number | null;
  createdAt: string | null;
  updatedAt: string | null;
}

export interface AddressRequest {
  label?: string | null;
  addressLine1: string;
  landmark?: string | null;
  formattedAddress?: string | null;
  placeId?: string | null;
  latitude?: number | null;
  longitude?: number | null;
  isDefault?: boolean | null;
}

export interface UserResponse {
  userId: string;
  sellerId?: string;
  deliveryAgentId?: string;
  email: string;
  phone: string;
  name: string;
  role: string;
  locality: string | null;
  address: string | null;
  addressLine1: string | null;
  landmark: string | null;
  formattedAddress: string | null;
  placeId: string | null;
  latitude: number | null;
  longitude: number | null;
  isVerified: number;
  isAdmin: number;
  avatarUrl: string | null;
  addresses: AddressResponse[];
}

export interface ProfileUpdateRequest {
  name?: string | null;
  phone?: string | null;
  locality?: string | null;
  address?: string | null;
  addressLine1?: string | null;
  landmark?: string | null;
  formattedAddress?: string | null;
  placeId?: string | null;
  latitude?: number | null;
  longitude?: number | null;
}

export interface AuthProfileUpdateResponse {
  success: boolean;
  user?: UserResponse;
  addresses?: AddressResponse[];
  message?: string;
}

export interface BuyerOrderItemAdjustmentItem {
  itemId: string;
  productId: string;
  title: string;
  unavailableQuantity: number;
  itemValueRemoved: number;
}

export interface BuyerOrderItemAdjustment {
  batchId: string;
  orderId: string;
  status: string;
  paymentMethod: string;
  itemValueRemoved: number;
  deliveryFeeRefund: number;
  refundAmount: number;
  adjustedTotalAmount: number;
  destinationMasked: string | null;
  refundReference: string | null;
  reason: string | null;
  createdAt: string | null;
  updatedAt: string | null;
  items: BuyerOrderItemAdjustmentItem[];
}

export type BuyerRefundDestinationRequest =
  | { type: 'UPI'; upiId: string }
  | { type: 'GPAY'; mobileNumber: string }
  | { type: 'BANK'; accountHolderName: string; accountNumber: string; ifsc: string };

export interface BuyerOrderPlacementResponse {
  order: AdminOrderResponse;
  deliveryOtp: string | null;
}

export interface BuyerMultiSellerOrderPlacementResponse {
  checkoutGroupId: string;
  orders: BuyerOrderPlacementResponse[];
}

export type BuyerCheckoutResponse = BuyerOrderPlacementResponse | BuyerMultiSellerOrderPlacementResponse;

export interface DeliveryOrderTrackingResponse {
  success: boolean;
  orderId: string;
  status: string;
  buyerLatitude: number | null;
  buyerLongitude: number | null;
  buyerAddress: string | null;
  buyerLocality: string | null;
  sellerName: string | null;
  sellerAddress: string | null;
  sellerLocality: string | null;
  sellerLatitude: number | null;
  sellerLongitude: number | null;
  deliveryOtp?: string;
  agentId?: string;
  agentName?: string;
  agentVehicleType?: string;
  agentVehicleNumber?: string;
  agentPhone?: string;
  agentLatitude?: number | null;
  agentLongitude?: number | null;
  agentLocationUpdatedAt?: string | null;
}


export interface DailyHelpBookingRequest {
  serviceId: string;
  buyerName: string;
  buyerPhone: string;
  address: string;
  locality?: string | null;
  scheduledStart: string;
  requestedHours: number;
  slotId: string;
}

export interface DailyHelpProfessionalRegistrationRequest {
  name: string;
  phone: string;
  locality: string;
  wardNumber: string;
}

export interface DailyHelpProfessionalSlotRequest {
  slotDate: string;
  startTime: string;
  endTime: string;
}


export interface NegotiationChatApiOffer {
  id?: string;
  productId?: string;
  productTitle?: string;
  productImage?: string;
  originalPrice?: number;
  offeredPrice: number;
  senderRole?: string;
  quantity?: number;
  status?: string;
}

export interface NegotiationChatApiMessage {
  id: string;
  chatId?: string;
  senderRole?: string;
  senderName?: string;
  text?: string;
  timestamp?: string;
  offer?: NegotiationChatApiOffer;
}

export interface NegotiationChatApiResponse {
  id: string;
  productId: string;
  productTitle?: string;
  productImage?: string;
  sellerId: string;
  sellerName?: string;
  buyerName?: string;
  buyerEmail?: string;
  messages?: NegotiationChatApiMessage[];
  lastUpdated?: string;
  bargainStatus?: string;
  expiresAt?: string;
  originalPrice?: number;
  currentAgreedPrice?: number;
  currentAgreedOfferId?: string;
}
