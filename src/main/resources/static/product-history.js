const el=s=>document.querySelector(s);
const id=new URLSearchParams(location.search).get('productId');
const money=n=>n==null?'Not recorded':'₹'+Number(n).toLocaleString('en-IN',{minimumFractionDigits:2,maximumFractionDigits:2});
const qty=n=>Number(n||0).toLocaleString('en-IN',{maximumFractionDigits:3});
let history=null;
function cell(row,value){const td=document.createElement('td');td.textContent=value??'—';row.append(td)}
function render(){
  const from=el('#fromDate').value,to=el('#toDate').value,type=el('#movementType').value,body=el('#movements');body.replaceChildren();
  if(from&&to&&from>to){el('#status').textContent='The end date must be on or after the start date.';el('#purchased').textContent='—';el('#sold').textContent='—';return}
  const selected=history.movements.filter(m=>(!from||(m.date&&m.date>=from))&&(!to||(m.date&&m.date<=to))&&(!type||m.type===type));
  let inThousandths=0,outThousandths=0,missingPurchase=false,missingSale=false;
  for(const m of selected){
    const row=document.createElement('tr'),purchase=m.type==='PURCHASE',sale=m.type==='SALE';
    cell(row,m.date?m.date.split('-').reverse().join('/'):'Not recorded');cell(row,purchase?'Purchase':sale?'Sale / dispatch':(m.type||'Unknown'));
    cell(row,m.party||'Not recorded');cell(row,m.orderId?'Order #'+m.orderId:m.purchaseBillId?'Purchase #'+m.purchaseBillId:'—');
    cell(row,purchase?(m.quantity==null?'Not recorded':qty(m.quantity)):'—');cell(row,sale?(m.quantity==null?'Not recorded':qty(m.quantity)):'—');cell(row,money(m.unitPrice));cell(row,m.recordedBy||'Not recorded');body.append(row);
    if(purchase){if(m.quantity==null)missingPurchase=true;else inThousandths+=Math.round(Number(m.quantity)*1000)}if(sale){if(m.quantity==null)missingSale=true;else outThousandths+=Math.round(Number(m.quantity)*1000)}
  }
  const unit=history.unit||'units';el('#purchased').textContent=missingPurchase?'Incomplete records':qty(inThousandths/1000)+' '+unit;el('#sold').textContent=missingSale?'Incomplete records':qty(outThousandths/1000)+' '+unit;
  el('#status').textContent=selected.length?selected.length+' movement'+(selected.length===1?'':'s'):'No movements match the selected filters.';
}
async function load(){
  if(!/^\d+$/.test(id||''))throw Error('Choose a product from the Products page.');
  const response=await fetch('/api/products/'+encodeURIComponent(id)+'/history');if(!response.ok)throw Error(response.status===403?'Stock Report access is required to view product history.':'Unable to load product history.');
  history=await response.json();el('#productName').textContent=history.name;el('#productDescription').textContent=[history.category||'Uncategorised',history.unit||'Unit not recorded'].join(' · ');
  el('#currentStock').textContent=qty(history.stock)+' '+(history.unit||'units');render();
}
for(const name of ['#fromDate','#toDate','#movementType'])el(name).addEventListener('change',()=>{if(history)render()});
load().catch(error=>{el('#productDescription').textContent='';el('#status').textContent=error.message});
