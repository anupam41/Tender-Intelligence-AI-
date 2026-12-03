// Runs in the official listing page. Only reads publicly displayed listings.
(() => {
  if (window.tenderRadar) return;
  const bidPattern = /GEM\/20\d{2}\/B\/\d+/i;
  const findAll = selector => Array.from(document.querySelectorAll(selector));
  const shown = el => el.getBoundingClientRect().width > 0 && el.getBoundingClientRect().height > 0;
  const enabled = el => !el.disabled && !el.closest('.disabled,[disabled],[aria-disabled="true"]');
  const allowed = href => {
    try { const url = new URL(href, location.href); return url.protocol === 'https:' && /(^|\.)gem\.gov\.in$/i.test(url.hostname); }
    catch (_) { return false; }
  };
  function cards() {
    const bids = new Map();
    for (const node of findAll('a,span,strong,b,div')) {
      if (node.children.length >= 3) continue;
      const match = (node.textContent || '').match(bidPattern);
      if (!match) continue;
      const id = match[0].toUpperCase();
      if (bids.has(id)) continue;
      let card = node;
      for (let n = 0; n < 8 && card; n++, card = card.parentElement) {
        const text = card.innerText || '';
        if (text.length > 6000 || !/End Date\s*:/i.test(text) || !/Items?\s*:/i.test(text)) continue;
        const ids = new Set((text.match(/GEM\/20\d{2}\/B\/\d+/gi) || []).map(x => x.toUpperCase()));
        if (ids.size > 1) break;
        const links = Array.from(card.querySelectorAll('a[href]')).filter(a => allowed(a.href));
        const link = links.find(a => (a.textContent || '').toUpperCase().includes(id));
        const item = text.match(/Items?\s*:\s*([^\n]+)/i);
        const end = text.match(/End Date\s*:\s*(\d{2}-\d{2}-\d{4}(?:\s+\d{1,2}:\d{2}\s*(?:AM|PM))?)/i);
        const dept = text.match(/Department Name And Address\s*:\s*([^\n]+)(?:\n([^\n]+))?/i);
        const docs = links.filter(a => /\.pdf(?:[?#]|$)|showbidDocument\/\d+|download.*(bid|document|specification|atc)/i.test(a.href));
        bids.set(id, {bidId:id, title:item ? item[1].trim() : 'GeM bid', buyer:dept ? (dept[2] || dept[1]).trim() : '',
          deadlineText:end ? end[1].trim() : '', url:link ? link.href : '', documentLinks:[...new Set(docs.map(a=>a.href))], source:'GeM visible listing'});
        break;
      }
    }
    return [...bids.values()];
  }
  const fingerprint = items => items.map(x => x.bidId).sort().join('|');
  function nextControl() {
    return findAll('a,button,[role=button]').find(el => shown(el) && enabled(el) &&
      (/^(next|next page|›|»|>)$/i.test((el.innerText || '').trim()) ||
       /\bnext\b/i.test([el.getAttribute('rel'),el.getAttribute('aria-label'),el.title].join(' '))));
  }
  let term, page, input, before, beforeEmpty, confirmed, pending, error, expected;
  const empty = () => /\bno (?:matching |bid |tender )?(?:records?|results?|bids?|data) (?:found|available)\b/i.test(document.body.innerText);
  let waitingForReply = false;
  function requestedPage(opts) {
    if (!pending || !String(opts.url).includes('all-bids-data')) return false;
    try {
      const raw = typeof opts.data === 'string' ? new URLSearchParams(opts.data).get('payload') : opts.data.payload;
      const sent = typeof raw === 'string' ? JSON.parse(raw) : raw;
      return sent && sent.param && String(sent.param.searchBid).toLowerCase() === term.toLowerCase() && Number(sent.page) === page;
    } catch (_) { return false; }
  }
  if (window.jQuery) {
    const events = window.jQuery(document);
    events.on('ajaxSend.tenderRadar', (_event, _xhr, opts) => {
      if (requestedPage(opts)) waitingForReply=true;
    });
    events.on('ajaxComplete.tenderRadar', (_event,xhr,opts) => {
      if (!requestedPage(opts)) return;
      waitingForReply=false;
      if (xhr.status !== 200) { error='GeM HTTP '+xhr.status; return; }
      try {
        const data = xhr.responseJSON || JSON.parse(xhr.responseText);
        const resp = data.response && data.response.response;
        if (Number(data.code) === 404) { confirmed='empty'; return; }
        if ((data.code != null && Number(data.code)!==200) || !resp || !Array.isArray(resp.docs))
          throw new Error('Unexpected GeM search response');
        expected=resp.docs.map(d=>String([].concat(d.b_bid_number || '')[0]).toUpperCase()).filter(id=>bidPattern.test(id));
        confirmed=resp.docs.length?'rows':'empty';
      } catch (_) { error='GeM returned an unreadable search response'; }
    });
  }
  function begin() { before=fingerprint(cards()); beforeEmpty=empty(); confirmed=''; error=''; expected=[]; pending=true; waitingForReply=false; }
  function search(keyword) {
    const fields=findAll('input').filter(el=>shown(el) && enabled(el));
    input=fields.find(el=>/searchBid|search_bid|bid_search/i.test(el.id+' '+el.name)) ||
      fields.filter(el=>/search|text/i.test(el.type)).pop();
    if (!input) return 'waiting';
    const rect=input.getBoundingClientRect();
    const form=input.closest('form');
    const candidates=findAll('button,input[type=submit],a,[role=button]').filter(el=>shown(el) && enabled(el));
    const controlName=el=>[el.innerText,el.value,el.title,el.getAttribute('aria-label'),el.id].filter(Boolean).join(' ').trim();
    const explicit=candidates.find(el=>(!form || el.closest('form')===form) &&
      /^(?:search|find)(?: bids?| tenders?)?$/i.test(controlName(el)));
    const nearby=candidates.filter(el=>{
      const box=el.getBoundingClientRect();
      return box.width>18 && box.height>18 && box.left>=rect.right-12 && box.left<rect.right+145 && Math.abs(box.top-rect.top)<38;
    }).sort((a,b)=>Math.abs(a.getBoundingClientRect().left-rect.right)-Math.abs(b.getBoundingClientRect().left-rect.right));
    const submit=explicit || nearby[0];
    if (!submit) return 'waiting';
    begin(); term=keyword; page=1;
    Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set.call(input,term);
    for (const event of ['input','change']) input.dispatchEvent(new Event(event,{bubbles:true}));
    input.blur(); submit.click(); return 'ok';
  }
  function read() {
    if (error) return {state:'failed',reason:error};
    if (waitingForReply || !pending || !input || input.value.trim().toLowerCase() !== term.toLowerCase()) return {state:'loading'};
    if (confirmed==='empty') return {state:'empty'};
    const items=cards(), signature=fingerprint(items);
    if (!items.length) return {state:!confirmed && empty() && !beforeEmpty ? 'empty' : 'loading'};
    if (confirmed==='rows' && expected.length && fingerprint(items)!==[...new Set(expected)].sort().join('|')) return {state:'loading'};
    if (signature===before && !(confirmed==='rows' && expected.length)) return {state:'loading'};
    return {state:'ready',items,signature,hasNext:!!nextControl()};
  }
  function next() {
    const control=nextControl(); if (!control) return false;
    begin(); page++; control.click(); return true;
  }
  window.tenderRadar={search,read,next};
})();
