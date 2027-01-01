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
  // Checks for robots. There is no media in them.
  if (/(^|\.)(challenges\.cloudflare\.com|recaptcha\.net|hcaptcha\.com)$/.test(location.hostname)) return;
  // Only matters when the script has no world of its own: a page must not find anything of it.
  delete window.sealMedia;

  var IMAGE = /\.(jpe?g|png|webp|gif|avif|svg|ico|bmp|vtt|srt)([?#]|$)/i;
  var MAX_TEXT = 3000000;
  var MAX_LINKS = 200;
  var MAX_UNCLEAR = 24;
  var MAX_ANSWERS = 8;
  var MAX_FILES = 6;
  var MAX_RESCANS = 40;
  var BLOB_PART = 1000000;
  var sent = {};
  var unclear = 0;
  var answers = 0;
  var files = 0;
  var rescans = 0;
  var read = new WeakSet();
  var shapes = {};

  function post(message) {
    try { port.postMessage(JSON.stringify(message)); } catch (e) {}
  }

  // info.g: 1 if the page only names this file, 2 if it has a link to it. Nobody has loaded it yet,
  // so it may not exist any more.
  function report(url, type, info) {
    try { url = new URL(url, document.baseURI); } catch (e) { return; }
    // Some pages put a picture where a video belongs.
    if (!/^https?:$/.test(url.protocol) || IMAGE.test(url.pathname)) return;
    url = url.href;
    info = info || {};
    var key = type + (info.w || 0) + 'x' + (info.h || 0) + ':' + Math.round(info.d || 0);
    // It is known better already.
    if (sent[url] && info.g === 1) return;
    if (sent[url] === key) return;
    sent[url] = key;
    post({ k: 'media', u: url, t: type, w: info.w || 0, h: info.h || 0, d: info.d || 0, n: info.n || '', g: info.g || 0, f: location.href });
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

  // What a page calls a file. "Download" and the like say nothing about it.
  function nameOf(element) {
    var text = (element.getAttribute('aria-label') || element.title || element.textContent || '').replace(/\s+/g, ' ').trim()
      // "film.mp4 (509.16 MB)"
      .replace(/ ?[(\[]?[\d.,]+ ?[kmg]i?b[)\]]?$/i, '');
    var isWord = /^(download|play|watch|open|view|here|click here|direct|mirror|link|video|audio|mp[34]|hd|sd|full hd|4k)( (now|link|video|file|here|\d))?$/i.test(text);
    return text.length < 4 || text.length > 200 || isWord || /^[\d.,]+ ?([kmg]i?b?|p|kbps|min)?$/i.test(text) ? '' : text;
  }

  function reportPlayer(player) {
    if (!(player instanceof HTMLMediaElement)) return;
    var type = player instanceof HTMLVideoElement ? 'video' : 'audio';
    var info = { w: player.videoWidth, h: player.videoHeight, d: isFinite(player.duration) ? player.duration : 0 };
    var current = player.currentSrc || player.src;
    var name = player.title || player.getAttribute('aria-label') || '';
    // A stream that a script puts together in memory. Its playlist may not say how large the picture is.
    if (info.h && !/^https?:/.test(current)) {
      var state = info.w + 'x' + info.h + ':' + Math.round(info.d);
      if (sent.playing !== state) {
        sent.playing = state;
        post({ k: 'playing', w: info.w, h: info.h, d: info.d, f: location.href });
      }
    }
    if (current) report(current, type, { w: info.w, h: info.h, d: info.d, n: name });
    player.querySelectorAll('source[src]').forEach(function (source) {
      if (source.src === current) return;
      // <source src="…" size="720">, or label="1080p"
      var label = ['size', 'res', 'label', 'title', 'data-res', 'data-quality'].map(function (key) { return source.getAttribute(key) || ''; }).join(' ');
      var height = (label.match(/(?:^|\D)(240|360|480|540|720|1080|1440|2160)(?!\d)/) || [])[1];
      report(source.src, playlistType(source.type) || type, { h: +height || 0, n: name, g: 1 });
    });
  }

  // [root] and the parts of it that belong to web components. Their events stay inside.
  function roots(root) {
    var all = [root];
    for (var i = 0; i < all.length; i++) {
      var walker = document.createTreeWalker(all[i], NodeFilter.SHOW_ELEMENT);
      for (var element = walker.currentNode; element; element = walker.nextNode()) {
        var inside = element.shadowRoot;
        if (!inside) continue;
        all.push(inside);
        if (read.has(inside)) continue;
        read.add(inside);
        listenToPlayers(inside);
      }
    }
    return all;
  }

  function listenToPlayers(root) {
    // "resize" comes when a player changes to another quality.
    ['loadedmetadata', 'play', 'resize'].forEach(function (event) {
      root.addEventListener(event, function (e) { reportPlayer(e.target); }, true);
    });
  }
  listenToPlayers(document);

  // Links in the page's own scripts: qualities that the player has not asked for yet.
  var LINK = /https?:\/\/[^"'\s<>\\]+?\.(m3u8|mpd|mp4|webm|mkv|mov|m4v|mp3|m4a)(?![a-z0-9])[^"'\s<>\\]*/gi;
  var ENCODED = /https?%3A%2F%2F[^"'\s<>\\&]+?\.(?:m3u8|mpd|mp4)[^"'\s<>\\&]*/gi;
  // "/videos/1.mp4" and "//cdn.example.com/1.mp4"
  var SHORT = /["'](\/[^"'\s<>\\]+?\.(?:m3u8|mpd|mp4|webm|mkv|mov|m4v)(?:\?[^"'\s<>\\]*)?)["']/gi;
  // atob("aHR0cHM6Ly…"): "http" in Base64
  var BASE64 = /["'`](aHR0c[\w+/-]{16,}={0,2})["'`]/g;
  var MEDIA = /\.(m3u8|mpd|mp4|webm|mkv|mov|m4v|mp3|m4a)(?![a-z0-9])/i;

  function linksIn(text) {
    var links = [];
    if (/aHR0c/.test(text)) {
      (text.match(BASE64) || []).forEach(function (code) {
        try { links.push(atob(code.slice(1, -1))); } catch (e) {}
      });
    }
    if (MEDIA.test(text)) {
      text = text.replace(/\\u002f/gi, '/').replace(/\\u0026/gi, '&').replace(/\\\//g, '/').replace(/&amp;/g, '&').replace(/&quot;/g, '"');
      links = links.concat(text.match(LINK) || []);
      (text.match(ENCODED) || []).forEach(function (link) {
        try { links.push(decodeURIComponent(link)); } catch (e) {}
      });
      (text.match(SHORT) || []).forEach(function (link) { links.push(link.slice(1, -1)); });
    }
    return links.filter(function (link) { return MEDIA.test(link) && !IMAGE.test(link); });
  }

  function reportLinksIn(text) {
    if (text) linksIn(text).slice(0, MAX_LINKS).forEach(function (link) { reportLink(link); });
  }

  function scanScripts() {
    document.querySelectorAll('script:not([src])').forEach(function (script) {
      // Its text does not change any more.
      if (read.has(script) || script.textContent.length > MAX_TEXT) return;
      read.add(script);
      reportLinksIn(script.textContent);
    });
  }

  // Players that are set up later keep their files in attributes, such as data-setup, and some pages
  // have a whole player in <noscript> or <template>. Reading all of a page at once is by far the
  // fastest way to look at all of these, but still too slow to do it often.
  function scanMarkup() {
    var isLarge = document.getElementsByTagName('*').length > 60000;
    if (!isLarge) reportLinksIn(document.documentElement.innerHTML);
  }

  function whenIdle(step) {
    if (window.requestIdleCallback) requestIdleCallback(step, { timeout: 4000 });
    else setTimeout(step, 500);
  }

  function reportLink(link, element) {
    var extension = (link.match(/\.(m3u8|mpd|mp3|m4a|ogg|opus|wav|flac)(?![a-z0-9])/i) || [])[1];
    extension = (extension || '').toLowerCase();
    report(link, { m3u8: 'hls', mpd: 'dash' }[extension] || (extension ? 'audio' : 'video'), element ? { n: nameOf(element), g: 2 } : { g: 1 });
  }

  // Pages that list files: a link leads straight to a video or a song.
  var FILE = /\.(m3u8|mpd|mp4|webm|mkv|mov|m4v|3gp|avi|flv|wmv|mpe?g|m2ts|ts|ogv|mp3|m4a|m4b|aac|ogg|opus|wav|flac|wma)$/i;

  function scanLinks(root) {
    var count = 0;
    root.querySelectorAll('a[href]').forEach(function (a) {
      if (count >= MAX_LINKS || !/\.[a-z0-9]{2,4}([?#]|$)/i.test(a.getAttribute('href'))) return;
      // "File:Film.webm" is a page about that file.
      if (!FILE.test(a.pathname) || /(:|%3a)[^\/]*$/i.test(a.pathname)) return;
      count++;
      reportLink(a.href, a);
    });
  }

  function scanPlayers(root) {
    roots(root).forEach(function (part) {
      if (part.nodeType === 1) reportPlayer(part);
      part.querySelectorAll('video,audio').forEach(reportPlayer);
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

  // A page that breaks one of the steps must not stop the others.
  function attempt(step, argument) {
    try { step(argument); } catch (e) {}
  }

  function scan() {
    attempt(scanPlayers, document);
    attempt(scanScripts);
    attempt(scanLinks, document);
    attempt(reportPage);
  }

  // Many pages add their player, or the list of files, long after they have loaded.
  function watchChanges() {
    var added = [];
    new MutationObserver(function (changes) {
      if (rescans >= MAX_RESCANS) return;
      var isFirst = !added.length;
      changes.forEach(function (change) {
        change.addedNodes.forEach(function (node) {
          if (node.nodeType === 1 && added.length < 300) added.push(node);
        });
      });
      if (!isFirst || !added.length) return;
      setTimeout(function () {
        var nodes = added;
        added = [];
        rescans++;
        nodes.forEach(function (node) {
          if (!node.isConnected) return;
          attempt(scanPlayers, node);
          attempt(scanLinks, node);
          attempt(function () {
            var text = node.outerHTML;
            if (text.length < 300000) reportLinksIn(text);
          });
        });
        attempt(reportPage);
      }, 2000);
    }).observe(document.documentElement, { childList: true, subtree: true });
  }

  document.addEventListener('DOMContentLoaded', function () {
    scan();
    watchChanges();
  });
  window.addEventListener('load', function () {
    scan();
    // Players set themselves up after the page has loaded.
    setTimeout(function () {
      scan();
      whenIdle(scanMarkup);
    }, 3000);
  });
  // A page that the user went back to was not loaded again either.
  window.addEventListener('pageshow', function (e) {
    if (e.persisted) reportPage();
  });

  // Pages that change by script never load again.
  function onNewAddress() {
    sent = {};
    shapes = {};
    unclear = answers = files = rescans = 0;
    setTimeout(function () {
      scan();
      whenIdle(scanMarkup);
    }, 2500);
  }

  // A script has loaded a video whose address does not say that it is one. The pieces of a stream
  // look the same, but there are many of them, and their addresses only differ in numbers.
  function noteFile(url, contentType) {
    var shape = url.replace(/[?#].*$/, '').replace(/\d+/g, '0');
    shapes[shape] = (shapes[shape] || 0) + 1;
    if (shapes[shape] > 1) return;
    setTimeout(function () {
      if (shapes[shape] !== 1 || files >= MAX_FILES) return;
      files++;
      post({ k: 'file', u: url, t: /^audio/i.test(contentType) ? 'audio' : 'video', f: location.href });
    }, 4000);
  }

  // The answer of a site to its own player often names all qualities, and the player loads only one.
  var ABOUT_VIDEO = /[\/._-](videos?|media|movies?|films?|episodes?|play(er|list|back)?|streams?|sources?|embed|watch|clips?|manifest|files?|details?|items?|posts?|metadata)([\/._-]|$)/i;
  // Counters of visitors, which must not count one twice, and checks for robots, which would take a
  // second request for one.
  var COUNTER = /\/cdn-cgi\/|captcha|beacon|measurement|conversion|collect|analytic|pixel|telemetry|[\/._-](track(ing)?|log|logs|event|events|ping|health|sync|stats?|consent)([\/._-]|$)/i;

  // They ask for something all the time, and must not use up what is meant for the video.
  var ADS = /^www\.google\.com$|(^|\.)(doubleclick\.net|googlesyndication\.com|googletagservices\.com|google-analytics\.com|googletagmanager\.com|googleadservices\.com|adnxs\.com|criteo\.(com|net)|taboola\.com|outbrain\.com|pubmatic\.com|rubiconproject\.com|amazon-adsystem\.com|scorecardresearch\.com|teads\.tv|openx\.net|casalemedia\.com|smartadserver\.com|moatads\.com|chartbeat\.(com|net)|clarity\.ms|hotjar\.(com|io)|sentry\.io)$/i;

  // The browser tells what kind of answer every request got.
  function watchRequests() {
    new PerformanceObserver(function (list) {
      list.getEntries().forEach(function (entry) {
        if (entry.initiatorType !== 'fetch' && entry.initiatorType !== 'xmlhttprequest') return;
        var type = playlistType(entry.contentType);
        if (type) return report(entry.name, type);
        if (entry.responseStatus >= 400) return;
        if (/^(video|audio)\//i.test(entry.contentType)) return noteFile(entry.name, entry.contentType);
        var address = new URL(entry.name);
        var path = address.pathname;
        if (COUNTER.test(path) || ADS.test(address.hostname)) return;
        if (/json/i.test(entry.contentType)) {
          if (answers >= MAX_ANSWERS || entry.encodedBodySize > 400000 || !ABOUT_VIDEO.test(path)) return;
          answers++;
          return post({ k: 'answer', u: entry.name, f: location.href });
        }
        // Many servers call a playlist plain text, or the page of the script that made it.
        if ( entry.encodedBodySize > MAX_TEXT || unclear >= MAX_UNCLEAR) return;
        if (!/^$|^(text\/(plain|html)|application\/octet-stream|binary\/)/i.test(entry.contentType)) return;
        // Pieces of a stream come in the hundreds. They are never the playlist.
        if (/\.(ts|m4s|m4f|mp4|aac|vtt|jpe?g|png|webp|gif|svg|js|css|json|key|woff2?)$/i.test(path)) return;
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

  // The address of a file that the page has made says nothing about its name. Only the link knows it.
  document.addEventListener('click', function (e) {
    var link = e.target instanceof Element && e.target.closest('a[download][href^="blob:"], a[download][href^="data:"]');
    if (link && link.download) post({ k: 'name', u: link.href, n: link.download, f: location.href });
  }, true);

  // The app asks for a file that only exists in the memory of this page.
  port.onmessage = function (message) {
    // The user looks at the list now.
    if (message.data === 'scan') {
      scan();
      return whenIdle(scanMarkup);
    }
    if (!/^blob:/.test(message.data)) return;
    fetch(message.data).then(function (response) { return response.blob(); }).then(async function (blob) {
      for (var start = 0; start < blob.size; start += BLOB_PART) {
        port.postMessage(await blob.slice(start, start + BLOB_PART).arrayBuffer());
      }
      port.postMessage(new ArrayBuffer(0));
    }).catch(function () { port.postMessage('blob-failed'); });
  };
})();
