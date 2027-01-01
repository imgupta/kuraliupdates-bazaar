import React from 'react';
import {createRoot} from 'react-dom/client';
import {CheckoutModal} from '../../../src/features/buyer-cart-checkout/ui/CheckoutModal';
import {CartDrawer} from '../../../src/features/buyer-cart-checkout/ui/CartDrawer';
import {useOrderDeliveryOperations} from '../../../src/features/buyer-cart-checkout/hooks/useOrderDeliveryOperations';

import {useBuyerCommerceState} from '../../../src/context/useBuyerCommerceState';

function Fixture() {
  const [review, setReview] = React.useState(false);
  const discounts = location.search === '?discounts';
  const commerce = useBuyerCommerceState(
    [{id:'s', baseDeliveryFee:35, billDiscounts:[{minBillAmount:10,flatDiscount:4}]}] as unknown as Parameters<typeof useBuyerCommerceState>[0],
    [], () => {},
  );
  const cart = [{product:{sellerId:'s',id:'p',name:'Synthetic',sellerName:'Shop',sellerPrice:20,mrp:20,stock:10},quantity:1}];
  const state = {
    cart, isCartOpen:true, coupons:[],
    user:{email:'buyer@example.test',name:'Synthetic',phone:'9000000000',savedAddresses:[{id:'addr',latitude:30,longitude:76,addressLine1:'Fixture'}]},
    cartCalculations:{itemSubtotal:20,subtotal:20,finalTotal:55,deliveryFee:35,billDiscounts:[],billDiscount:0,totalBillDiscount:0,couponDiscount:0,freeDeliveryThreshold:499},
    showToast:()=>{}, setIsCartOpen:()=>{}, ...(discounts ? commerce : {}),
  };
  Object.assign(window,{fixture:{...state,...useOrderDeliveryOperations(state as unknown as Parameters<typeof useOrderDeliveryOperations>[0])}});
  return location.search==='?drawer' || (discounts && !review) ? <CartDrawer onProceedToCheckout={()=>setReview(true)}/> :
    <CheckoutModal onClose={()=>{}} items={location.search==='?buy' ? cart as unknown as React.ComponentProps<typeof CheckoutModal>['items'] : undefined}/>;
}
createRoot(document.getElementById('app')!).render(<Fixture/>);
