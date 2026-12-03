import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const read = path => fs.readFileSync(new URL(path, import.meta.url), 'utf8');
const portal = read('../src/features/seller/SellerPortal.tsx');
const actionButton = read('../src/components/Seller/SellerActionButton.tsx');
const navigation = read('../src/components/Seller/SellerWorkspaceNavigation.tsx');
const overview = read('../src/components/Seller/SellerOverviewWorkspace.tsx');
const orders = read('../src/components/Seller/SellerOrdersWorkspace.tsx');
const inventory = read('../src/components/Seller/SellerInventoryWorkspace.tsx');
const complaints = read('../src/components/Seller/SellerComplaintsWorkspace.tsx');
const returns = read('../src/components/Seller/SellerReturnsWorkspace.tsx');
const payments = read('../src/components/Seller/SellerPaymentWorkspace.tsx');
const invoices = read('../src/components/Seller/SellerPurchaseInvoiceWorkspace.tsx');
const discounts = read('../src/components/Seller/SellerDiscountsWorkspace.tsx');
const chats = read('../src/components/Seller/SellerChatsWorkspace.tsx');
const settings = read('../src/components/Seller/SellerStoreSettingsWorkspace.tsx');
const productForm = read('../src/components/Seller/SellerProductFormWorkspace.tsx');
const portalHeader = read('../src/components/Seller/SellerPortalHeader.tsx');
const workspaceLoader = read('../src/components/Seller/SellerWorkspaceLoader.tsx');
const sellerStyles = read('../src/index.css');
const buyerAdjustments = read('../src/features/buyer-orders/ui/BuyerOrderAdjustmentPanel.tsx');
const adjustmentService = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerOrderAdjustmentService.java');
const destinationCrypto = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/RefundDestinationCrypto.java');
const adjustmentMigration = read('../backend-java-spring/src/main/resources/db/migration/V61__seller_order_item_unavailability_and_refunds.sql');
const sellerDirectPayments = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerDirectPaymentService.java');
const sellerReturnService = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerReturnService.java');
const buyerReturnPanel = read('../src/features/buyer-orders/ui/BuyerReturnPanel.tsx');

test('seller action button exposes pending, live and reduced-motion states', () => {
  assert.match(actionButton, /aria-busy=\{pending \|\| undefined\}/);
  assert.match(actionButton, /role="status"/);
  assert.match(actionButton, /aria-live="polite"/);
  assert.match(actionButton, /motion-reduce:animate-none/);
  assert.match(actionButton, /disabled=\{disabled \|\| pending\}/);
  assert.match(actionButton, /seller-token-focus/);
});

test('seller navigation provides four primary sections and contextual mobile/desktop workspaces', () => {
  assert.match(navigation, /aria-label="Seller sections"/);
  assert.match(navigation, /aria-label="Main seller sections"/);
  assert.match(navigation, /activeSection\.label \+ ' workspace'/);
  assert.match(navigation, /sm:hidden/);
  assert.match(navigation, /sm:flex/);
  assert.match(navigation, /aria-current=\{activeSection\.id === id \? 'page' : undefined\}/);
  for (const workspace of ['overview', 'orders', 'inventory', 'returns', 'complaints', 'purchase', 'chats', 'add', 'discounts', 'payments', 'settings']) {
    assert.match(navigation, new RegExp("id: '" + workspace + "'"));
  }
});

test('seller portal uses the shared shell and avoids polling during order mutations', () => {
  assert.match(portal, /SellerWorkspaceNavigation/);
  assert.match(portal, /SellerPortalHeader/);
  assert.match(portal, /SellerProductFormWorkspace/);
  assert.match(portal, /SellerWorkspaceLoader/);
  assert.match(portal, /SellerActionButton/);
  assert.match(portal, /pollingInFlight\.current/);
  assert.match(portal, /orderMutationInFlight\.current/);
  assert.match(portal, /Promise\.allSettled/);
  assert.match(portal, /pending=\{refreshing\}/);
  assert.match(portalHeader, /Total Orders[\s\S]{0,180}\{orderCount\}/);
});

test('seller operational workspaces expose visible loading and action feedback', () => {
  for (const source of [complaints, returns, payments, invoices]) {
    assert.match(source, /SellerActionButton/);
    assert.match(source, /role="status"/);
    assert.match(source, /Loading/);
  }
  assert.match(returns, /busyAction/);
  assert.match(complaints, /pending=\{busy===r\.issueId\}/);
  assert.match(payments, /actionBusy/);
});

test('seller semantic tokens are scoped to the seller workspace and power shared focus styles', () => {
  assert.match(portal, /className="seller-experience /);
  for (const token of ['--seller-surface:', '--seller-text-primary:', '--seller-text-secondary:', '--seller-text-muted:', '--seller-border-default:', '--seller-action-primary:', '--seller-focus-ring:']) {
    assert.ok(sellerStyles.includes(token), 'missing semantic token ' + token);
  }
  assert.match(sellerStyles, /\.seller-experience \.seller-token-focus:focus-visible/);
  assert.match(actionButton, /seller-token-focus/);
  assert.match(navigation, /seller-token-focus/);
});

test('seller workspace selection survives refresh without persisting an unfinished product form', () => {
  assert.match(portal, /sessionStorage\.getItem\(SELLER_WORKSPACE_SESSION_KEY\)/);
  assert.match(portal, /sessionStorage\.setItem\(SELLER_WORKSPACE_SESSION_KEY, activeTab\)/);
  assert.match(portal, /activeTab === 'add'[\s\S]{0,100}sessionStorage\.removeItem/);
  assert.match(portal, /catch \{[\s\S]{0,80}Storage may be disabled/);
});

test('seller catalogue and store mutations reconcile uncertain outcomes and preserve safe retries', () => {
  const addDiscount = portal.slice(portal.indexOf('const addDiscount = async'), portal.indexOf('const removeDiscount = async'));
  assert.ok(addDiscount.indexOf('Enter valid discount values.') < addDiscount.indexOf("setDiscountActionBusy('create')"));
  assert.match(portal, /getMySellerDocuments\(\)[\s\S]{0,180}getSellerOnboardingStatus\(\)/);
  assert.match(portal, /verify the saved address before submitting again/);
  assert.match(portal, /check whether it is open or closed before trying again/);
  assert.match(portal, /Check whether the product was saved before submitting again/);
  assert.match(portal, /verify whether the product is still listed before trying again/);
  assert.match(portal, /check whether the rule exists before adding it again/);
  assert.match(portal, /verify whether this rule remains before trying again/);
});

test('seller Home is an extracted task-first workspace with actionable queues', () => {
  assert.match(portal, /SellerOverviewWorkspace/);
  assert.match(overview, /Your store today/);
  assert.match(overview, /Needs acceptance/);
  assert.match(overview, /Ready for pickup/);
  assert.match(overview, /Inventory attention/);
  assert.match(overview, /onFilterOrders/);
  assert.match(overview, /onEditProduct/);
  assert.match(overview, /aria-labelledby="seller-home-title"/);
});

test('seller Orders workspace provides searchable and filterable responsive order queues', () => {
  assert.match(portal, /SellerOrdersWorkspace/);
  assert.match(orders, /Search order ID, buyer or address/);
  assert.match(orders, /Filter by status/);
  assert.match(orders, /Active orders/);
  assert.match(orders, /Accepted · preparing/);
  assert.match(orders, /ACCEPTED_BY_SELLER: 0/);
  assert.match(orders, /Products & quantities/);
  assert.match(orders, /Item availability & refunds/);
  assert.match(orders, /order\.items \|\| \[\]/);
  assert.match(orders, /Completed orders/);
  assert.match(orders, /Cancelled orders/);
  assert.match(orders, /Seller-direct UPI/);
  assert.match(orders, /onAdvanceOrder/);
  assert.match(orders, /onDecidePayment/);
  assert.match(orders, /OrderFinancialBreakdown orderId=\{String\(order\.orderId\)\} view="seller"/);
  assert.match(orders, /Confirm payment received/);
  assert.match(orders, /Reject UTR reference/);
  assert.match(orders, /Cash on delivery payment/);
  assert.match(orders, /Products & quantities/);
  assert.doesNotMatch(orders.slice(orders.indexOf(') : active.map(order => {'), orders.indexOf('{orderAdjustments.length > 0')), /<details|<summary/);
  assert.match(orders, /SellerActionButton/);
});

test('seller inventory is extracted with accessible search, stock filters and item actions', () => {
  assert.match(portal, /SellerInventoryWorkspace/);
  assert.match(inventory, /Products & inventory/);
  assert.match(inventory, /Search products/);
  assert.match(inventory, /Stock level/);
  assert.match(inventory, /Low stock \(1–5\)/);
  assert.match(inventory, /aria-label=\{'Edit '/);
  assert.match(inventory, /aria-label=\{'Remove '/);
  assert.match(inventory, /pending=\{removalBusy === product\.id\}/);
});

test('seller high-impact actions reconcile server state after uncertain outcomes', () => {
  assert.match(invoices, /The bill was refreshed to check its current server status before you retry/);
  assert.match(returns, /The return list was refreshed to check its current server status before you retry/);
  assert.match(payments, /Payment records were refreshed to check the current server status before you retry/);
  assert.match(payments, /Payment settings were reloaded to check whether the change reached the server/);
  assert.match(complaints, /The complaint was refreshed to check its current server status/);
  assert.match(complaints, /Your response draft was kept/);
  assert.match(invoices, /Do not submit the same bill again until its current status is confirmed/);
  assert.match(invoices, /const billReconciled=await open\(invoiceId\)/);
  assert.match(invoices, /const listReconciled=await refresh\(\)\.then\(\(\)=>true\)\.catch\(\(\)=>false\)/);
  assert.match(portal, /Payment records were refreshed; verify the current status before retrying/);
  assert.match(portal, /Orders were refreshed; verify the current status before retrying/);
  assert.match(invoices, /grid-cols-1 gap-2 sm:grid-cols-3/);
});


test('seller return, complaint and invoice controls have programmatic labels', () => {
  assert.match(returns, /Reason if rejecting \(required\)<input/);
  assert.match(returns, /Inspection notes \(optional\)<input/);
  assert.match(returns, /Actual refund reference \/ cash receipt number<input/);
  assert.match(complaints, /Your response to the customer<textarea/);
  assert.match(invoices, /htmlFor="seller-purchase-bill-file"/);
  assert.match(invoices, /id="seller-purchase-bill-file"[^>]*aria-describedby="seller-purchase-bill-file-help"/);
});

test('seller address editor exposes dialog semantics and semantic focus is applied to all controls', () => {
  const addressEditor = read('../src/components/Seller/SellerAddressEditor.tsx');
  assert.match(addressEditor, /role="dialog"/);
  assert.match(addressEditor, /aria-modal="true"/);
  assert.match(addressEditor, /aria-labelledby="seller-address-dialog-title"/);
  assert.match(sellerStyles, /\.seller-experience :is\(button, a, input, select, textarea, \[tabindex\]\):focus-visible/);
  assert.match(sellerStyles, /@media \(prefers-reduced-motion: reduce\)/);
  assert.match(sellerStyles, /\.seller-experience \.bg-white[\s\S]*var\(--seller-surface\)/);
  for (const token of ['--seller-text-display:', '--seller-text-strong:', '--seller-text-label:', '--seller-text-faint:', '--seller-border-control:']) {
    assert.ok(sellerStyles.includes(token), 'missing palette-preserving token ' + token);
  }
  assert.match(sellerStyles, /\.seller-experience \.text-slate-700 \{\s*color: var\(--seller-text-label\)/);
  assert.match(sellerStyles, /\.seller-experience \.border-slate-300 \{\s*border-color: var\(--seller-border-control\)/);
});


test('seller navigation is simplified into four operational sections with grouped workspaces', () => {
  assert.match(navigation, /Main seller sections/);
  assert.match(navigation, /Store & support/);
  assert.match(navigation, /Returns & refunds/);
  assert.match(navigation, /Purchase bills/);
  assert.match(navigation, /aria-current=\{activeSection\.id === id \? 'page' : undefined\}/);
  assert.match(portal, /activeTab === 'settings'/);
});

test('seller order alerts remain opt-in and inventory highlights low/out-of-stock items', () => {
  assert.match(portal, /Notification\.requestPermission\(\)/);
  assert.match(portal, /Notification\.permission === 'granted'/);
  assert.match(portal, /document\.visibilityState === 'hidden'/);
  assert.match(portal, /browser notification is best-effort/);
  assert.match(portal, /seller-order-\$\{orderNumber\}/);
  assert.match(portal, /setActiveTab\('orders'\)/);
  assert.match(inventory, /lowStockCount/);
  assert.match(inventory, /outOfStockCount/);
  assert.match(inventory, /aria-pressed=\{stockFilter === 'LOW'\}/);
  assert.match(inventory, /aria-pressed=\{stockFilter === 'OUT'\}/);
  assert.match(inventory, /Out of stock/);
  assert.match(inventory, /Low stock/);
});

test('seller payment records expose supported seller-funded refund controls', () => {
  assert.match(portal, /activeTab === 'payments' && <SellerWorkspaceLoader><SellerPaymentWorkspace \/><\/SellerWorkspaceLoader>/);
  assert.doesNotMatch(portal, /activeTab === 'payments' && <SellerWorkspaceLoader><SellerPaymentWorkspace hidePaymentRecords/);
  assert.match(payments, /seller-funded refund/);
  assert.match(payments, /Actual bank\/UPI refund reference after sending refund/);
});


test('seller bargaining inbox keeps the agreed-price and pending-offer context', () => {
  assert.match(chats, /Buyer bargaining inbox/);
  assert.match(chats, /accepted price is applied to the buyer's cart item only/);
  assert.match(chats, /pending/);
  assert.match(chats, /onOpenChat/);
});

test('seller store settings preserves availability, address verification warning and payments navigation', () => {
  assert.match(settings, /Closing your store stops new orders/);
  assert.match(settings, /resets location verification/);
  assert.match(settings, /onOpenPayments/);
});

test('seller unavailable-item workflow is accepted-order-only, item-scoped and idempotent', () => {
  assert.match(orders, /ACCEPTED_BY_SELLER: 0/);
  assert.match(orders, /Unavailable quantity/);
  assert.match(orders, /Confirm unavailable items/);
  assert.match(adjustmentService, /ACCEPTED_BY_SELLER/);
  assert.match(adjustmentService, /FOR UPDATE/);
  assert.match(adjustmentService, /idempotency key is required/i);
  assert.match(adjustmentService, /unavailable quantity exceeds the remaining quantity/i);
  assert.match(adjustmentService, /buyer approval is not required/);
  assert.match(adjustmentService, /AWAITING_SELLER_CONFIRMATION/);
  assert.match(adjustmentService, /ITEM_VALUE_REMOVED \+ DELIVERY_FEE_REFUND/);
  assert.match(adjustmentService, /REFUND_DETAILS_REQUIRED/);
  assert.match(adjustmentService, /REFUND_REPORTED/);
  assert.match(adjustmentService, /P\.TITLE AS/);
  assert.match(adjustmentMigration, /SELLER_ORDER_ADJUSTMENT_BATCHES/);
  assert.match(adjustmentMigration, /SELLER_ORDER_ADJUSTMENT_ITEMS/);
  assert.match(adjustmentMigration, /SELLER_ORDER_ADJUSTMENT_EVENTS/);
  assert.match(adjustmentMigration, /DELIVERY_FEE_REFUND/);
  assert.match(adjustmentMigration, /UX_SELLER_ORDER_ADJ_BATCH_ITEM/);
});

test('refund destinations are encrypted, masked in lists and explicitly revealed with audit', () => {
  assert.match(destinationCrypto, /AES\/GCM\/NoPadding/);
  assert.match(destinationCrypto, /KuraliUpdates\/SellerOrderRefundDestination\/AES-GCM\/v1/);
  assert.match(adjustmentService, /DESTINATION_CIPHERTEXT/);
  assert.match(adjustmentService, /REFUND_DESTINATION_VIEWED/);
  assert.match(adjustmentService, /expectedDestinationVersion/);
  assert.match(adjustmentService, /destinationCrypto.version/);
  assert.match(adjustmentService, /Buyer refund details changed/);
  assert.match(adjustmentService, /revealRefundDestination/);
  assert.match(adjustmentService, /REFUND_ATTEMPT_FAILED_CONFIRMED_NO_TRANSFER/);
  assert.match(buyerAdjustments, /Submit refund details/);
  assert.match(buyerAdjustments, /REFUND_READY/);
  assert.match(buyerAdjustments, /Bank account/);
  assert.match(buyerAdjustments, /GPay-linked mobile number/);
  assert.match(buyerAdjustments, /not independently verified/);
});


test('item refunds cannot overlap whole-payment refunds or return unavailable quantities', () => {
  assert.match(sellerDirectPayments, /requireNoItemAdjustmentRefund/);
  assert.match(sellerDirectPayments, /lockOrderForRefund/);
  assert.match(sellerReturnService, /SUM\(UNAVAILABLE_QUANTITY\)/);
  assert.match(sellerReturnService, /remainingQuantity/);
  assert.match(sellerReturnService, /netFactor/);
  assert.match(buyerReturnPanel, /remainingQuantity/);
});

test('seller product, discount and purchase-bill forms expose visible labels and stock guidance', () => {
  assert.match(productForm, /Product name \/ brand \*/);
  assert.match(productForm, /Product category/);
  assert.match(productForm, /Pack size \/ selling unit/);
  assert.match(productForm, /MRP \(₹\)/);
  assert.match(productForm, /Your store price \(₹\)/);
  assert.match(productForm, /Extra discount \(%\)/);
  assert.match(productForm, /Quantity available/);
  assert.match(productForm, /id="seller-product-stock-help"/);
  assert.match(productForm, /Use 0 when none are available/);
  assert.match(productForm, /Product image URL \(optional\)/);
  assert.match(productForm, /Product description \(optional\)/);
  assert.match(discounts, /Minimum bill amount \(₹\)/);
  assert.match(discounts, /Discount type/);
  assert.match(discounts, /Discount value/);
  assert.match(discounts, /Description \(optional\)/);
  assert.match(invoices, /Product name[\s\S]{0,180}aria-label="Manual product name"/);
  assert.match(invoices, /Quantity[\s\S]{0,160}aria-label="Manual quantity"/);
  assert.match(invoices, /Unit cost \(₹\)[\s\S]{0,160}aria-label="Purchase cost"/);
});


test('shared design tokens are imported globally and preserve seller palette aliases', () => {
  const sharedTokens = read('../src/shared/design-tokens.css');
  assert.match(sellerStyles, /@import "\.\/shared\/design-tokens\.css"/);
  for (const token of [
    '--ku-color-surface:',
    '--ku-color-text-primary:',
    '--ku-color-action-primary:',
    '--ku-color-success:',
    '--ku-space-4:',
    '--ku-radius-card:',
    '--ku-motion-standard:',
  ]) {
    assert.ok(sharedTokens.includes(token), 'missing shared token ' + token);
  }
  assert.match(sellerStyles, /--seller-surface: var\(--ku-color-surface\)/);
  assert.match(sellerStyles, /--seller-focus-ring: var\(--ku-color-focus\)/);
});


test('seller shell, product form and lazy workspaces are separated into bounded UI components', () => {
  assert.match(portal, /<SellerPortalHeader/);
  assert.match(portal, /<SellerProductFormWorkspace/);
  assert.match(portal, /<SellerWorkspaceLoader>/);
  assert.match(portalHeader, /onEnableAlerts/);
  assert.match(productForm, /onSubmit/);
  assert.match(productForm, /SellerProductPricePreview/);
  assert.match(workspaceLoader, /SellerChunkErrorBoundary/);
  assert.match(workspaceLoader, /getDerivedStateFromError/);
  assert.match(workspaceLoader, /window\.location\.reload\(\)/);
  assert.match(workspaceLoader, /role="alert"/);
});

test('seller layout supports narrow screens, keyboard focus and reduced motion', () => {
  assert.match(portalHeader, /flex-col[\s\S]*md:flex-row/);
  assert.match(portalHeader, /grid-cols-2[\s\S]*sm:grid-cols-4/);
  assert.match(productForm, /grid-cols-1[\s\S]*sm:grid-cols-2/);
  assert.match(productForm, /sm:grid-cols-3/);
  assert.match(productForm, /min-w-0/);
  assert.match(sellerStyles, /@media \(prefers-reduced-motion: reduce\)/);
  assert.match(sellerStyles, /:focus-visible/);
});
