const assert=require('node:assert/strict');
const fs=require('node:fs');
const vm=require('node:vm');

class Element {
  constructor(tag){this.tag=tag;this.children=[];this.hidden=false;this.disabled=false;this.classList={toggle(){}};}
  append(...items){this.children.push(...items)}
  addEventListener(){}
}
async function render(paymentMethod,lineman=false){
  const doc=new Element('main'),status=new Element('p'),print=new Element('button'),width=new Element('select');
  const payment={id:42,orderId:10,customerName:'Test customer',townName:'Test town',amount:125,paymentMethod,receivedBy:'test user',receivedAt:'2026-12-25T10:00:00'};
  const document={body:{dataset:{document:'receipt'}},querySelector:s=>({'#document':doc,'#status':status,'#print':print,'#width':width})[s],createElement:tag=>new Element(tag)};
  const context={document,location:{search:lineman?'?linemanReceiptId=42':'?receiptId=42'},URLSearchParams,Date,Number,window:{print(){}},fetch:async()=>({ok:true,json:async()=>lineman?payment:[payment]})};
  vm.runInNewContext(fs.readFileSync('src/main/resources/static/print-doc.js','utf8'),context);
  await new Promise(resolve=>setImmediate(resolve));await new Promise(resolve=>setImmediate(resolve));
  assert.equal(status.textContent,'');assert.equal(doc.hidden,false);assert.equal(print.disabled,false);
  const nodes=[];function collect(node){nodes.push(node);for(const child of node.children)collect(child)}collect(doc);
  assert(!nodes.some(n=>n.src==='/upi-qr.jpg'||n.className==='qr'));
  assert(nodes.some(n=>n.textContent==='Payment mode'));assert(nodes.some(n=>n.textContent===paymentMethod));
  assert(nodes.some(n=>n.textContent==='Entered by'));assert(nodes.some(n=>n.textContent==='Date & time'));
}
(async()=>{await render('UPI');await render('CASH');await render('UPI',true);console.log('Receipt rendering passed for UPI, cash and lineman receipts.');})().catch(error=>{console.error(error);process.exitCode=1});
