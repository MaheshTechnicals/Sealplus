/**
 * Seal Plus Website — gate.js
 * Home page only. Every link to the download page first scrolls down to the
 * "Your download" box above the footer. Its button counts down, then it says
 * "Continue" and opens the page that was asked for.
 *
 * The wait in seconds is the data-wait attribute on #get-card. Without this
 * script, all links open the download page directly.
 */
(() => {
  'use strict';

  const gate   = document.getElementById('get');
  const card   = document.getElementById('get-card');
  const button = document.getElementById('get-go');
  const label  = document.getElementById('get-label');
  const file   = document.getElementById('get-file');
  const wait   = Number(card.dataset.wait) || 5;
  const noMotion = matchMedia('(prefers-reduced-motion: reduce)');

  card.style.setProperty('--get-wait', `${wait}s`);

  let target = '';     // the page that the button opens
  let ticker = null;
  let moving = 0;      // the animation frame of the scroll

  /* ── The button ─────────────────────────────────────────── */
  function reset() {
    clearInterval(ticker);
    ticker = null;
    card.dataset.state = 'wait';
    button.removeAttribute('href');
    button.setAttribute('aria-disabled', 'true');
    label.textContent = `Please wait ${wait} s`;
  }

  function ready() {
    clearInterval(ticker);
    card.dataset.state = 'ready';
    button.href = target;
    button.removeAttribute('aria-disabled');
    label.textContent = 'Continue';
  }

  function count() {
    if (ticker || card.dataset.state === 'ready') return;
    card.dataset.state = 'count';
    const endsAt = performance.now() + wait * 1000;
    ticker = setInterval(() => {
      const left = Math.ceil((endsAt - performance.now()) / 1000);
      if (left > 0) label.textContent = `Please wait ${left} s`;
      else ready();
    }, 200);
  }

  /* The countdown begins when the box is really on the screen. */
  const seen = new IntersectionObserver(([entry]) => {
    if (entry.isIntersecting) count();
  }, { threshold: 0.6 });

  /* ── The scroll ─────────────────────────────────────────── */
  const stop = () => { cancelAnimationFrame(moving); moving = 0; };
  ['wheel', 'touchstart', 'keydown', 'pointerdown'].forEach(type =>
    window.addEventListener(type, stop, { passive: true }));

  const ease = t => (t < 0.5 ? 2 * t * t : 1 - (2 - 2 * t) ** 2 / 2);
  const jump = top => window.scrollTo({ top, behavior: 'instant' });

  /* The browser's own smooth scroll rushes through a long page in less than a
     second. Pictures and ads still change the height on the way, so every frame
     looks again how far it is, and goes its share of what is left. */
  function scrollToGate() {
    const left = () => {
      // The navigation covers the top 70 px. In a low window, the box matters more than the ads.
      const all = gate.getBoundingClientRect();
      const box = card.getBoundingClientRect();
      return all.height < window.innerHeight - 70
        ? all.top - 70
        : box.top - Math.min(box.top - all.top + 50, (window.innerHeight - box.height) / 2);
    };
    stop();
    if (noMotion.matches) { jump(window.scrollY + left()); return; }
    const duration = Math.min(4500, Math.max(900, Math.abs(left()) / 3));
    let startedAt = 0;
    let done = 0;
    let rest = 0; // less than a pixel, which the page cannot scroll
    const step = now => {
      startedAt ||= now;
      const t = Math.min(1, (now - startedAt) / duration);
      const share = t < 1 ? (ease(t) - done) / (1 - done) : 1;
      const way = left() * share + rest;
      done = ease(t);
      rest = t < 1 ? way - Math.round(way) : 0;
      jump(Math.round(window.scrollY + way - rest));
      moving = t < 1 ? requestAnimationFrame(step) : 0;
    };
    moving = requestAnimationFrame(step);
  }

  /* ── The links ──────────────────────────────────────────── */
  document.addEventListener('click', event => {
    const link = event.target.closest('a[href^="download.html"]');
    if (!link || gate.contains(link)) return;
    if (event.button || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
    event.preventDefault();

    target = link.getAttribute('href');
    const name = new URL(link.href).searchParams.get('file');
    file.textContent = name || 'You choose your file on the next page.';
    reset();
    gate.hidden = false;
    seen.disconnect();
    seen.observe(card);
    scrollToGate();
    card.focus({ preventScroll: true });
  });

  reset();
})();
