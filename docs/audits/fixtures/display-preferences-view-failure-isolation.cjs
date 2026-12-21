// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
"use strict";

// Neutral isolated fixture: publisher and synchronous fake views only.
// No store, browser, device, identifiers or network.
function appearanceDelivery() {
  const views=new Map();
  let delivering=false;
  return {
    addView(render){
      const token=Symbol();
      views.set(token,{render,seen:null});
      return ()=>views.delete(token);
    },
    show(input){
      if(delivering)throw Error("Nested presentation is not supported");
      const {theme,size,reducedMotion}=input;
      if(!["light","dark"].includes(theme)||!Number.isInteger(size)||
        size<80||size>200||typeof reducedMotion!=="boolean") throw TypeError("Invalid fixture");
      const frame=Object.freeze({theme,size,reducedMotion});
      const key=`${theme}/${size}/${reducedMotion}`;
      let shown=0,failed=0;
      delivering=true;
      try{
        for(const [token,view] of [...views]){
          if(!views.has(token)||view.seen===key) continue;
          try{
            view.render(frame);
            view.seen=key;
            shown++;
          }catch{failed++;}
        }
      }finally{delivering=false;}
      return {shown,failed};
    },
  };
}

if(require.main===module){
  const assert=require("node:assert/strict");
  const test=require("node:test");
  const first={theme:"light",size:120,reducedMotion:true};
  const next={theme:"dark",size:150,reducedMotion:true};

  test("a failed view does not block a healthy view, and only the failed view retries",()=>{
    const delivery=appearanceDelivery(), seen=[];
    let attempts=0;
    delivery.addView(()=>{if(++attempts===1)throw Error("synthetic render failure");});
    delivery.addView(frame=>seen.push(frame));
    assert.deepEqual(delivery.show(first),{shown:1,failed:1});
    assert.deepEqual(delivery.show(first),{shown:1,failed:0});
    assert.deepEqual(delivery.show(first),{shown:0,failed:0});
    assert.equal(attempts,2);
    assert.deepEqual(seen,[first]);
  });
  test("recovery receives the newest preference set instead of replaying the old one",()=>{
    const delivery=appearanceDelivery(), broken=[], healthy=[];
    delivery.addView(frame=>{broken.push(frame);if(frame.theme==="light")throw Error("old");});
    delivery.addView(frame=>healthy.push(frame));
    delivery.show(first);
    assert.deepEqual(delivery.show(next),{shown:2,failed:0});
    assert.deepEqual(broken,[first,next]);
    assert.deepEqual(healthy,[first,next]);
  });
  test("a renderer cannot change the snapshot seen by another renderer",()=>{
    const delivery=appearanceDelivery(), seen=[];
    delivery.addView(frame=>{frame.size=80;});
    delivery.addView(frame=>seen.push(frame));
    assert.deepEqual(delivery.show(first),{shown:1,failed:1});
    assert.deepEqual(seen,[first]);
    assert.equal(first.size,120);
  });
  test("closing a view during delivery does not notify it or block later views",()=>{
    const delivery=appearanceDelivery(), seen=[];
    delivery.addView(()=>close());
    const close=delivery.addView(()=>assert.fail("closed view was still called"));
    delivery.addView(frame=>seen.push(frame.theme));
    assert.deepEqual(delivery.show(first),{shown:2,failed:0});
    assert.deepEqual(seen,["light"]);
  });
}
