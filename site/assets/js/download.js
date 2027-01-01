/**
 * Seal Plus Website — download.js
 * Countdown on download.html. Uses the release helpers from main.js.
 *
 * download.html                       choose an APK, then the countdown runs
 * download.html?tag=v4.0.0&file=X.apk  the countdown runs straight away
 *
 * The wait is a random number of seconds between data-wait-min and data-wait-max
 * on #dl-card. It stays the same while the page is open.
 */
(() => {
  'use strict';

  const RELEASES = 'https://github.com/MaheshTechnicals/Sealplus/releases/download';
  const $ = id => document.getElementById(id);
  const card = $('dl-card');
  const least = Number(card.dataset.waitMin) || 10;
  const most  = Math.max(least, Number(card.dataset.waitMax) || least);
  const wait  = least + Math.floor(Math.random() * (most - least + 1));

  let current = null; // { tag, file } being downloaded
  let ticker  = null;

  /* Only names that can exist in this repository's releases are accepted, so
     a crafted link cannot make this page start any other download. */
  function parseChoice(search) {
    const params = new URLSearchParams(search);
    const tag  = params.get('tag')  || '';
    const file = params.get('file') || '';
    const ok = /^v\d[\w.-]*$/.test(tag) && /^SealPlus-[\w.-]+\.apk$/.test(file);
    return ok ? { tag, file } : null;
  }

  function show(state) {
    card.dataset.state = state;
  }

  function startDownload() {
    window.location.href = `${RELEASES}/${current.tag}/${current.file}`;
  }

  function finish() {
    clearInterval(ticker);
    show('done');
    $('dl-status').textContent = 'Download started';
    startDownload();
  }

  function startCountdown(choice) {
    current = choice;
    clearInterval(ticker);
    $('dl-file').textContent  = choice.file;
    $('dl-label').textContent = apkLabel(choice.file);
    $('dl-size').textContent  = '';
    $('dl-hash').textContent  = '';
    $('dl-again').href = `${RELEASES}/${choice.tag}/${choice.file}`;
    $('dl-status').textContent = 'Download starts automatically';
    card.style.setProperty('--dl-wait', `${wait}s`);
    show('wait');
    showFileDetails();

    // Wall-clock time, so the wait is not longer when the tab is in the background
    const endsAt = performance.now() + wait * 1000;
    const tick = () => {
      const left = Math.max(0, Math.ceil((endsAt - performance.now()) / 1000));
      $('dl-count').textContent = left;
      if (left === 0) finish();
    };
    tick();
    ticker = setInterval(tick, 200);
  }

  /* Size and checksum come from GitHub; the download works without them */
  let releases = [];
  function showFileDetails() {
    const asset = releases
      .find(r => r.tag_name === current?.tag)?.assets
      .find(a => a.name === current.file);
    if (!asset) return;
    $('dl-size').textContent = humanSize(asset.size);
    if (asset.digest) $('dl-hash').textContent = asset.digest.replace('sha256:', '');
  }

  /* The page ships with links to a known release; swap in the newest one */
  function showLatestRelease() {
    const latest = releases.find(r => !r.prerelease && r.assets.length);
    if (!latest) return;
    $('dl-version').textContent = latest.tag_name;
    document.querySelectorAll('[data-abi]').forEach(link => {
      const asset = latest.assets.find(a => apkLabel(a.name) === link.dataset.abi);
      link.hidden = !asset;
      if (!asset) return;
      link.href = downloadPageUrl(latest.tag_name, asset.name);
      link.querySelector('small').textContent = humanSize(asset.size);
    });
  }

  $('dl-options').addEventListener('click', event => {
    const link = event.target.closest('a[data-abi]');
    if (!link || event.ctrlKey || event.metaKey || event.shiftKey) return;
    event.preventDefault();
    history.replaceState(null, '', link.href);
    startCountdown(parseChoice(link.search));
    card.scrollIntoView({ block: 'nearest' });
  });

  $('dl-change').addEventListener('click', () => {
    clearInterval(ticker);
    current = null;
    history.replaceState(null, '', 'download.html');
    show('pick');
  });

  const requested = parseChoice(window.location.search);
  if (requested) startCountdown(requested);

  fetchReleases()
    .then(data => {
      releases = data;
      showLatestRelease();
      showFileDetails();
    })
    .catch(err => console.warn('[SealPlus] Release details unavailable:', err));
})();
