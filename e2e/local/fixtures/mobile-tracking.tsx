import React from 'react';
import {createRoot} from 'react-dom/client';
import {Header} from '../../../src/components/Header';
import {LiveOrderMap} from '../../../src/components/shared/LiveOrderMap';
import '../../../src/index.css';

function Demo(){
  const [tick,move]=React.useState(0);
  return <>
    <Header searchQuery="" setSearchQuery={()=>{}} selectedCategory="" setSelectedCategory={()=>{}}/>
    <LiveOrderMap orderId="fixture" trackingSnapshot={{
      success:true,orderId:tick===3?'other':'fixture',status:'PICKED_UP',sellerLatitude:30,sellerLongitude:76,
      buyerLatitude:30.01,buyerLongitude:76.01,
      agentLatitude:tick===2?null:30.002+tick*.002,agentLongitude:76.005,
      agentLocationUpdatedAt:tick===4?'2026-01-01T12:00:00':new Date(Date.now()-65000).toISOString(),
    }}/>
    <button onClick={()=>move(n=>n+1)}>Next sample</button>
  </>;
}
createRoot(document.getElementById('root')!).render(<Demo/>);
