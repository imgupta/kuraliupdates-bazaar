import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';
import { getSellerProductDisplayPrice } from '../src/features/seller/sellerProductFormPresentation';

const read = (path: string) => readFileSync(new URL(path, import.meta.url), 'utf8');

test('seller preview uses the same displayed-price expression as buyer product cards', () => {
  const productCard = read('../src/features/buyer-catalogue/ui/ProductCard.tsx');
  const preview = read('../src/components/Seller/SellerProductPricePreview.tsx');
  assert.match(productCard, /Math\.round\(product\.sellerPrice \* \(1 - product\.additionalDiscountPercent \/ 100\)\)/);
  assert.match(preview, /getSellerProductDisplayPrice\(sellerPrice, additionalDiscountPercent\)/);
  assert.equal(getSellerProductDisplayPrice('95', '5'), 90);
  assert.equal(getSellerProductDisplayPrice(100, 0), 100);
  assert.equal(getSellerProductDisplayPrice(99.99, 10), 90);
});

test('seller product price preview is read-only and announces customer price changes', () => {
  const preview = read('../src/components/Seller/SellerProductPricePreview.tsx');
  assert.match(preview, /Customer price preview/);
  assert.match(preview, /aria-live="polite"/);
  assert.match(preview, /Preview only/);
  assert.doesNotMatch(preview, /sellerApi|fetch\(/);
});

test('seller product form groups identity, pricing and stock without changing the save payload', () => {
  const portal = read('../src/features/seller/SellerPortal.tsx');
  const form = read('../src/components/Seller/SellerProductFormWorkspace.tsx');
  assert.match(form, /1\. Product details/);
  assert.match(form, /2\. Selling price/);
  assert.match(form, /3\. Available stock/);
  assert.match(form, /<SellerProductPricePreview/);
  assert.match(portal, /title: form\.title\.trim\(\), category: form\.category, description: form\.description\.trim\(\)/);
  assert.match(portal, /imageUrl: form\.image\.trim\(\) \|\| null, mrp, sellerPrice: price/);
  assert.match(portal, /additionalDiscountPercent: discount, stock: Math\.floor\(stock\), unit: form\.unit\.trim\(\) \|\| '1 pc'/);
  assert.match(portal, /tags: \['Kurali', form\.category\], isFeatured: false/);
});

test('existing seller product validation and approval restrictions remain in place', () => {
  const portal = read('../src/features/seller/SellerPortal.tsx');
  assert.match(portal, /if \(!form\.title\.trim\(\) \|\| !Number\.isFinite\(mrp\) \|\| !Number\.isFinite\(price\) \|\| mrp <= 0 \|\| price <= 0\)/);
  assert.match(portal, /if \(price > mrp\)/);
  assert.match(portal, /if \(discount < 0 \|\| discount > 100 \|\| stock < 0\)/);
  const form = read('../src/components/Seller/SellerProductFormWorkspace.tsx');
  assert.match(form, /disabled=\{!isApproved\}/);
});

test('seller product form keeps accessible field labels and mobile touch targets', () => {
  const form = read('../src/components/Seller/SellerProductFormWorkspace.tsx');
  assert.match(form, /aria-describedby="seller-product-stock-help"/);
  assert.match(form, /min-h-11 w-full min-w-0 rounded-xl border border-slate-300/);
  assert.match(form, /min-h-11 min-w-0 flex-1 rounded-xl/);
});
