(() => {
  if (!document.body || window.__lx) return;
  window.__lx = true;
  const BG = '#0B0B0C', CARD = '#18181B', LINE = '#2A2A2F';
  const set = (e, k, v) => e.style.setProperty(k, v, 'important');
  const style = document.createElement('style');
  style.textContent = 'html,body{background:' + BG + '!important}' +
    '.lx-logo{visibility:visible!important;display:inline-block!important;width:auto!important;height:auto!important;' +
    'background:none!important;font:700 22px/1.2 monospace!important;letter-spacing:3px;color:#F4F4F6!important;' +
    'text-decoration:none!important;text-align:center;white-space:nowrap}' +
    '.lx-logo i{display:block;width:74px;height:3px;margin:5px auto 0;border-radius:2px;background:#F4F4F6}';
  document.head.appendChild(style);

  const logo = () => {
    if (document.querySelector('.lx-logo')) return;
    const e = document.querySelector('a#logo, #logo, #qslc a, header a[href^="/webhp"], a[href^="/webhp"], [aria-label="Google"]');
    if (!e) return;
    e.textContent = 'LANGO X';
    e.appendChild(document.createElement('i'));
    e.classList.add('lx-logo');
  };

  const searchBox = () => {
    const input = document.querySelector('textarea[name=q], input[name=q]');
    if (!input) return;
    set(input, 'color', '#EDEDEF');
    let pill = null;
    for (let e = input.parentElement, i = 0; e && e !== document.body && i < 6; e = e.parentElement, i++) {
      const s = getComputedStyle(e);
      if (parseFloat(s.borderTopLeftRadius) >= 16 && e.offsetHeight < 90) pill = e;
    }
    if (!pill) return;
    set(pill, 'background', CARD);
    set(pill, 'border', '1px solid ' + LINE);
    set(pill, 'box-shadow', 'none');
    set(pill, 'overflow', 'hidden');
    pill.querySelectorAll('*').forEach(c => {
      set(c, 'background-color', 'transparent');
      set(c, 'border-color', 'transparent');
      set(c, 'box-shadow', 'none');
    });
    for (let e = pill.parentElement, i = 0; e && e !== document.body && i < 3; e = e.parentElement, i++) {
      set(e, 'border-color', 'transparent');
      set(e, 'box-shadow', 'none');
    }
  };

  const blacken = () => {
    document.querySelectorAll('body *:not([data-lx])').forEach(e => {
      e.dataset.lx = '1';
      const m = getComputedStyle(e).backgroundColor.match(/[\d.]+/g);
      if (!m || (m.length > 3 && +m[3] < 0.5)) return;
      const [r, g, b] = m.map(Number);
      if (Math.max(r, g, b) <= 55 && Math.max(r, g, b) > 12) set(e, 'background-color', BG);
    });
  };

  let timer = 0;
  const paint = () => { timer = 0; logo(); blacken(); searchBox(); };
  paint();
  new MutationObserver(() => { if (!timer) timer = setTimeout(paint, 250); })
    .observe(document.body, { childList: true, subtree: true });
})();
