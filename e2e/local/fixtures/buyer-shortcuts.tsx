import React, {useState} from 'react';
import {createRoot} from 'react-dom/client';
import {BuyerPortal} from '../../../src/features/buyer/BuyerPortal';
import {useBuyerCommerceState} from '../../../src/context/useBuyerCommerceState';
import '../../../src/index.css';

const products = ['Milk','Paneer'].map((title,i)=>({
  id:String(i),title,category:'Dairy',sellerName:'Market',sellerId:'s',
  sellerLocality:'Kurali',sellerDistanceKm:1,sellerRating:4,description:'',
  image:'data:image/svg+xml,<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 80 80"><path fill="teal" d="M24 24h32v44H24z"/><path fill="orange" d="M24 24l8-12h16l8 12z"/></svg>',mrp:1200,sellerPrice:1100,additionalDiscountPercent:0,stock:i ? 0 : 2,unit:'1 kg',tags:[],
}));
function Fixture(){
  const [searchQuery,setSearchQuery]=useState('');
  const [selectedCategory,setSelectedCategory]=useState('All Categories');
  const [isCartOpen,setIsCartOpen]=useState(false);
  const commerce=useBuyerCommerceState([],[],()=>{});
  Object.assign(window,{buyerFixture:{...commerce,products,coupons:[],isCartOpen,setIsCartOpen,
    selectedCityLocality:'All Localities (Kurali City)',user:{email:'buyer@example.test'},
    orders:[{id:'SYNTHETIC',buyerEmail:'buyer@example.test',status:'placed',items:[]}],showToast:()=>{}}});
  return <BuyerPortal {...{searchQuery,setSearchQuery,selectedCategory,setSelectedCategory}}/>;
}
createRoot(document.getElementById('root')!).render(<Fixture/>);
