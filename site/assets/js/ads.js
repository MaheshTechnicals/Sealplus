/**
 * Seal Plus Website — ads.js
 * Loads the Adsterra units. Every ad on the site is configured here.
 *
 * Markup:  <div class="ad-slot" data-ad="leaderboard"></div>
 *   leaderboard  728x90, 468x60 or 320x50, whichever fits the screen
 *   small        468x60 or 320x50, a second size next to a leaderboard
 *   native       Native Banner (use once per page)
 *   300x250, 160x600, 160x300 ...  that exact banner
 *
 * Script tag:  <script src="site/assets/js/ads.js" data-ads data-social defer>
 *   data-social  also load the Social Bar on this page
 *   data-eager   start straight away instead of after the page has loaded
 *
 * Adsterra's terms do not allow its tags to be hidden, resized or put in an
 * iframe, so a slot that is not displayed is never requested, and each tag is
 * inserted unmodified into the page itself.
 */
(() => {
  'use strict';

  const HOST   = 'https://bellnewyork.org';
  const SOCIAL = `${HOST}/14/dfb51c4a0f71f2d919f3f6cbc987c5c2`;
  const NATIVE = '881e4fe1f2d7431e4b89b201d97c3517';
  const BANNERS = {
    '728x90':  '5a47548e546c589ad99b0cd6f43d6451',
    '468x60':  'e0326b281eca82de9bbd26bde38a4a97',
    '320x50':  '39db61e33c13a730373234119c20b834',
    '300x250': 'd13ca1fbaa24ebff79dad63986b01a41',
    '160x600': 'd2f73f0c3a79acd12563db110bf5a92b',
    '160x300': '8b39df0a702b1f729940004a877dd28e',
  };

  const LOAD_AHEAD   = '400px 0px'; // start loading this far before the slot is seen
  const SLOW_AD_MS   = 8000;        // stop waiting for a banner that never answers

  const options = document.querySelector('script[data-ads]').dataset;

  function addScript(parent, src, attributes = {}) {
    return new Promise((resolve, reject) => {
      const script = document.createElement('script');
      script.setAttribute('data-cfasync', 'false');
      Object.entries(attributes).forEach(([k, v]) => script.setAttribute(k, v));
      script.onload  = resolve;
      script.onerror = reject;
      script.src = src;
      parent.appendChild(script);
    });
  }

  /* Banner tags may call document.write(). After the page has been parsed that
     would erase the whole page, so send the output to the ad's own slot. */
  let activeSlot = null;
  function routeDocumentWrite() {
    const write = (...html) => {
      const slot = document.currentScript?.closest('.ad-slot') || activeSlot;
      slot?.append(document.createRange().createContextualFragment(html.join('')));
    };
    document.write = write;
    document.writeln = write;
  }

  /* Must match the reserved heights in style.css */
  function bannerSize(type) {
    if (type === 'small') return matchMedia('(min-width: 900px)').matches ? '468x60' : '320x50';
    if (type !== 'leaderboard') return type;
    if (matchMedia('(min-width: 900px)').matches) return '728x90';
    if (matchMedia('(min-width: 600px)').matches) return '468x60';
    return '320x50';
  }

  function loadBanner(slot, size) {
    const key = BANNERS[size];
    const [width, height] = size.split('x').map(Number);
    activeSlot = slot;
    window.atOptions = { key, format: 'iframe', height, width, params: {} };
    return addScript(slot, `${HOST}/22/${key}`);
  }

  function loadNative(slot) {
    const container = document.createElement('div');
    container.id = `container-${NATIVE}`;
    slot.appendChild(container);
    return addScript(slot, `${HOST}/21/${NATIVE}`, { async: '', fetchpriority: 'high' });
  }

  /* Blocked or failed: remove the empty box, unless that would move content
     the visitor is already looking at. */
  function collapse(slot) {
    const box = slot.closest('.ad-section, .ad-rail') || slot;
    if (box.getBoundingClientRect().top > window.innerHeight) box.hidden = true;
  }

  /* Banners share the global `atOptions`, so they have to run one at a time. */
  let queue = Promise.resolve();
  function load(slot) {
    const type = slot.dataset.ad;
    if (type === 'native') {
      loadNative(slot).catch(() => collapse(slot));
      return;
    }
    queue = queue.then(() => Promise.race([
      loadBanner(slot, bannerSize(type)).catch(() => collapse(slot)),
      new Promise(resolve => setTimeout(resolve, SLOW_AD_MS)),
    ]));
  }

  function start() {
    routeDocumentWrite();
    const observer = new IntersectionObserver(entries => {
      entries.forEach(({ isIntersecting, target }) => {
        if (!isIntersecting) return;
        observer.unobserve(target);
        load(target);
      });
    }, { rootMargin: LOAD_AHEAD });
    document.querySelectorAll('.ad-slot[data-ad]').forEach(slot => observer.observe(slot));
  }

  function whenPageIsIdle(callback) {
    const idle = () => (window.requestIdleCallback
      ? requestIdleCallback(callback, { timeout: 2000 })
      : setTimeout(callback, 200));
    if (document.readyState === 'complete') idle();
    else window.addEventListener('load', idle, { once: true });
  }

  if ('eager' in options) start();
  else whenPageIsIdle(start);

  if ('social' in options) {
    whenPageIsIdle(() => addScript(document.body, SOCIAL).catch(() => {}));
  }
})();
