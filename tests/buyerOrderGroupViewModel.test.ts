import test from 'node:test';
import assert from 'node:assert/strict';
import { toBuyerOrderGroupViewModels, toSellerOrderViewModel, canCancelBuyerOrderGroup } from '../src/features/buyer-orders/model/orderGroupViewModel';
import { groupCheckoutOrders } from '../src/entities/orderGrouping';
import type { Order, OrderStatus } from '../src/types';
const makeOrder = (id:string,status:OrderStatus,overrides:Partial<Order>={}):Order => ({
 id,buyerName:'Synthetic Buyer',buyerPhone:'0000000000',buyerEmail:'buyer@example.test',deliveryAddress:'Synthetic address',deliveryLocality:'Kurali',items:[],sellerId:'S-'+id,sellerName:'Store '+id,sellerLocality:'Kurali',subtotal:200,billDiscountAmount:0,couponDiscountAmount:0,deliveryFee:0,isFreeDelivery:true,totalAmount:200,paymentMethod:'COD',paymentStatus:'pending_cod',status,placedAt:'2026-12-01T10:00:00',deliveryOtp:'',distanceKm:1,statusUpdates:[],...overrides,
});
test('retains each seller suborder state and amount inside one buyer checkout group',()=>{
 const groups=toBuyerOrderGroupViewModels([makeOrder('A','cancelled',{checkoutGroupId:'CHK-1',totalAmount:100}),makeOrder('B','out_for_delivery',{checkoutGroupId:'CHK-1',paymentStatus:'paid',totalAmount:300})]);
 assert.equal(groups.length,1);assert.equal(groups[0].isMultiSeller,true);assert.equal(groups[0].sellerOrders.length,2);assert.equal(groups[0].sellerOrders[0].status,'cancelled');assert.equal(groups[0].sellerOrders[1].status,'out_for_delivery');assert.equal(groups[0].paymentStatus,'mixed');assert.equal(groups[0].totalAmount,400);\n assert.equal(groups[0].revisedPayableTotal,280);\n assert.equal(groups[0].cancelledOrderTotal,120);assert.equal(groups[0].originalTotalAmount,400);assert.equal(groups[0].cancelledOrderTotal,100);assert.equal(groups[0].revisedPayableTotal,300);
});
test('preserves stored checkout snapshots when one seller order is cancelled',()=>{
 const groups=toBuyerOrderGroupViewModels([
  makeOrder('CANCELLED','cancelled',{checkoutGroupId:'CHK-SNAPSHOT',subtotal:100,deliveryFee:20,totalAmount:120}),
  makeOrder('ACTIVE','accepted_by_seller',{checkoutGroupId:'CHK-SNAPSHOT',subtotal:200,deliveryFee:40,totalAmount:240}),
 ]);
 assert.equal(groups.length,1);
 assert.equal(groups[0].totalAmount,360);\n assert.equal(groups[0].originalTotalAmount,360);\n assert.equal(groups[0].cancelledOrderTotal,120);\n assert.equal(groups[0].revisedPayableTotal,240);
 assert.equal(groups[0].sellerOrders[0].totalAmount,120);
 assert.equal(groups[0].sellerOrders[1].totalAmount,240);
});

test('preserves stored checkout snapshots when every seller order is cancelled',()=>{
 const group=toBuyerOrderGroupViewModels([
  makeOrder('C1','cancelled',{checkoutGroupId:'CHK-ALL-CANCELLED',totalAmount:120}),
  makeOrder('C2','cancelled',{checkoutGroupId:'CHK-ALL-CANCELLED',totalAmount:80}),
 ])[0];
 assert.equal(group.totalAmount,200);\n assert.equal(group.originalTotalAmount,200);\n assert.equal(group.cancelledOrderTotal,200);\n assert.equal(group.revisedPayableTotal,0);
});

test('keeps store-pickup and standalone orders as separate groups',()=>{
 const groups=toBuyerOrderGroupViewModels([makeOrder('P','ready_for_pickup',{checkoutGroupId:'CHK-P',fulfilmentMode:'STORE_PICKUP'}),makeOrder('U','placed',{checkoutGroupId:undefined})]);
 assert.equal(groups.length,2);assert.equal(groups.some(group=>group.sellerOrders.some(item=>item.fulfilmentMode==='STORE_PICKUP')),true);
});

test('normalizes AppContext orders that are already grouped without collapsing seller rows',()=>{
 const raw=[makeOrder('A','cancelled',{checkoutGroupId:'CHK-2',totalAmount:120}),makeOrder('B','out_for_delivery',{checkoutGroupId:'CHK-2',paymentStatus:'paid',totalAmount:280})];
 const alreadyGrouped=groupCheckoutOrders(raw);
 const groups=toBuyerOrderGroupViewModels(alreadyGrouped);
 assert.equal(groups.length,1);
 assert.equal(groups[0].sellerOrders.length,2);
 assert.deepEqual(groups[0].sellerOrders.map(item=>item.orderId),['A','B']);
 assert.equal(groups[0].totalAmount,400);
 assert.equal(groups[0].itemCount,0);
});
test('seller order cards share the same seller-suborder status and amount projection',()=>{
 const view=toSellerOrderViewModel({id:42,sellerName:'Your store',status:'ACCEPTED_BY_SELLER',paymentStatus:'CONFIRMED',fulfilmentMode:'STORE_PICKUP',items:[{quantity:2},{quantity:3}],totalAmount:'155.50'});
 assert.equal(view.orderId,'42');assert.equal(view.status,'ACCEPTED_BY_SELLER');assert.equal(view.paymentStatus,'CONFIRMED');assert.equal(view.fulfilmentMode,'STORE_PICKUP');assert.equal(view.itemCount,5);assert.equal(view.totalAmount,155.5);
});

test('allows cancellation for a single eligible order and an all-eligible multi-seller checkout',()=>{
 const single=toBuyerOrderGroupViewModels([makeOrder('ONE','placed')])[0];
 const group=toBuyerOrderGroupViewModels([makeOrder('A','placed',{checkoutGroupId:'CHK-C',paymentStatus:'pending_cod'}),makeOrder('B','accepted_by_seller',{checkoutGroupId:'CHK-C',paymentStatus:'pending_cod'})])[0];
 assert.equal(canCancelBuyerOrderGroup(single),true);
 assert.equal(canCancelBuyerOrderGroup(group),true);
});
test('blocks checkout-wide cancellation when any remaining seller order is fulfilled or paid',()=>{
 const fulfilled=toBuyerOrderGroupViewModels([makeOrder('A','placed',{checkoutGroupId:'CHK-F'}),makeOrder('B','ready_for_pickup',{checkoutGroupId:'CHK-F'})])[0];
 const paid=toBuyerOrderGroupViewModels([makeOrder('A','placed',{checkoutGroupId:'CHK-P'}),makeOrder('B','accepted_by_seller',{checkoutGroupId:'CHK-P',paymentStatus:'paid'})])[0];
 const cancelledSibling=toBuyerOrderGroupViewModels([makeOrder('A','cancelled',{checkoutGroupId:'CHK-M'}),makeOrder('B','out_for_delivery',{checkoutGroupId:'CHK-M'})])[0];
 const cancelledThenEligible=toBuyerOrderGroupViewModels([makeOrder('A','cancelled',{checkoutGroupId:'CHK-OK'}),makeOrder('B','placed',{checkoutGroupId:'CHK-OK'})])[0];
 assert.equal(canCancelBuyerOrderGroup(fulfilled),false);
 assert.equal(canCancelBuyerOrderGroup(paid),false);
 const assigned=toBuyerOrderGroupViewModels([makeOrder('A','accepted_by_seller',{deliveryAgentId:'R-1'})])[0];assert.equal(canCancelBuyerOrderGroup(assigned),false);
 const batched=toBuyerOrderGroupViewModels([makeOrder('B','accepted_by_seller',{combinedDeliveryBatchId:'BATCH-1'})])[0];assert.equal(canCancelBuyerOrderGroup(batched),false);
 assert.equal(canCancelBuyerOrderGroup(cancelledSibling),false);
 assert.equal(canCancelBuyerOrderGroup(cancelledThenEligible),true);
});

test('multi-store pickup checkout keeps every seller order independently visible',()=>{
 const groups=toBuyerOrderGroupViewModels([
  makeOrder('P1','ready_for_pickup',{checkoutGroupId:'CHK-PICKUP',fulfilmentMode:'STORE_PICKUP',totalAmount:90}),
  makeOrder('P2','placed',{checkoutGroupId:'CHK-PICKUP',fulfilmentMode:'STORE_PICKUP',totalAmount:110}),
 ]);
 assert.equal(groups.length,2);
 assert.deepEqual(groups.map(group=>group.sellerOrders[0].orderId),['P1','P2']);
 assert.equal(groups.reduce((sum,group)=>sum+group.totalAmount,0),200);\n assert.equal(groups.reduce((sum,group)=>sum+group.revisedPayableTotal,0),200);
 assert.equal(groups[0].cancellationEligible,false);assert.equal(groups[1].cancellationEligible,false);
 const allEligible=toBuyerOrderGroupViewModels([makeOrder('P3','placed',{checkoutGroupId:'CHK-PICKUP-OK',fulfilmentMode:'STORE_PICKUP'}),makeOrder('P4','accepted_by_seller',{checkoutGroupId:'CHK-PICKUP-OK',fulfilmentMode:'STORE_PICKUP'})]);
 assert.equal(allEligible[0].cancellationEligible,true);assert.equal(allEligible[1].cancellationEligible,true);
});

test('revised payable retains each active seller delivery-fee snapshot without reallocating cancelled fees',()=>{
 const group=toBuyerOrderGroupViewModels([
  makeOrder('CANCELLED','cancelled',{checkoutGroupId:'CHK-FEE',subtotal:100,deliveryFee:20,totalAmount:120}),
  makeOrder('ACTIVE','accepted_by_seller',{checkoutGroupId:'CHK-FEE',subtotal:200,deliveryFee:40,totalAmount:240}),
  makeOrder('ACTIVE-2','placed',{checkoutGroupId:'CHK-FEE',subtotal:50,deliveryFee:10,totalAmount:60}),
 ])[0];
 assert.equal(group.originalTotalAmount,420);
 assert.equal(group.cancelledOrderTotal,120);
 assert.equal(group.revisedPayableTotal,300);
 assert.equal(group.sellerOrders.find(order=>order.orderId==='ACTIVE')?.totalAmount,240);
 assert.equal(group.sellerOrders.find(order=>order.orderId==='ACTIVE-2')?.totalAmount,60);
});

test('revised payable treats cancelled and canceled status spellings consistently',()=>{
 const group=toBuyerOrderGroupViewModels([
  makeOrder('C1','canceled',{checkoutGroupId:'CHK-CANCELED',totalAmount:75}),
  makeOrder('A1','placed',{checkoutGroupId:'CHK-CANCELED',totalAmount:125}),
 ])[0];
 assert.equal(group.cancelledOrderTotal,75);
 assert.equal(group.revisedPayableTotal,125);
});
