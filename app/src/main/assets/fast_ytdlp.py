"""Writes a faster copy of yt-dlp's zip file. Usage: fast_ytdlp.py <yt-dlp> <copy>

1. yt-dlp contains only source files, which Python compiles again at every start. The copy also has
   the compiled files of everything that every run needs.
2. yt-dlp can keep YouTube's player, which takes most of the time of reading a video. This is off
   because yt-dlp does not delete old players. The app does that itself (FastYtDlp.kt).
3. YouTube sends the first megabytes of each request fast and the rest slowly, and many other
   sites limit each connection. The copy asks for small parts, several at once.
4. Some servers are far away or busy. The copy then uses more connections, as long as that helps,
   and replaces a connection that hangs or is much slower than the others.
5. A live stream is recorded by ffmpeg, which kept to itself how much it has. The copy prints it.
6. To join picture and sound, yt-dlp wrote the whole file up to six times: for the sound, the
   subtitles and the metadata, each time once more to move the index to the start. The copy does
   all of it at once, and says how far it is.
7. A file that is there is not given up because its picture or its metadata cannot be added.
8. Many sites look at the country only for their pages. The file then comes without the proxy of the
   user, which is faster and does not use up the data of their plan.

A change that does not fit the version of yt-dlp is left out. The rest still works.
"""
import importlib._bootstrap_external as bootstrap
import importlib.util
import sys
import zipfile

EJS = 'yt_dlp/extractor/youtube/jsc/_builtin/ejs.py'
DOWNLOAD = 'yt_dlp/YoutubeDL.py'
FRAGMENTS = 'yt_dlp/downloader/fragment.py'
DASH = 'yt_dlp/downloader/dash.py'
HTTP = 'yt_dlp/downloader/http.py'
EXTERNAL = 'yt_dlp/downloader/external.py'
NETWORK = 'yt_dlp/networking/_requests.py'
FFMPEG = 'yt_dlp/postprocessor/ffmpeg.py'
VIDEO = 'yt_dlp/extractor/youtube/_video.py'
CHANGES = {
    DOWNLOAD: (
        ('''    def dl(self, name, info, subtitle=False, test=False):
''', '''    def dl(self, name, info, subtitle=False, test=False):
        if not subtitle and not test and not info.get('is_ready'):
            return _download(self, name, info)
''', 1),
        ('''            if self.params.get('ignoreerrors') is True:
                self.report_error(e)
                return infodict
''', '''            if self.params.get('ignoreerrors') is True:
                self.report_error(e)
                return infodict
            if type(pp).__name__ in ('FFmpegMetadataPP', 'EmbedThumbnailPP', 'FFmpegEmbedSubtitlePP',
                                     'FFmpegThumbnailsConvertorPP', 'FFmpegSubtitlesConvertorPP'):
                self.report_warning(f'{pp.pp_key()}: {e}. The file stays without it')
                return infodict
''', 1),
    ),
    HTTP: (
        ('        request_extensions = {}\n', '''        watch = info_dict.get('watch')
        request_extensions = {'timeout': watch.timeout} if watch else {}
''', 1),
        ("ctx.block_size = self.params.get('buffersize', 1024)",
         "ctx.block_size = 65536 if watch else self.params.get('buffersize', 1024)", 1),
        ('''            request = Request(url, request_data, headers, extensions=request_extensions)
''', '''            if watch and watch.is_over:
                # Another part has failed. Not worth another try.
                raise IncompleteRead(0)
            request = Request(url, request_data, headers, extensions=request_extensions)
''', 1),
        # An error of a site that may not like several connections. One connection then goes on.
        ('''                elif err.status < 500 or err.status >= 600:
                    # Unexpected HTTP error
''', '''                elif err.status < 500 or err.status >= 600 or watch and watch.is_optional:
                    # Unexpected HTTP error
''', 1),
        ('''                data_len = int(data_len) + ctx.resume_len
''', '''                data_len = int(data_len) + ctx.resume_len
                if info_dict.get('size') not in (None, data_len):
                    # Not the part that was asked for
                    if os.path.exists(ctx.tmpfilename):
                        os.remove(ctx.tmpfilename)
                    raise IncompleteRead(data_len, info_dict['size'])
''', 1),
        ("RetryManager(self.params.get('retries'), self.report_retry)",
         "RetryManager(2 if watch and watch.is_optional else self.params.get('retries'), self.report_retry)", 1),
        ('    HTTPError,\n    TransportError,\n', '    HTTPError,\n    IncompleteRead,\n    TransportError,\n', 1),
        # A large block would hide for a long time that the connection has become slow.
        ('''                    block_size = self.best_block_size(after - before, len(data_block))
''', '''                    block_size = self.best_block_size(after - before, len(data_block))
                    if watch:
                        block_size = min(max(block_size, 16384), 131072)
''', 1),
        ('''                if data_len is not None and byte_counter == data_len:
                    break
''', '''                if data_len is not None and byte_counter == data_len:
                    break

                if watch and watch.should_reconnect(info_dict, now - start, byte_counter - ctx.resume_len):
                    # Goes on with a new connection at once. That is no error, and needs no pause.
                    close_stream()
                    ctx.data.close()
                    ctx.resume_len = byte_counter
                    raise NextFragment
''', 1),
    ),
    DASH: (
        ('''                'url': fragment_url,
            }
''', '''                'url': fragment_url,
                'byte_range': fragment.get('byte_range'),
            }
''', 1),
    ),
    # Connections that do not fit in here are closed after each part.
    NETWORK: (
        ('            max_retries=urllib3.util.retry.Retry(False),\n',
         '            max_retries=urllib3.util.retry.Retry(False),\n            pool_maxsize=32,\n', 1),
    ),
    FRAGMENTS: (
        ('class FragmentFD(FileDownloader):\n',
         'class FragmentFD(FileDownloader):\n    NEEDS_ALL_PARTS = True\n', 1),
        ('import contextlib\n', 'import collections\nimport contextlib\n', 1),
        ('import struct\nimport time\n', 'import struct\nimport threading\nimport time\n', 1),
        ('''            'downloader_options': info_dict.get('downloader_options', {}),
''', '''            'downloader_options': info_dict.get('downloader_options', {}),
            'watch': ctx.get('watch'),
            'size': traverse_obj(info_dict, ('fragments', ctx['fragment_index'] - 1, 'size')),
''', 1),
        # The other parts are not needed any more.
        ('''                self.report_error(f'fragment {frag_index} not found, unable to continue')
''', '''                ctx['watch'].is_over = True
                self.report_error(f'fragment {frag_index} not found, unable to continue')
''', 1),
        ('''        ctx['started'] = time.time()
''', '''        ctx['started'] = time.time()
        ctx['watch'] = _Watch(info_dict, self.params.get('concurrent_fragment_downloads') or 1)
''', 1),
        ('''                progress.thread_reset()
''', '''                progress.thread_reset()
                ctx['watch'].on_finished(s.get('downloaded_bytes'), s.get('elapsed'))
            ctx['watch'].look(progress.downloaded)
''', 1),
        ('''            with tpe or concurrent.futures.ThreadPoolExecutor(max_workers) as pool:
''', '''            with tpe or concurrent.futures.ThreadPoolExecutor(max_workers) as pool:
                ctx['watch'].pool = pool
''', 1),
        # yt-dlp leaves out what it cannot get. A file of a known size has to be complete.
        ("if not self.params.get('skip_unavailable_fragments', True):",
         "if not self.params.get('skip_unavailable_fragments', True) or info_dict.get('filesize'):", 1),
        # The size, if it is known. Otherwise yt-dlp counts parts that have only begun as finished
        # ones, and its guess is far too high at first.
        ('''                estimated_size = (
''', '''                finished = progress.downloaded - sum(progress._thread_sizes.values())
                estimated_size = info_dict.get('filesize') or (
                    finished / (state['fragment_index'] or 1) * total_frags) or (
''', 1),
        # After a pause, parts that come later in the file can already be there.
        ('''        progress = ProgressCalculator(resume_len)
''', '''        import glob
        resume_len += sum(
            os.path.getsize(part) for part in glob.glob(glob.escape(ctx['tmpfilename']) + '-Frag*')
            if not part.endswith('.part'))
        progress = ProgressCalculator(resume_len)
''', 1),
        ('''                    if not self._download_fragment(
                            ctx, fragment['url'], info_dict, headers, info_dict.get('request_data')):
''', '''                    if not ctx['watch'].download(
                            self._download_fragment, frag_index,
                            ctx, fragment['url'], info_dict, headers, info_dict.get('request_data')):
''', 1),
        # A link that YouTube refuses stays refused. The app then gets a new one.
        ('''                except (HTTPError, IncompleteRead) as err:
''', '''                except (HTTPError, IncompleteRead) as err:
                    # The server may not like so many connections.
                    ctx['watch'].top = ctx['watch'].threads
                    if ctx['watch'].is_optional or getattr(err, 'status', None) == 403 and (
                            info_dict.get('filesize') or YOUTUBE in fragment['url']):
                        raise
''', 1),
        ("state['total_bytes_estimate'] = progress.total",
         "state['total_bytes' if info_dict.get('filesize') else 'total_bytes_estimate'] = progress.total",
         1),
    ),
    EXTERNAL: (
        ('''        with Popen(args, stdin=subprocess.PIPE, env=env) as proc:
            if piped:
''', '''        report = info_dict.get('is_live') and not piped and tmpfilename != '-'
        if report:
            args[1:1] = ['-nostats', '-stats_period', '1', '-progress', 'pipe:1']
        with Popen(args, stdin=subprocess.PIPE, stdout=subprocess.PIPE if report else None,
                   env=env) as proc:
            if report:
                threading.Thread(
                    target=_report_recording, args=(proc.stdout, self.to_screen), daemon=True).start()
            if piped:
''', 1),
        ('import tempfile\nimport time\n', 'import tempfile\nimport threading\nimport time\n', 1),
    ),
    FFMPEG: (
        # Only needed to play a file while it loads from the web. For a large one it takes as long
        # as writing it a second time.
        ('''                args += ['-movflags', '+faststart']
''', '''                if sum(os.path.getsize(path) for path, _ in input_path_opts if path) < 100 << 20:
                    args += ['-movflags', '+faststart']
''', 1),
        ('import subprocess\nimport time\n', 'import subprocess\nimport threading\nimport time\n', 1),
        # ffmpeg takes "100%" in the name of a picture for the place of a number.
        ('''            if name == 'i':
                args.append('-i')
''', '''            if name == 'i':
                if '%' in file and file.endswith(('.jpg', '.jpeg', '.png', '.webp')):
                    args = ['-f', 'image2', '-pattern_type', 'none', *args]
                args.append('-i')
''', 1),
        ('''        _, stderr, returncode = Popen.run(
            cmd, text=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE, stdin=subprocess.PIPE)
        if returncode not in variadic(expected_retcodes):
''', '''        stderr, returncode = _run_and_report(cmd, self.to_screen)
        if returncode and 'codec not currently supported in container' in stderr and '0' in cmd:
            # Captions of US television. They are in the picture as well.
            stderr, returncode = _run_and_report([*cmd[:-1], '-map', '-0:s', cmd[-1]], self.to_screen)
        if returncode not in variadic(expected_retcodes):
''', 1),
        ('''        self.run_ffmpeg_multiple_files(info['__files_to_merge'], temp_filename, args)
        os.rename(temp_filename, filename)
''', '''        _merge_all_at_once(self, info, temp_filename, args)
        os.rename(temp_filename, filename)
''', 1),
        ('''        if info['ext'] not in self.SUPPORTED_EXTS:
            self.to_screen(f'Subtitles can only''', '''        if '__merged_subtitles' in info:
            subtitles = info.pop('__merged_subtitles')
            return [] if self._already_have_subtitle else subtitles, info
        if info['ext'] not in self.SUPPORTED_EXTS:
            self.to_screen(f'Subtitles can only''', 1),
        ('''        self._fixup_chapters(info)
        filename, metadata_filename = info['filepath'], None
''', '''        if info.pop('__merged_metadata', False):
            return [], info
        self._fixup_chapters(info)
        filename, metadata_filename = info['filepath'], None
''', 1),
    ),
    EJS: (
        ('_ENABLE_PREPROCESSED_PLAYER_CACHE = False', '_ENABLE_PREPROCESSED_PLAYER_CACHE = True', 1),
        # A new solver must not get the player that an old one has prepared.
        ("f'player:{player_url}'", "f'player:{self._SCRIPT_VERSION}:{player_url}'", 2),
    ),
    VIDEO: (
        ("_load_player_data_from_cache('sts', player_url)",
         "_load_player_data_from_cache('sts', player_url, use_disk_cache=True)", 1),
        ("_store_player_data_to_cache(sts, 'sts', player_url)",
         "_store_player_data_to_cache(sts, 'sts', player_url, use_disk_cache=True)", 1),
    ),
}
WATCH = '''

YOUTUBE = '.googlevideo.com/'
NO_LIMIT = 1000
# So many parts show that a server can be asked for parts.
PROVEN = 4


class _Watch:
    \"\"\"Looks after the connections of one download\"\"\"
    SECONDS = 2
    FAST_ENOUGH = 5 << 19  # 2.5 MB/s for each connection

    def __init__(self, info, threads):
        is_youtube = YOUTUBE in (info.get('url') or '')
        # A download in parts from a site that did not ask for it. One connection works as well.
        self.is_optional = bool(info.get('is_optional'))
        self.is_over = False
        self.first_timeout = 6 if is_youtube else 8 if self.is_optional else 15
        # Many sites give each connection only a little, whatever the phone can take.
        self.threads = threads
        self.most = self.top = max(threads, 24 if is_youtube else 32 if self.is_optional else 16)
        self.pool, self.lock = None, threading.Lock()
        self.limit, self.running, self.waiting, self.refused = NO_LIMIT, set(), set(), set()
        self.free, self.refused_at = threading.Condition(), 0
        # The caller has this list too.
        self.done = info.get('done') or []
        self.time, self.bytes, self.best = 0, 0, 0
        self.speeds = collections.deque(maxlen=12)

    @property
    def timeout(self):
        # The server has shown that it can answer faster.
        return 6 if len(self.speeds) >= 4 else self.first_timeout

    def look(self, downloaded):
        \"\"\"Adds connections while they are slow, until that does not help any more\"\"\"
        if self.pool is None or time.monotonic() - self.time < self.SECONDS:
            return
        with self.lock:
            now = time.monotonic()
            seconds, speed = now - self.time, (downloaded - self.bytes) / (now - self.time)
            if seconds < self.SECONDS or self.threads >= self.top or self.limit < NO_LIMIT:
                return
            is_first, self.time, self.bytes = not self.time, now, downloaded
            if is_first:
                return
            if speed < self.best * 0.6:
                # The server was fast only at the beginning. More connections can help now.
                self.most, self.best = self.top, 0
            if self.threads >= self.most:
                return
            if speed < self.best * 1.15:
                self.most = self.threads
                return
            self.best = speed
            if speed / self.threads < self.FAST_ENOUGH:
                self._add(min(self.threads, self.most - self.threads))

    def _add(self, count):
        try:
            self.pool._max_workers += count
            for _ in range(count):
                self.pool._adjust_thread_count()
            self.threads += count
        except AttributeError:
            # Another version of Python
            self.top = self.threads

    def download(self, fetch, part, *args):
        \"\"\"Gets one part. When the server does not like so many connections, there will be fewer\"\"\"
        failures = 0
        while True:
            self._wait_for_turn(part)
            try:
                return fetch(*args)
            except (HTTPError, IncompleteRead):
                if not self._can_do_with_fewer(part):
                    self.is_over = self.is_over or self.is_optional
                    raise
            except DownloadError:
                # The server has sent other parts. This one deserves some more time.
                failures += 1
                if not self.is_optional or self.is_over or len(self.done) <= PROVEN or failures > 3:
                    self.is_over = self.is_over or self.is_optional
                    raise
            finally:
                with self.free:
                    self.running.discard(part)
                    self.free.notify_all()
            time.sleep(2 * failures or 0.5)

    def _wait_for_turn(self, part):
        with self.free:
            self.waiting.add(part)
            # The first part is the next one to be written.
            while not self.is_over and (len(self.running) >= self.limit or part != min(self.waiting)):
                self.free.wait(1)
            self.waiting.remove(part)
            self.running.add(part)
            self.free.notify_all()

    def _can_do_with_fewer(self, part):
        if not self.is_optional or self.is_over:
            return False
        with self.free:
            now, is_second_time = time.monotonic(), part in self.refused
            self.refused.add(part)
            if is_second_time and not self.speeds and self.running <= self.refused:
                # Not too many: the server does not answer anyone.
                return False
            # All that were too many are refused at the same time.
            if now - self.refused_at > 1:
                if self.limit == 1:
                    return False
                self.limit, self.refused_at = max(min(self.limit, len(self.running)) // 2, 1), now
            return True

    def on_finished(self, size, seconds):
        if size and seconds:
            self.speeds.append(size / seconds)
            self.done.append(size)

    def should_reconnect(self, part, seconds, size):
        if seconds < 3 or len(self.speeds) < 4 or part.get('reconnects', 0) >= 3:
            return False
        if size / seconds > sorted(self.speeds)[len(self.speeds) // 2] / 4:
            return False
        part['reconnects'] = part.get('reconnects', 0) + 1
        return True
'''
IN_PARTS = '''

from .downloader import get_suitable_downloader
from .downloader.fragment import PROVEN, FragmentFD
from .networking import Request as _Request
from .utils import parse_http_range, parse_qs, update_url_query, urljoin

# Paused downloads count in parts of this size.
PART_SIZE = 2 << 20
PART_LINKS = re.compile(r'https://[^/]+\\.googlevideo\\.com/videoplayback\\?')


def _download(ydl, name, info):
    proxy = ydl.params.get('proxy')
    # The app gives both options when the file may come without the proxy.
    if proxy and ydl.params.get('geo_verification_proxy') == proxy and _works_without_proxy(ydl, info):
        ydl.to_screen('[download] This file does not need the proxy')
        exit_code = ydl._download_retcode
        try:
            result = _download_fast(ydl, name, {**info, 'http_headers': _without_proxy(info)})
            if result[0]:
                return result
        except Exception as error:
            ydl.to_screen(f'[download] {error}')
        ydl.to_screen('[download] Going on through the proxy')
        ydl._download_retcode = exit_code
    return _download_fast(ydl, name, info)


def _without_proxy(info):
    return {**(info.get('http_headers') or {}), 'Ytdl-request-proxy': '__noproxy__'}


def _works_without_proxy(ydl, info):
    \"\"\"Whether the server sends the same file to this country. Compares only its first bytes\"\"\"
    if (info.get('is_live') or info.get('request_data') or info.get('section_start')
            or info.get('section_end') or get_suitable_downloader(info, ydl.params).__name__
            not in ('HttpFD', 'HlsFD', 'DashSegmentsFD')):
        return False
    direct, through_proxy = _without_proxy(info), info.get('http_headers') or {}
    try:
        url = _first_piece(ydl, info, direct)
        if not url:
            return False
        here = _start_of(ydl, url, direct)
        return bool(here[1]) and here == _start_of(ydl, url, through_proxy)
    except Exception:
        return False


def _first_piece(ydl, info, headers):
    if info.get('fragments'):
        piece = info['fragments'][0]
        return piece.get('url') or urljoin(info.get('fragment_base_url'), piece.get('path'))
    if info.get('protocol') != 'm3u8_native':
        return info['url'] if info.get('protocol') in ('http', 'https') else None
    request = _Request(info['url'], headers=headers, extensions={'timeout': 6})
    with contextlib.closing(ydl.urlopen(request)) as response:
        address, lines = response.url, response.read().decode('utf-8', 'replace').splitlines()
    # The key of a protected stream may be looked after more closely than the stream.
    if not lines or '#EXTM3U' not in lines[0] or any(
            line.startswith('#EXT-X-KEY') and 'METHOD=NONE' not in line for line in lines):
        return None
    return next((urljoin(address, line) for line in lines if line.strip() and line[0] != '#'), None)


def _start_of(ydl, url, headers):
    headers = {**headers, 'Range': 'bytes=0-1023', 'Accept-Encoding': 'identity'}
    request = _Request(url, headers=headers, extensions={'timeout': 6})
    with contextlib.closing(ydl.urlopen(request)) as response:
        size = parse_http_range(response.headers.get('Content-Range'))[2]
        return size or response.headers.get('Content-Length'), response.read(1024)


def _download_fast(ydl, name, info):
    parts, exit_code = _in_parts(ydl, name, info), ydl._download_retcode
    # Not empty, else it would not be the same list in the end.
    done = [0]
    try:
        result = ydl.dl(name, {**parts, 'is_ready': True, 'done': done})
        if result[0] or not parts.get('is_optional') or len(done) > PROVEN:
            return result
    except Exception:
        # What is there already is kept for the next try. aria2c would begin again.
        if not parts.get('is_optional') or len(done) > PROVEN:
            raise
    ydl.to_screen('[download] Going on without parts')
    # Nothing has failed yet.
    ydl._download_retcode = exit_code
    # What is there so far has no gaps. The parts after it are not needed any more.
    folder, start = os.path.split(f'{name}.part-Frag')
    for file in os.listdir(folder or '.'):
        if file.startswith(start):
            os.remove(os.path.join(folder, file))
    if os.path.exists(f'{name}.ytdl'):
        os.remove(f'{name}.ytdl')
    return ydl.dl(name, {**info, 'is_ready': True})


def _in_parts(ydl, name, info):
    \"\"\"The same download as a list of small parts, or unchanged if that is not possible

    Also when aria2c is on. It asks each connection for a long piece of the file, and many servers
    are only fast at the beginning of an answer. It gets what cannot be loaded in parts.
    \"\"\"
    url = info.get('url') or ''
    is_youtube = PART_LINKS.match(url)
    other_downloader = ydl.params.get('external_downloader') or {}
    if (info.get('protocol') not in ('http', 'https') or info.get('fragments')
            or info.get('is_live') or info.get('request_data') or info.get('impersonate')
            or info.get('section_start') or info.get('section_end')
            or (ydl.params.get('concurrent_fragment_downloads') or 1) < 2
            or isinstance(other_downloader, str)
            or not getattr(FragmentFD, 'NEEDS_ALL_PARTS', False)
            or not _can_go_on_in_parts(name)):
        return info
    if is_youtube:
        size = info.get('filesize') or int_or_none(parse_qs(url).get('clen', [None])[0])
    else:
        size = _size_if_parts_work(ydl, info)
    if not size or size < 2 * PART_SIZE:
        return info
    ranges = [(start, min(start + PART_SIZE, size)) for start in range(0, size, PART_SIZE)]
    return {
        **info,
        'protocol': 'http_dash_segments',
        'filesize': size,
        'downloader_options': {},
        'is_optional': not is_youtube,
        'fragments': [{
            'url': update_url_query(url, {'range': f'{start}-{end - 1}'}),
            'size': end - start,
        } if is_youtube else {
            'url': url,
            'byte_range': {'start': start, 'end': end},
            'size': end - start,
        } for start, end in ranges],
    }


def _size_if_parts_work(ydl, info):
    headers = {**(info.get('http_headers') or {}), 'Range': 'bytes=0-1', 'Accept-Encoding': 'identity'}
    try:
        with contextlib.closing(ydl.urlopen(_Request(info['url'], headers=headers))) as response:
            start, end, size = parse_http_range(response.headers.get('Content-Range'))
            return size if response.status == 206 and (start, end) == (0, 1) else None
    except Exception:
        return None


def _can_go_on_in_parts(name):
    unfinished = f'{name}.part'
    if not os.path.exists(unfinished):
        return True
    try:
        with open(f'{name}.ytdl', encoding='utf-8') as file:
            count = json.load(file)['downloader']['current_fragment']['index']
        # A download that was stopped while it wrote has a piece of the next part at the end.
        if os.path.getsize(unfinished) < count * PART_SIZE:
            return False
        os.truncate(unfinished, count * PART_SIZE)
    except (OSError, ValueError, KeyError):
        # It was begun in one piece.
        return False
    return True
'''
ALL_AT_ONCE = '''

def _run_and_report(cmd, to_screen):
    """Runs ffmpeg and prints how much of the length of its longest input is done"""
    seconds = 0

    def report():
        shown = time.monotonic()
        for line in process.stdout:
            name, _, value = line.strip().partition('=')
            now = time.monotonic()
            if name == 'out_time_us' and value.isdigit() and seconds and now - shown >= 0.5:
                shown = now
                to_screen(f'{min(int(value) / 10000 / seconds, 100):.1f}%')

    # The options are global ones, so their place does not matter to ffmpeg.
    cmd = [cmd[0], '-nostats', '-stats_period', '0.5', '-progress', 'pipe:1', *cmd[1:]]
    messages = []
    with Popen(cmd, text=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
               stdin=subprocess.PIPE) as process:
        process.stdin.close()
        reporter = threading.Thread(target=report, daemon=True)
        reporter.start()
        for line in process.stderr:
            messages.append(line)
            length = re.match(r'  Duration: (\\d+):(\\d+):(\\d+)', line)
            if length:
                hours, minutes, rest = map(int, length.groups())
                seconds = max(seconds, hours * 3600 + minutes * 60 + rest)
        reporter.join()
        process.wait()
    return ''.join(messages), process.returncode


def _merge_all_at_once(merger, info, target, options):
    """Merges, and adds the subtitles and the metadata that later steps would add"""
    files = info['__files_to_merge']
    metadata_file = replace_extension(info['filepath'], 'meta')
    try:
        more_files, more_options = _what_later_steps_add(merger, info, metadata_file)
        merger.run_ffmpeg_multiple_files([*files, *more_files], target, [*options, *more_options])
    except Exception as error:
        # The steps then do their work themselves. That always works, it only takes longer.
        merger.report_warning(f'{error}. Trying again without subtitles and metadata')
        info.pop('__merged_subtitles', None)
        info.pop('__merged_metadata', None)
        merger.run_ffmpeg_multiple_files(files, target, options)
    finally:
        if os.path.exists(metadata_file):
            os.remove(metadata_file)


def _what_later_steps_add(merger, info, metadata_file):
    position, files, options = len(info['__files_to_merge']), [], []
    steps = merger._downloader._pps['post_process']
    # These change the file or its chapters before the other steps are due.
    is_final = info['ext'] in ('mp4', 'mkv') and not any(
        type(step).__name__ in ('ModifyChaptersPP', 'FFmpegExtractAudioPP')
        or isinstance(step, FFmpegVideoConvertorPP)
        and resolve_mapping(info['ext'], step.mapping)[0] not in (None, info['ext'])
        for step in steps)
    if is_final:
        for step in steps:
            if isinstance(step, FFmpegEmbedSubtitlePP):
                files += _add_subtitles(info, position, options)
        for step in steps:
            if isinstance(step, FFmpegMetadataPP) and not step._add_infojson:
                _add_metadata(step, info, position, files, options, metadata_file)
    return files, options


def _add_subtitles(info, position, options):
    subtitles = info.get('requested_subtitles') or {}
    if not subtitles or not all(
            sub['ext'] in ('vtt', 'srt') and os.path.exists(sub.get('filepath') or '')
            for sub in subtitles.values()):
        return []
    for i, (language, sub) in enumerate(subtitles.items()):
        options += ['-map', f'{position + i}:0',
                    f'-metadata:s:s:{i}', f'language={ISO639Utils.short2long(language) or language}']
        if sub.get('name'):
            options += [f'-metadata:s:s:{i}', f'handler_name={sub["name"]}',
                        f'-metadata:s:s:{i}', f'title={sub["name"]}']
    if info['ext'] == 'mp4':
        options += ['-c:s', 'mov_text']
    info['__merged_subtitles'] = [sub['filepath'] for sub in subtitles.values()]
    return info['__merged_subtitles']


def _add_metadata(step, info, position, files, options, metadata_file):
    chapters = info.get('chapters')
    if step._add_chapters and chapters:
        if not chapters[-1].get('end_time'):
            chapters[-1]['end_time'] = step._get_real_video_duration(info['__files_to_merge'][0])
        # Writes the file.
        list(step._get_chapter_opts(chapters, metadata_file))
        options += ['-map_metadata', str(position + len(files))]
        files.append(metadata_file)
    if step._add_metadata:
        options += itertools.chain(*step._get_metadata_opts(info))
    info['__merged_metadata'] = True
'''
RECORDING = '''

def _report_recording(lines, to_screen):
    values = {}
    for line in lines:
        name, _, value = line.decode().strip().partition('=')
        values[name] = int(value) if value.isdigit() else 0
        if name == 'progress' and values.get('total_size'):
            to_screen(f'[live] {values["total_size"]} {values.get("out_time_us", 0) // 1000000}')
'''
ADDITIONS = {EXTERNAL: RECORDING, DOWNLOAD: IN_PARTS, FRAGMENTS: WATCH, FFMPEG: ALL_AT_ONCE}
EXTRACTORS = 'yt_dlp/extractor/'
COMMON_EXTRACTORS = {
    '__init__.py', 'common.py', 'commonmistakes.py', 'commonprotocols.py', 'extractors.py',
    'generic.py', 'lazy_extractors.py', 'openload.py',
}


def is_needed_by_every_run(name):
    if not name.endswith('.py') or name == '__main__.py':
        return False
    if not name.startswith(EXTRACTORS):
        return True
    name = name[len(EXTRACTORS):]
    return name.startswith('youtube/') or name in COMMON_EXTRACTORS


def change(name, source):
    changes = CHANGES.get(name)
    if not changes:
        return source
    text = source.decode()
    if any(text.count(old) != count for old, _, count in changes):
        return source
    for old, new, _ in changes:
        text = text.replace(old, new)
    return (text + ADDITIONS.get(name, '')).encode()


def main(original, copy):
    with open(copy, 'wb') as file:
        file.write(b'#!/usr/bin/env python3\n')
    with zipfile.ZipFile(original) as old, zipfile.ZipFile(copy, 'a', zipfile.ZIP_DEFLATED) as new:
        for name in old.namelist():
            source = change(name, old.read(name))
            new.writestr(name, source)
            if is_needed_by_every_run(name):
                code = compile(source, name, 'exec', dont_inherit=True)
                source_hash = importlib.util.source_hash(source)
                new.writestr(name + 'c', bootstrap._code_to_hash_pyc(code, source_hash, False))


main(*sys.argv[1:])
