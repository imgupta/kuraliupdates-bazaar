import test from 'node:test';
import assert from 'node:assert/strict';
import { toBuyerOrderGroupViewModels } from '../src/features/buyer-orders/model/orderGroupViewModel';
import type { Order, OrderStatus } from '../src/types';
const makeOrder = (id:string,status:OrderStatus,overrides:Partial<Order>={}):Order => ({
 id,buyerName:'Synthetic Buyer',buyerPhone:'0000000000',buyerEmail:'buyer@example.test',deliveryAddress:'Synthetic address',deliveryLocality:'Kurali',items:[],sellerId:'S-'+id,sellerName:'Store '+id,sellerLocality:'Kurali',subtotal:200,billDiscountAmount:0,couponDiscountAmount:0,deliveryFee:0,isFreeDelivery:true,totalAmount:200,paymentMethod:'COD',paymentStatus:'pending_cod',status,placedAt:'2026-12-01T10:00:00',deliveryOtp:'',distanceKm:1,statusUpdates:[],...overrides,
});
test('retains each seller suborder state and amount inside one buyer checkout group',()=>{
 const groups=toBuyerOrderGroupViewModels([makeOrder('A','cancelled',{checkoutGroupId:'CHK-1',totalAmount:100}),makeOrder('B','out_for_delivery',{checkoutGroupId:'CHK-1',paymentStatus:'paid',totalAmount:300})]);
 assert.equal(groups.length,1);assert.equal(groups[0].isMultiSeller,true);assert.equal(groups[0].sellerOrders.length,2);assert.equal(groups[0].sellerOrders[0].status,'cancelled');assert.equal(groups[0].sellerOrders[1].status,'out_for_delivery');assert.equal(groups[0].paymentStatus,'mixed');assert.equal(groups[0].totalAmount,400);
});
test('keeps store-pickup and standalone orders as separate groups',()=>{
 const groups=toBuyerOrderGroupViewModels([makeOrder('P','ready_for_pickup',{checkoutGroupId:'CHK-P',fulfilmentMode:'STORE_PICKUP'}),makeOrder('U','placed',{checkoutGroupId:undefined})]);
 assert.equal(groups.length,2);assert.equal(groups.some(group=>group.sellerOrders.some(item=>item.fulfilmentMode==='STORE_PICKUP')),true);
});
