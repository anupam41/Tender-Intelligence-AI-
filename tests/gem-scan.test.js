const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const test = require('node:test');
const script = fs.readFileSync('app/src/main/assets/gem-scan.js', 'utf8');

function portal() {
  const rect = {width:120,height:28,left:0,right:120,top:0};
  class Input { set value(v){this.text=v;} get value(){return this.text;} }
  const input = Object.assign(new Input(),{id:'searchBid',type:'text',blur(){},dispatchEvent(){},closest(){},getBoundingClientRect:()=>rect});
  const button={innerText:'Search',getAttribute:()=>'',closest(){},getBoundingClientRect:()=>({...rect,left:125}),click(){}};
  const next={...button,innerText:'→',getAttribute:k=>k==='aria-label'?'Next page':''};
  let nodes=[],callback;
  const document={body:{innerText:'Loading'},querySelectorAll(selector){
    if(selector==='input')return [input];
    if(selector.includes('strong'))return nodes;
    return [button,next];
  }};
  const window={jQuery:()=>({on:(event,handler)=>callback=handler})};
  vm.runInNewContext(script,{window,document,URL,URLSearchParams,HTMLInputElement:Input,Event:class {}});
  return {scan:window.tenderRadar,document,
    rows(ids){document.body.innerText='Bids';nodes=ids.map(id=>({children:[],textContent:id,
      innerText:id+'\nItem: SWAS Cooler\nEnd Date: 20-12-2027 3:00 PM',querySelectorAll:()=>[]}));},
    response(term,page,docs){callback(null,{status:200,responseJSON:{code:200,response:{response:{docs:docs.map(b_bid_number=>({b_bid_number}))}}}},
      {url:'/all-bids-data',data:'payload='+encodeURIComponent(JSON.stringify({page,param:{searchBid:term}}))});}
  };
}
test('slow, empty and stale query responses remain distinct',()=>{
  const p=portal();assert.equal(p.scan.search('Gas cooler'),'ok');
  assert.equal(p.scan.read().state,'loading');
  p.response('Tank',1,[]);assert.equal(p.scan.read().state,'loading');
  p.response('Gas cooler',1,[]);assert.equal(p.scan.read().state,'empty');
});
test('distinct fifth bid, accessible next control and stale DOM',()=>{
  const p=portal();const ids=[1,2,3,4,5].map(n=>'GEM/2027/B/'+n);
  p.scan.search('SWAS cooler');p.rows(ids);p.response('SWAS cooler',1,ids);
  const first=p.scan.read();assert.equal(first.items.length,5);assert.equal(first.hasNext,true);
  assert.equal(p.scan.next(),true);assert.equal(p.scan.read().state,'loading');
  const changed=[...ids.slice(0,4),'GEM/2027/B/6'];p.response('SWAS cooler',2,changed);
  assert.equal(p.scan.read().state,'loading');
  p.rows(changed);assert.notEqual(first.signature,p.scan.read().signature);
});
