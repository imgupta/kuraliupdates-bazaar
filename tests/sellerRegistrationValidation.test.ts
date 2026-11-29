import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  validateSellerRegistrationStep,
  type SellerRegistrationValidationInput,
} from '../src/entities/sellerRegistrationValidation.ts';

const valid: SellerRegistrationValidationInput = {
  step: 1,
  name: 'Shop Owner',
  email: 'owner@example.in',
  phone: '9876543210',
  storeName: 'Kurali General Store',
  category: 'Grocery',
  businessType: 'INDIVIDUAL',
  registeredBusinessName: '',
  streetLocality: 'Main Bazaar',
  pinCode: '140103',
  locationSelected: true,
  gstNumber: '',
  gstCertificatePresent: false,
  fssaiNumber: '',
  fssaiCertificatePresent: false,
  shopFrontPhotoPresent: true,
  agreementAccepted: true,
};

const withStep = (step: 1 | 2 | 3 | 4, overrides: Partial<SellerRegistrationValidationInput> = {}) =>
  validateSellerRegistrationStep({ ...valid, step, ...overrides });

test('seller registration validates owner identity and normalized phone digits', () => {
  assert.equal(withStep(1), true);
  assert.throws(() => withStep(1, { name: ' ' }), /Enter the owner or authorised representative name/);
  assert.throws(() => withStep(1, { email: 'not-an-email' }), /Enter a valid email address/);
  assert.throws(() => withStep(1, { phone: '+91 98765' }), /Enter a valid 10-digit mobile number/);
  assert.equal(withStep(1, { phone: '+91 98765 43210' }), true);
});

test('seller registration requires legal name only for non-individual businesses', () => {
  assert.equal(withStep(2), true);
  assert.throws(() => withStep(2, { storeName: ' ' }), /Enter your shop name/);
  assert.throws(() => withStep(2, { category: '' }), /Select a business category/);
  assert.throws(() => withStep(2, { businessType: 'COMPANY' }), /Enter the registered legal business name/);
  assert.equal(withStep(2, { businessType: 'PARTNERSHIP', registeredBusinessName: 'Example Partners' }), true);
});

test('seller registration requires a valid shop address, PIN and map pin', () => {
  assert.equal(withStep(3), true);
  assert.throws(() => withStep(3, { streetLocality: '' }), /Enter your shop street or locality/);
  assert.throws(() => withStep(3, { pinCode: '12345' }), /Enter a valid 6-digit PIN code/);
  assert.throws(() => withStep(3, { locationSelected: false }), /Pin your actual shop location on the map/);
});

test('seller registration validates GST and FSSAI evidence and agreement', () => {
  assert.equal(withStep(4), true);
  assert.throws(() => withStep(4, { gstNumber: '03ABCDE1234F1Z5' }), /Upload the GST certificate/);
  assert.throws(() => withStep(4, { gstNumber: 'invalid', gstCertificatePresent: true }), /Enter a valid GSTIN format/);
  assert.throws(() => withStep(4, { fssaiNumber: '123' }), /FSSAI number must contain 14 digits/);
  assert.throws(() => withStep(4, { fssaiNumber: '12345678901234' }), /Upload the FSSAI certificate/);
  assert.throws(() => withStep(4, { shopFrontPhotoPresent: false }), /Upload a shop-front photograph/);
  assert.throws(() => withStep(4, { agreementAccepted: false }), /Accept the seller agreement/);
});
