import { test, expect } from "@playwright/test";

const rootAdminEmail = "sg7508359237@gmail.com";
const orders = [
  {
    orderId: "LOCAL-COD-ORDER",
    buyerName: "Cod Buyer",
    buyerPhone: "9876500001",
    buyerEmail: "cod@example.test",
    sellerName: "Synthetic Kurali Store",
    deliveryAddress: "Main Road",
    deliveryLocality: "Kurali",
    status: "PLACED",
    paymentMethod: "COD",
    paymentStatus: "PENDING",
    fulfilmentStatus: "PENDING",
    totalAmount: 120,
    items: [{ itemId: "LOCAL-COD-ITEM", productId: "LOCAL-PRODUCT-1", productName: "Rice", quantity: 2, totalPrice: 120 }],
  },
  {
    orderId: "LOCAL-PAID-ORDER",
    buyerName: "Paid Buyer",
    buyerPhone: "9876500002",
    buyerEmail: "paid@example.test",
    sellerName: "Synthetic Kurali Store",
    deliveryAddress: "Clock Tower Road",
    deliveryLocality: "Kurali",
    status: "PLACED",
    paymentMethod: "UPI",
    paymentStatus: "PAID",
    fulfilmentStatus: "PENDING",
    totalAmount: 250,
    items: [{ itemId: "LOCAL-PAID-ITEM", productId: "LOCAL-PRODUCT-2", productName: "Wheat Flour", quantity: 1, totalPrice: 250 }],
  },
];

test.beforeEach(async ({ page }) => {
  await page.addInitScript(({ email }) => {
    localStorage.setItem("kurali_auth_token", "__COOKIE_SESSION__");
    localStorage.setItem("kurali_role", "admin");
    localStorage.setItem("kurali_auth_session", JSON.stringify({
      email, name: "Local Synthetic Root Admin", phone: "9876500000",
      role: "admin", isAdmin: true, isSignedIn: true,
      phoneVerified: true, emailVerified: true,
    }));
  }, { email: rootAdminEmail });

  await page.route("**/*", route => {
    const url = new URL(route.request().url());
    if (["127.0.0.1", "localhost"].includes(url.hostname)) return route.continue();
    return route.abort();
  });

  await page.route("**/api/v1/**", async route => {
    const request = route.request();
    const url = new URL(request.url());
    const path = url.pathname;
    const json = (status: number, body: unknown) => route.fulfill({
      status, contentType: "application/json", body: JSON.stringify(body),
    });

    if (request.method() === "POST" && path.endsWith("/auth/refresh")) return json(200, { success: true });
    if (request.method() === "GET" && path.endsWith("/auth/me")) {
      return json(200, { success: true, authenticated: true, user: {
        userId: "LOCAL-ROOT-ADMIN", email: rootAdminEmail, name: "Local Synthetic Root Admin",
        phone: "9876500000", role: "ADMIN", roles: ["BUYER", "ADMIN"], isAdmin: 1,
      }, addresses: [] });
    }
    if (request.method() === "GET" && path.endsWith("/auth/me/roles")) {
      return json(200, { success: true, roles: ["BUYER", "ADMIN"] });
    }
    if (request.method() === "GET" && path.endsWith("/admin/mfa/status")) {
      return json(200, { enabled: true, stepUpValid: true });
    }
    if (request.method() === "GET" && path.endsWith("/health")) return json(200, { status: "UP", database: "synthetic" });
    if (request.method() === "GET" && path.endsWith("/buyers/products/search")) return json(200, []);

    // Match the real dashboard response contract; an array here previously
    // caused MarketTrendsVisualization to crash after asynchronous refresh.
    if (request.method() === "GET" && path.endsWith("/admin/analytics/demand-trends")) {
      return json(200, {
        totalStores: 0, approvedStores: 0, totalProducts: 0, totalOrders: 2,
        totalGmv: 370, totalBuyers: 2, activeDeliveryAgents: 0,
        categories: [], localities: [],
      });
    }
    if (request.method() === "GET" && path.endsWith("/admin/orders")) return json(200, orders);
    if (path.endsWith("/admin/orders/LOCAL-PAID-ORDER") && request.method() === "PATCH") {
      const payload = request.postDataJSON();
      return json(200, { ...orders[1], ...payload });
    }
    if (path.endsWith("/admin/orders/LOCAL-COD-ORDER/cancel") && request.method() === "POST") {
      return json(200, { ...orders[0], status: "CANCELLED" });
    }
    if (path.endsWith("/admin/orders/LOCAL-PAID-ORDER/items") && request.method() === "PUT") {
      const payload = request.postDataJSON();
      return json(200, { ...orders[1], items: payload.items.map((item: any) => ({ ...orders[1].items[0], ...item })) });
    }
    if (path.endsWith("/admin/orders/LOCAL-PAID-ORDER/history") && request.method() === "GET") {
      return json(200, [{ OCCURRED_AT: "2026-12-24T10:00:00", EVENT_TYPE: "ORDER_UPDATED", ACTOR_EMAIL: "admin@example.test", DETAILS: "Synthetic history event" }]);
    }
    if (path.endsWith("/admin/orders/LOCAL-PAID-ORDER/notes") && request.method() === "GET") {
      return json(200, [{ CREATED_AT: "2026-12-24T10:01:00", CREATED_BY: "admin@example.test", NOTE_TEXT: "Synthetic private note" }]);
    }
    if (path.endsWith("/admin/orders/LOCAL-PAID-ORDER/notes") && request.method() === "POST") {
      return json(200, { noteId: "LOCAL-NOTE-1", note: request.postDataJSON().note, createdBy: "admin@example.test" });
    }
    if (path.endsWith("/admin/orders/LOCAL-PAID-ORDER/refunds") && request.method() === "GET") {
      return json(200, [{ REFUND_ID: "LOCAL-REFUND-1", AMOUNT: "50.00", COMMISSION_REFUND_BASIS: "40.00", STATUS: "REQUESTED", TRANSACTION_REFERENCE: null }]);
    }
    if (path.endsWith("/admin/orders/LOCAL-PAID-ORDER/refunds") && request.method() === "POST") {
      return json(200, { refundId: "LOCAL-REFUND-2", status: "REQUESTED" });
    }
    if (path.endsWith("/admin/orders/LOCAL-PAID-ORDER/refunds/LOCAL-REFUND-1/processed") && request.method() === "POST") {
      return json(200, { refundId: "LOCAL-REFUND-1", status: "PROCESSED", transactionReference: request.postDataJSON().transactionReference });
    }

    // Dashboard bootstrap is read-only in this suite. Unrelated admin widgets
    // receive empty synthetic projections and no request reaches staging.
    return json(200, []);
  });
});

async function openOrdersTab(page: import("@playwright/test").Page) {
  await page.goto("/admin");
  await expect(page.getByText("KuraliUpdates Marketplace Control", { exact: true })).toBeVisible({ timeout: 20_000 });
  // Native <summary> accessibility mapping differs between Chromium/Playwright
  // versions. Locate the actual summary and scope all navigation to its details.
  const marketplaceSummary = page.locator('nav[aria-label="Admin sections"] summary[aria-label="Marketplace & Merchants"]');
  // Derive the parent from the already-scoped summary. A nested has locator
  // is evaluated relative to each details element, so repeating the nav
  // ancestor inside that locator can never match.
  const marketplaceGroup = marketplaceSummary.locator("..");
  await expect(marketplaceSummary).toBeVisible({ timeout: 20_000 });
  if (!(await marketplaceGroup.evaluate(element => (element as HTMLDetailsElement).open))) {
    await marketplaceSummary.click();
    await expect(marketplaceGroup).toHaveAttribute("open", "");
  }
  const ordersButton = marketplaceGroup.getByRole("button", { name: /^Orders/ });
  await expect(ordersButton).toContainText("Orders (2)", { timeout: 20_000 });
  await ordersButton.click();
  await expect(page.getByRole("heading", { name: /Order management/ })).toBeVisible();
  await expect(page.getByText("LOCAL-COD-ORDER")).toBeVisible();
  await expect(page.getByText("LOCAL-PAID-ORDER")).toBeVisible();
}

test("admin order list filters by customer and status in the browser", async ({ page }) => {
  await openOrdersTab(page);
  await page.getByPlaceholder(/Search order ID, customer/).fill("paid buyer");
  await expect(page.getByText("LOCAL-PAID-ORDER")).toBeVisible();
  await expect(page.getByText("LOCAL-COD-ORDER")).toHaveCount(0);
  await page.getByPlaceholder(/Search order ID, customer/).fill("");
  await page.locator("select").selectOption("PLACED");
  await expect(page.getByText("LOCAL-COD-ORDER")).toBeVisible();
});

test("admin order detail edit sends the documented fields and updates the row", async ({ page }) => {
  let sent: any;
  page.on("request", request => {
    if (request.method() === "PATCH" && request.url().endsWith("/admin/orders/LOCAL-PAID-ORDER")) sent = request.postDataJSON();
  });
  await openOrdersTab(page);
  const card = page.locator("article").filter({ hasText: "LOCAL-PAID-ORDER" });
  await card.getByRole("button", { name: "Update order details" }).click();
  const dialog = page.getByRole("dialog", { name: "Update order details" });
  await dialog.getByLabel("Customer name").fill("Updated Paid Buyer");
  await dialog.getByLabel("Mobile number").fill("9876500011");
  await dialog.getByLabel("Email").fill("updated@example.test");
  await dialog.getByLabel("Locality").fill("Kurali");
  await dialog.getByLabel("Delivery address").fill("Updated Main Road");
  await dialog.getByRole("button", { name: "Save order details" }).click();
  await expect(page.getByText("Order details updated.")).toBeVisible();
  expect(sent).toEqual({
    buyerName: "Updated Paid Buyer", buyerPhone: "9876500011",
    buyerEmail: "updated@example.test", deliveryAddress: "Updated Main Road", deliveryLocality: "Kurali",
  });
});

test("eligible COD cancellation requires a reason and refreshes the order list", async ({ page }) => {
  let sent: any;
  page.on("request", request => {
    if (request.method() === "POST" && request.url().endsWith("/admin/orders/LOCAL-COD-ORDER/cancel")) sent = request.postDataJSON();
  });
  await openOrdersTab(page);
  const card = page.locator("article").filter({ hasText: "LOCAL-COD-ORDER" });
  page.once("dialog", dialog => dialog.accept("  Duplicate checkout  "));
  await card.getByRole("button", { name: "Cancel order" }).click();
  await expect(page.getByText("Order checkout cancelled and eligible inventory restored.")).toBeVisible();
  expect(sent).toEqual({ reason: "Duplicate checkout" });
});

test("item quantity edit, history and internal notes use the expected admin order endpoints", async ({ page }) => {
  const calls: Array<{ method: string; path: string; body?: any }> = [];
  page.on("request", request => {
    if (request.url().includes("/admin/orders/LOCAL-PAID-ORDER/")) {
      calls.push({ method: request.method(), path: new URL(request.url()).pathname, body: request.postDataJSON() });
    }
  });
  await openOrdersTab(page);
  const card = page.locator("article").filter({ hasText: "LOCAL-PAID-ORDER" });
  await card.getByText("Advanced order operations").click();

  page.once("dialog", dialog => dialog.accept("3"));
  await card.getByRole("button", { name: "Edit item quantities" }).click();
  await expect(page.getByText("Quantities, stock and order total recalculated.")).toBeVisible();

  const historyDialogHandler = async (dialog: import("@playwright/test").Dialog) => {
    await dialog.accept();
  };
  page.on("dialog", historyDialogHandler);
  try {
    await card.getByRole("button", { name: "View change history" }).click();
    await expect.poll(() => calls.some(call => call.method === "GET" && call.path.endsWith("/history"))).toBe(true);
  } finally {
    page.off("dialog", historyDialogHandler);
  }

  let notePromptHandled = false;
  const noteDialogHandler = async (dialog: import("@playwright/test").Dialog) => {
    if (dialog.type() === "prompt" && !notePromptHandled) {
      notePromptHandled = true;
      await dialog.accept("Private test note");
    } else {
      await dialog.accept();
    }
  };
  page.on("dialog", noteDialogHandler);
  try {
    await card.getByRole("button", { name: "Internal notes" }).click();
    await expect.poll(() => calls.some(call => call.method === "GET" && call.path.endsWith("/notes"))).toBe(true);
  } finally {
    page.off("dialog", noteDialogHandler);
  }

  expect(calls.some(call => call.method === "PUT" && call.path.endsWith("/items") && call.body?.items?.[0]?.quantity === 3)).toBe(true);
  expect(calls.some(call => call.method === "GET" && call.path.endsWith("/history"))).toBe(true);
  expect(calls.some(call => call.method === "POST" && call.path.endsWith("/notes") && call.body?.note === "Private test note")).toBe(true);
  expect(calls.some(call => call.method === "GET" && call.path.endsWith("/notes"))).toBe(true);
});

test("paid order refund request and provider-reference processing preserve the explicit commission basis", async ({ page }) => {
  const calls: Array<{ method: string; path: string; body?: any }> = [];
  page.on("request", request => {
    if (request.url().includes("/admin/orders/LOCAL-PAID-ORDER/refunds")) {
      calls.push({ method: request.method(), path: new URL(request.url()).pathname, body: request.postDataJSON() });
    }
  });
  await openOrdersTab(page);
  const card = page.locator("article").filter({ hasText: "LOCAL-PAID-ORDER" });
  await card.getByText("Advanced order operations").click();

  const refundPrompts = ["50", "40", "Customer goodwill"];
  const refundDialogHandler = (dialog: import("@playwright/test").Dialog) => {
    void dialog.accept(refundPrompts.shift() ?? "");
  };
  page.on("dialog", refundDialogHandler);
  try {
    await card.getByRole("button", { name: "Request refund" }).click();
    await expect(page.getByText(/Refund request recorded/)).toBeVisible();
  } finally {
    page.off("dialog", refundDialogHandler);
  }

  // View refunds first displays the returned rows, then asks for the actual
  // payment-provider reference before recording the processed transition.
  let referencePromptHandled = false;
  const reconcileDialogHandler = async (dialog: import("@playwright/test").Dialog) => {
    if (dialog.type() === "prompt" && !referencePromptHandled) {
      referencePromptHandled = true;
      await dialog.accept("PAYMENT-REF-LOCAL-001");
    } else {
      await dialog.accept();
    }
  };
  page.on("dialog", reconcileDialogHandler);
  try {
    await card.getByRole("button", { name: "View / reconcile refunds" }).click();
    await expect.poll(() => calls.some(call => call.method === "POST" && call.path.endsWith("/processed"))).toBe(true);
  } finally {
    page.off("dialog", reconcileDialogHandler);
  }

  expect(calls.some(call => call.method === "POST" && call.path.endsWith("/refunds")
    && call.body?.amount === "50" && call.body?.commissionRefundBasis === "40"
    && call.body?.reason === "Customer goodwill")).toBe(true);
  expect(calls.some(call => call.method === "POST" && call.path.endsWith("/processed")
    && call.body?.transactionReference === "PAYMENT-REF-LOCAL-001")).toBe(true);
});

const billingModule = /\/AdminSellerBilling\.tsx(?:\?.*)?$/;
const crmModule = /\/SellerOnboardingCRM\.tsx(?:\?.*)?$/;

test("unverified admins do not request the seller workspaces", async ({page}) => {
  await page.route("**/admin/mfa/status", route =>
    route.fulfill({json: {enabled: true, stepUpValid: false}}));
  const requests: string[] = [];
  page.on("request", request => {
    if (billingModule.test(request.url()) || crmModule.test(request.url())) requests.push(request.url());
  });
  await page.goto("/admin");
  await expect(page.getByRole("heading", {name:"Administrator verification"})).toBeVisible();
  await expect(page.getByRole("navigation", {name:"Admin sections"})).toHaveCount(0);
  expect(requests).toEqual([]);
});

test("billing loads only on selection and a CRM failure leaves billing usable", async ({page}) => {
  let release!: () => void;
  const gate = new Promise<void>(resolve => { release = resolve; });
  let billingRequests = 0;
  let crmRequests = 0;
  await page.route(billingModule, async route => {
    billingRequests++;
    await gate;
    await route.continue();
  });
  await page.route(crmModule, route => {
    crmRequests++;
    return route.abort();
  }, {times:1});
  await page.goto("/admin");
  const summary = page.locator("summary").filter({hasText:"Seller Management"});
  await expect(summary).toBeVisible();
  expect([billingRequests,crmRequests]).toEqual([0,0]);
  await summary.click();
  const billing = page.getByRole("button", {name:"Seller billing & prepaid verification"});
  const crm = page.getByRole("button", {name:"Merchant onboarding CRM"});
  await billing.click();
  try {
    await expect(page.getByText("Loading seller billing…")).toBeVisible();
  } finally {
    release();
  }
  const heading = page.getByRole("heading", {name:"Seller prepaid verification"});
  await expect(heading).toBeVisible();
  expect([billingRequests,crmRequests]).toEqual([1,0]);
  await crm.click();
  await expect(page.getByRole("alert")).toContainText("Merchant onboarding could not load");
  await billing.click();
  await expect(heading).toBeVisible();
  expect([billingRequests,crmRequests]).toEqual([1,1]);
  await crm.click();
  await page.getByRole("button", {name:"Reload portal"}).click();
  await summary.click();
  await crm.click();
  await expect(page.getByRole("heading", {name:"Merchant onboarding",exact:true})).toBeVisible();
});

test.describe('Admin task navigation', () => {
test.use({hasTouch:true});
for (const width of [320,390,768,1280]) {
  test('Admin task layout '+width, async ({ page }, info) => {
    await page.setViewportSize({width,height:844});
    await page.emulateMedia({reducedMotion:'reduce'});
    await page.goto('/admin');
    const nav = page.getByRole('navigation',{name:'Admin sections'});
    await expect(nav).toBeVisible();
    await expect(page.getByText('₹370.00',{exact:true}).first()).toBeVisible();
    await page.evaluate(()=>document.fonts.ready);
    await page.screenshot({path:info.outputPath('overview.png')});
    console.log(width,await nav.evaluate(n=>({bottom:n.getBoundingClientRect().bottom,overflow:document.documentElement.scrollWidth-innerWidth})));

    expect(await nav.evaluate(n=>n.getBoundingClientRect().bottom)).toBeLessThan(844);
    await expect(nav.locator('button')).toHaveCount(21);
    const summary = nav.locator('summary');
    await expect(summary).toHaveCount(4);
    for (const entry of await summary.all()) {
      await entry.press('Enter');
      await expect(nav.locator('details[open]')).toHaveCount(1);
      expect(await nav.locator('summary,button:visible').evaluateAll(nodes=>nodes.every(n=>n.getBoundingClientRect().height>=44))).toBeTruthy();
      expect(await page.evaluate(()=>document.documentElement.scrollWidth-innerWidth)).toBe(0);
    }
    await nav.getByRole('button',{name:'Documents'}).tap();
    await expect(page.getByRole('heading',{name:'Seller document review'})).toBeVisible();
    await expect(page.getByRole('heading',{name:'Documents',exact:true})).toBeFocused();
    await page.getByRole('button',{name:/All tasks/}).press('Enter');
    await expect(nav).toBeFocused();
    await nav.getByRole('button',{name:'Back to overview'}).press('Enter');
    await expect(page.getByRole('heading',{name:'Market demand & search trends',exact:true})).toBeFocused();
  });
}

test('Review queue stays actionable when overview metrics are unavailable', async ({page}) => {
  await page.setViewportSize({width:320,height:844});
  await page.route('**/admin/analytics/demand-trends', r=>r.fulfill({status:503,json:{}}));
  await page.route('**/admin/sellers/pending', r=>r.fulfill({json:[{sellerId:'fixture',storeName:'Test Store'}]}));
  await page.goto('/admin');
  const approvals=page.getByRole('button',{name:/Approvals.*1 seller/});
  await expect(approvals).toBeVisible();
  await expect(page.locator('header dl dd')).toHaveText(['—','—','—']);
  await approvals.tap();
  await expect(page.getByRole('heading',{name:'Approvals',exact:true})).toBeFocused();
});
});

test.describe('Disputes from payment review', () => {
  test.use({hasTouch:true});
  for (const width of [320,1280]) test('one complaint queue at '+width, async ({page},info) => {
    await page.setViewportSize({width,height:844});
    const calls:string[] = [];
    await page.route('**/admin/payment-destinations**', async route => {
      const request = route.request();
      const url = new URL(request.url());
      const part = url.pathname.split('/payment-destinations')[1];
      calls.push(request.method()+' '+part+url.search);
      if (request.method() !== 'GET') return route.abort();
      const seller = {sellerId:'S', storeName:'Shop'};
      if (!part) return route.fulfill({json:[{...seller,destinationId:'D',verificationStatus:'VERIFIED',active:1}]});
      if (part==='/cod-settings') return route.fulfill({json:[{...seller,codEnabled:1}]});
      if (part==='/order-issues') return route.fulfill({json:[{
        issueId:'ISSUE-1',orderId:'ORDER-1',sellerId:'S',status:'OPEN',description:'Synthetic complaint'
      }]});
      return route.fulfill({json:part.endsWith('history') ? [] : {threshold:7}});
    });
    await page.goto('/admin');
    await page.getByText('Finance & Seller Management',{exact:true}).click();
    await page.getByRole('button',{name:/Seller payment methods & UPI/}).click();
    await expect(page.getByRole('button',{name:/COD enabled/})).toBeEnabled();
    await expect(page.getByRole('button',{name:'Deactivate UPI'})).toBeEnabled();
    await page.screenshot({path:info.outputPath('payments.png'),fullPage:true});
    expect(calls).toEqual(['GET ?status=ALL','GET /cod-settings']);
    const link=page.getByRole('button',{name:'Open disputes'});
    expect((await link.boundingBox())!.height).toBeGreaterThanOrEqual(44);
    if(width===320) await link.tap();
    else await link.press('Enter');
    await expect(page.getByRole('heading',{name:'Disputes',exact:true})).toBeFocused();
    await expect(page.getByRole('spinbutton',{name:/Maximum unresolved complaints/})).toHaveValue('7');
    const article=page.getByRole('article').filter({hasText:'ISSUE-1'});
    await expect(article.getByRole('button',{name:'Resolve'})).toBeEnabled();
    await expect(article.getByRole('button',{name:'Mark in review'})).toBeEnabled();
    await expect(article.getByRole('button',{name:'Close'})).toBeEnabled();
    const reads=()=>calls.filter(c=>c.includes('/order-issues'));
    expect(reads()).toEqual(['GET /order-issues?status=ALL']);
    await page.getByRole('combobox',{name:'Status'}).selectOption('OPEN');
    await expect(article).toBeVisible();
    expect(reads()).toEqual(['GET /order-issues?status=ALL','GET /order-issues?status=OPEN']);
    expect(calls.every(call=>call.startsWith('GET '))).toBeTruthy();
    await page.screenshot({path:info.outputPath('disputes.png'),fullPage:true});
  });
});
