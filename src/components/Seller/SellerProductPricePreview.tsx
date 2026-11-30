import React from 'react';
import { getSellerProductDisplayPrice, type SellerPriceInput } from '../../features/seller/sellerProductFormPresentation';

type Props = {
  mrp: SellerPriceInput;
  sellerPrice: SellerPriceInput;
  additionalDiscountPercent: SellerPriceInput;
};

const money = (value: number) => '₹' + value.toLocaleString('en-IN', { maximumFractionDigits: 2 });

export const SellerProductPricePreview: React.FC<Props> = ({ mrp, sellerPrice, additionalDiscountPercent }) => {
  const listedPrice = Number(sellerPrice);
  const discount = Number(additionalDiscountPercent || 0);
  const displayPrice = getSellerProductDisplayPrice(sellerPrice, additionalDiscountPercent);
  const validPrice = Number.isFinite(listedPrice) && listedPrice > 0;
  const validDiscount = Number.isFinite(discount) && discount >= 0 && discount <= 100;

  return (
    <div className="rounded-xl border border-blue-200 bg-blue-50 p-3" aria-live="polite" aria-atomic="true">
      <p className="text-xs font-bold text-blue-950">Customer price preview</p>
      {validPrice && validDiscount ? (
        <div className="mt-1 flex flex-wrap items-baseline gap-2">
          <strong className="text-xl font-black tabular-nums text-slate-950">{money(displayPrice)}</strong>
          {Number(mrp) > displayPrice && <span className="text-xs text-slate-600 line-through">{money(Number(mrp))}</span>}
          {discount > 0 && <span className="text-xs font-bold text-emerald-800">{discount}% extra discount</span>}
        </div>
      ) : (
        <p className="mt-1 text-xs text-slate-700">Enter a selling price and a discount from 0% to 100% to preview the customer price.</p>
      )}
      <p className="mt-1 text-[11px] leading-relaxed text-slate-700">Preview only. The existing store price and discount rules are saved unchanged.</p>
    </div>
  );
};
