const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
class Element {
  constructor(tag='div'){this.tag=tag;this.children=[];this.value='';this.textContent='';this.listeners={};}
  append(...nodes){this.children.push(...nodes)}
  replaceChildren(...nodes){this.children=[...nodes]}
  addEventListener(name,fn){this.listeners[name]=fn}
}
function documentFor(ids){
  const fields=Object.fromEntries(ids.map(id=>[id,new Element()]));
  return {fields,document:{querySelector:s=>fields[s],createElement:tag=>new Element(tag)}};
}
function customerLedger(){
  const {fields,document}=documentFor(['#year','#month','#history','#purchases','#payments','#status']);
  const source=fs.readFileSync('src/main/resources/static/customer-account.js','utf8').split('async function json')[0];
  const fixtures=[{type:'purchase',date:'2026-12-25',orderId:10,details:'Tea',amount:1200,person:'seller'},{type:'payment',date:'2026-12-26',orderId:10,receiptId:3,details:'CASH',amount:500,person:'collector'}];
  vm.runInNewContext(source+'\nevents=fixtures;render();',{document,location:{search:'?customerId=1'},URLSearchParams,Number,Date,fixtures});
  const rows=fields['#history'].children;assert.equal(rows.length,2);assert.equal(rows[0].children[4].textContent,'₹1,200.00');assert.equal(rows[0].children[5].textContent,'—');assert.equal(rows[1].children[4].textContent,'—');assert.equal(rows[1].children[5].textContent,'₹500.00');
  assert.equal(fields['#purchases'].textContent,'₹1,200.00');assert.equal(fields['#payments'].textContent,'₹500.00');
}
async function productLedger(){
  const {fields,document}=documentFor(['#productName','#productDescription','#currentStock','#purchased','#sold','#fromDate','#toDate','#movementType','#movements','#status']);
  const history={name:'Tea',category:'Tea powder',unit:'1 kg',stock:7,movements:[{type:'SALE',date:'2026-12-02',party:'Customer',quantity:3,unitPrice:20,orderId:7,recordedBy:'seller'},{type:'PURCHASE',date:'2026-12-01',party:'Supplier',quantity:10,unitPrice:12.5,recordedBy:'buyer'}]};
  const context={document,location:{search:'?productId=2'},URLSearchParams,Number,fetch:async()=>({ok:true,json:async()=>history})};
  vm.runInNewContext(fs.readFileSync('src/main/resources/static/product-history.js','utf8'),context);await new Promise(resolve=>setImmediate(resolve));await new Promise(resolve=>setImmediate(resolve));
  assert.equal(fields['#currentStock'].textContent,'7 1 kg');assert.equal(fields['#purchased'].textContent,'10 1 kg');assert.equal(fields['#sold'].textContent,'3 1 kg');assert.equal(fields['#movements'].children.length,2);
  assert.equal(fields['#movements'].children[0].children[2].textContent,'Customer');assert.equal(fields['#movements'].children[1].children[2].textContent,'Supplier');
  fields['#movementType'].value='SALE';fields['#movementType'].listeners.change();assert.equal(fields['#movements'].children.length,1);assert.equal(fields['#sold'].textContent,'3 1 kg');
  history.movements[0].quantity=null;fields['#movementType'].listeners.change();assert.equal(fields['#sold'].textContent,'Incomplete records');assert.equal(fields['#movements'].children[0].children[5].textContent,'Not recorded');
  fields['#fromDate'].value='2026-12-03';fields['#toDate'].value='2026-12-01';fields['#fromDate'].listeners.change();assert.match(fields['#status'].textContent,/end date/);
}
(async()=>{customerLedger();await productLedger();console.log('Customer sales/receipt columns and product stock history passed.');})().catch(error=>{console.error(error);process.exitCode=1});
