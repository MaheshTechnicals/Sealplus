/*
 * Runs in every page and frame of the in-app browser before the page's own scripts.
 * Reports media that request URLs alone do not show: playlists without a file extension, players
 * inside frames, and players that are not part of the page. Messages go to PageScript.kt.
 *
 * It normally runs in a world of its own, where it sees the page but the page does not see it, and
 * changes nothing. Some sites stop working when a function of the browser was replaced. Only
 * WebViews that are too old to tell the type of an answer still need that, see watchFunctions().
 */
(function () {
  'use strict';
  var port = window.sealMedia;
  if (!port || window.top === undefined) return;
  // Only matters when the script has no world of its own: a page must not find anything of it.
  delete window.sealMedia;

  var MAX_TEXT = 3000000;
  var MAX_LINKS = 60;
  var MAX_UNCLEAR = 12;
  var BLOB_PART = 1000000;
  var sent = {};
  var unclear = 0;

  function post(message) {
    try { port.postMessage(JSON.stringify(message)); } catch (e) {}
  }

  function report(url, type, info) {
    try { url = new URL(url, document.baseURI).href; } catch (e) { return; }
    if (!/^https?:/.test(url)) return;
    info = info || {};
    var key = type + (info.w || 0) + 'x' + (info.h || 0) + ':' + Math.round(info.d || 0);
    if (sent[url] === key) return;
    sent[url] = key;
    post({ k: 'media', u: url, t: type, w: info.w || 0, h: info.h || 0, d: info.d || 0, f: location.href });
  }

  function playlistType(contentType) {
    if (/mpegurl/i.test(contentType)) return 'hls';
    if (/dash\+xml/i.test(contentType)) return 'dash';
    return '';
  }

  function playlistTypeOfText(text) {
    var start = (text || '').slice(0, 400);
    if (/^\s*#EXTM3U/.test(start)) return 'hls';
    return start.indexOf('<MPD') >= 0 ? 'dash' : '';
  }

  // Only answers that could be a playlist are read, never media or large files.
  function mayHidePlaylist(contentType, length) {
    return (!contentType || /^(text\/(plain|html)|application\/(octet-stream|json)|binary\/)/i.test(contentType)) &&
      !(length > MAX_TEXT);
  }

  function reportPlayer(player) {
    if (!(player instanceof HTMLMediaElement)) return;
    var type = player instanceof HTMLVideoElement ? 'video' : 'audio';
    var info = { w: player.videoWidth, h: player.videoHeight, d: isFinite(player.duration) ? player.duration : 0 };
    var current = player.currentSrc || player.src;
    if (current) report(current, type, info);
    player.querySelectorAll('source[src]').forEach(function (source) {
      if (source.src !== current) report(source.src, playlistType(source.type) || type);
    });
  }

  ['loadedmetadata', 'play'].forEach(function (event) {
    document.addEventListener(event, function (e) { reportPlayer(e.target); }, true);
  });

  // Links in the page's own scripts: qualities that the player has not asked for yet.
  var LINK = /https?:\/\/[^"'\s<>\\]+?\.(m3u8|mpd|mp4|webm|mkv|mov|m4v|mp3|m4a)(?![a-z0-9])[^"'\s<>\\]*/gi;
  var ENCODED = /https?%3A%2F%2F[^"'\s<>\\&]+?\.(?:m3u8|mpd|mp4)[^"'\s<>\\&]*/gi;

  function scanScripts() {
    var count = 0;
    document.querySelectorAll('script:not([src])').forEach(function (script) {
      var text = script.textContent;
      if (!text || text.length > MAX_TEXT || !/\.(m3u8|mpd|mp4|webm|mkv|mov|m4v|mp3|m4a)/i.test(text)) return;
      text = text.replace(/\\u002f/gi, '/').replace(/\\u0026/gi, '&').replace(/\\\//g, '/').replace(/&amp;/g, '&');
      var links = text.match(LINK) || [];
      (text.match(ENCODED) || []).forEach(function (link) {
        try { links.push(decodeURIComponent(link)); } catch (e) {}
      });
      links.forEach(function (link) {
        if (count++ < MAX_LINKS) reportLink(link);
      });
    });
  }

  function reportLink(link) {
    var extension = (link.match(/\.(m3u8|mpd|mp3|m4a|ogg|opus|wav|flac)(?![a-z0-9])/i) || [])[1];
    extension = (extension || '').toLowerCase();
    report(link, { m3u8: 'hls', mpd: 'dash' }[extension] || (extension ? 'audio' : 'video'));
  }

  // Pages that list files: a link leads straight to a video or a song.
  function scanLinks() {
    var count = 0;
    document.querySelectorAll('a[href]').forEach(function (a) {
      if (count >= MAX_LINKS || !/\.(m3u8|mpd|mp4|webm|mkv|mov|m4v|avi|mp3|m4a|ogg|opus|wav|flac)$/i.test(a.pathname)) return;
      count++;
      reportLink(a.href);
    });
  }

  function reportPage() {
    if (window !== window.top) return;
    var image = document.querySelector('meta[property="og:image"],meta[property="og:image:secure_url"],meta[name="twitter:image"]');
    var poster = document.querySelector('video[poster]');
    post({
      k: 'page',
      u: location.href,
      title: document.title,
      image: (image && image.content) || (poster && poster.poster) || ''
    });
  }

  function scan() {
    document.querySelectorAll('video,audio').forEach(reportPlayer);
    scanScripts();
    scanLinks();
    reportPage();
  }

  document.addEventListener('DOMContentLoaded', scan);
  window.addEventListener('load', function () {
    scan();
    // Players set themselves up after the page has loaded.
    setTimeout(scan, 5000);
  });
  // A page that the user went back to was not loaded again either.
  window.addEventListener('pageshow', function (e) {
    if (e.persisted) reportPage();
  });

  // Pages that change by script never load again.
  function onNewAddress() {
    sent = {};
    unclear = 0;
    setTimeout(scan, 2500);
  }

  // The browser tells what kind of answer every request got.
  function watchRequests() {
    new PerformanceObserver(function (list) {
      list.getEntries().forEach(function (entry) {
        if (entry.initiatorType !== 'fetch' && entry.initiatorType !== 'xmlhttprequest') return;
        var type = playlistType(entry.contentType);
        if (type) return report(entry.name, type);
        // Many servers call a playlist plain text, or the page of the script that made it.
        if (entry.responseStatus >= 400 || entry.encodedBodySize > MAX_TEXT || unclear >= MAX_UNCLEAR) return;
        if (!/^$|^(text\/(plain|html)|application\/octet-stream|binary\/)/i.test(entry.contentType)) return;
        // Pieces of a stream come in the hundreds. They are never the playlist.
        if (/\.(ts|m4s|m4f|mp4|aac|vtt|jpe?g|png|webp|gif|svg|js|css|json|key|woff2?)$/i.test(new URL(entry.name).pathname)) return;
        unclear++;
        post({ k: 'unclear', u: entry.name, f: location.href });
      });
    }).observe({ type: 'resource', buffered: true });
    navigation.addEventListener('currententrychange', function (e) {
      if (e.navigationType) onNewAddress();
    });
  }

  // The same for older WebViews.
  function watchFunctions() {
    // Replaced functions would make these pages think that a robot is at work.
    if (/(^|\.)(challenges\.cloudflare\.com|recaptcha\.net|hcaptcha\.com)$/.test(location.hostname)) return;

    // A Proxy still looks like the browser's own function to the page.
    function wrap(owner, name, after) {
      var original = owner && owner[name];
      if (typeof original !== 'function') return;
      try {
        owner[name] = new Proxy(original, {
          apply: function (target, self, args) {
            var result = Reflect.apply(target, self, args);
            try { after(self, args, result); } catch (e) {}
            return result;
          }
        });
      } catch (e) {}
    }

    wrap(window, 'fetch', function (self, args, promise) {
      promise.then(function (response) {
        var contentType = response.headers.get('content-type') || '';
        var type = playlistType(contentType);
        if (type) return report(response.url, type);
        if (!response.ok || !mayHidePlaylist(contentType, +response.headers.get('content-length'))) return;
        // Only the first piece: the rest of a long answer is not needed.
        var reader = response.clone().body.getReader();
        reader.read().then(function (piece) {
          reader.cancel().catch(function () {});
          type = piece.value ? playlistTypeOfText(new TextDecoder().decode(piece.value.subarray(0, 400))) : '';
          if (type) report(response.url, type);
        }, function () {});
      }, function () {});
    });

    if (window.XMLHttpRequest) {
      wrap(XMLHttpRequest.prototype, 'send', function (xhr) {
        xhr.addEventListener('load', function () {
          var contentType = xhr.getResponseHeader('content-type') || '';
          var type = playlistType(contentType);
          if (!type && mayHidePlaylist(contentType, 0)) {
            if (xhr.responseType === '' || xhr.responseType === 'text') type = playlistTypeOfText(xhr.responseText);
            else if (xhr.responseType === 'arraybuffer' && xhr.response && xhr.response.byteLength < MAX_TEXT) {
              type = playlistTypeOfText(String.fromCharCode.apply(null, new Uint8Array(xhr.response, 0, Math.min(400, xhr.response.byteLength))));
            }
          }
          if (type) report(xhr.responseURL, type);
        });
      });
    }

    // Music players often use an Audio object that is not part of the page.
    wrap(HTMLMediaElement.prototype, 'play', function (player) {
      if (player.isConnected) return;
      if (player.readyState > 0) reportPlayer(player);
      else player.addEventListener('loadedmetadata', function () { reportPlayer(player); }, { once: true });
    });

    ['pushState', 'replaceState'].forEach(function (name) {
      wrap(history, name, onNewAddress);
    });
  }

  if ('contentType' in PerformanceResourceTiming.prototype && window.navigation) watchRequests();
  else watchFunctions();

  // The address of a file in memory says nothing about its name. Only the link knows it.
  document.addEventListener('click', function (e) {
    var link = e.target instanceof Element && e.target.closest('a[download][href^="blob:"]');
    if (link && link.download) post({ k: 'name', u: link.href, n: link.download, f: location.href });
  }, true);

  // The app asks for a file that only exists in the memory of this page.
  port.onmessage = function (message) {
    if (!/^blob:/.test(message.data)) return;
    fetch(message.data).then(function (response) { return response.blob(); }).then(async function (blob) {
      for (var start = 0; start < blob.size; start += BLOB_PART) {
        port.postMessage(await blob.slice(start, start + BLOB_PART).arrayBuffer());
      }
      port.postMessage(new ArrayBuffer(0));
    }).catch(function () { port.postMessage('blob-failed'); });
  };
})();
