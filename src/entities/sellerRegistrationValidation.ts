export type SellerRegistrationStep = 1 | 2 | 3 | 4;
export type SellerBusinessType = 'INDIVIDUAL' | 'PROPRIETORSHIP' | 'PARTNERSHIP' | 'COMPANY';

export type SellerRegistrationValidationInput = {
  step: SellerRegistrationStep;
  name: string;
  email: string;
  phone: string;
  storeName: string;
  category: string;
  businessType: SellerBusinessType;
  registeredBusinessName: string;
  streetLocality: string;
  pinCode: string;
  locationSelected: boolean;
  gstNumber: string;
  gstCertificatePresent: boolean;
  fssaiNumber: string;
  fssaiCertificatePresent: boolean;
  shopFrontPhotoPresent: boolean;
  agreementAccepted: boolean;
};

/** Validate one wizard step without coupling domain rules to React state or browser controls. */
export const validateSellerRegistrationStep = (input: SellerRegistrationValidationInput): true => {
  const { step } = input;
  if (step === 1) {
    if (!input.name.trim()) throw new Error('Enter the owner or authorised representative name');
    if (!/^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$/.test(input.email.trim())) throw new Error('Enter a valid email address');
    if (!/^\\d{10}$/.test(input.phone.replace(/\\D/g, ''))) throw new Error('Enter a valid 10-digit mobile number');
  }
  if (step === 2) {
    if (!input.storeName.trim()) throw new Error('Enter your shop name');
    if (!input.category) throw new Error('Select a business category');
    if (input.businessType !== 'INDIVIDUAL' && !input.registeredBusinessName.trim()) {
      throw new Error('Enter the registered legal business name');
    }
  }
  if (step === 3) {
    if (!input.streetLocality.trim()) throw new Error('Enter your shop street or locality');
    if (!/^\\d{6}$/.test(input.pinCode.trim())) throw new Error('Enter a valid 6-digit PIN code');
    if (!input.locationSelected) throw new Error('Pin your actual shop location on the map');
  }
  if (step === 4) {
    const gstNumber = input.gstNumber.trim();
    const fssaiNumber = input.fssaiNumber.trim();
    if (gstNumber && !input.gstCertificatePresent) throw new Error('Upload the GST certificate when providing a GSTIN');
    if (gstNumber && !/^\\d{2}[A-Z]{5}\\d{4}[A-Z][A-Z0-9]Z[A-Z0-9]$/.test(gstNumber.toUpperCase())) {
      throw new Error('Enter a valid GSTIN format');
    }
    if (fssaiNumber && !/^\\d{14}$/.test(fssaiNumber)) throw new Error('FSSAI number must contain 14 digits');
    if (fssaiNumber && !input.fssaiCertificatePresent) {
      throw new Error('Upload the FSSAI certificate when providing an FSSAI number');
    }
    if (!input.shopFrontPhotoPresent) throw new Error('Upload a shop-front photograph');
    if (!input.agreementAccepted) throw new Error('Accept the seller agreement to continue');
  }
  return true;
};
