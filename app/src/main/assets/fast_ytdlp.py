"""Writes a faster copy of yt-dlp's zip file. Usage: fast_ytdlp.py <yt-dlp> <copy>

1. yt-dlp contains only source files, which Python compiles again at every start. The copy also has
   the compiled files of everything that every run needs.
2. yt-dlp can keep YouTube's player, which takes most of the time of reading a video. This is off
   because yt-dlp does not delete old players. The app does that itself (FastYtDlp.kt).
3. YouTube sends the first megabytes of each request fast and the rest slowly, and many other
   sites limit each connection. The copy asks for small parts, several at once. A server that is
   fast but takes long to answer, such as Google Drive, is asked for several parts in one go.
4. Some servers are far away or busy. The copy then uses more connections, as long as that helps,
   and replaces a connection that hangs or is much slower than the others.
5. A live stream is recorded by ffmpeg, which kept to itself how much it has. The copy prints it.
6. To join picture and sound, yt-dlp wrote the whole file up to six times: for the sound, the
   subtitles and the metadata, each time once more to move the index to the start. The copy does
   all of it at once, and says how far it is.
7. A file that is there is not given up because its picture or its metadata cannot be added, or
   because it cannot be turned into another kind of file.
8. Many sites look at the country only for their pages. The file then comes without the proxy of the
   user, which is faster and does not use up the data of their plan.
9. yt-dlp gives up the whole video when the site refuses one of its subtitles. YouTube does that
   with its machine translations, for a minute after someone opened it for the first time. The copy
   asks as a visitor of an earlier run, and never gives up the video for a subtitle.

A change that does not fit the version of yt-dlp is left out. The rest still works.
"""
import importlib._bootstrap_external as bootstrap
import importlib.util
import sys
import zipfile

EJS = 'yt_dlp/extractor/youtube/jsc/_builtin/ejs.py'
DOWNLOAD = 'yt_dlp/YoutubeDL.py'
FRAGMENTS = 'yt_dlp/downloader/fragment.py'
PARTS = 'yt_dlp/downloader/parts.py'
HTTP = 'yt_dlp/downloader/http.py'
EXTERNAL = 'yt_dlp/downloader/external.py'
NETWORK = 'yt_dlp/networking/_requests.py'
FFMPEG = 'yt_dlp/postprocessor/ffmpeg.py'
VIDEO = 'yt_dlp/extractor/youtube/_video.py'
WEBVTT = 'yt_dlp/webvtt.py'
CHANGES = {
    DOWNLOAD: (
        ('''    def dl(self, name, info, subtitle=False, test=False):
''', '''    def dl(self, name, info, subtitle=False, test=False):
        if not subtitle and not test and not info.get('is_ready'):
            return _download(self, name, info)
''', 1),
        ('''        fd = get_suitable_downloader(info, params, to_stdout=(name == '-'))(self, params)
''', '''        # aria2c does not say why it fails, and does nothing for files this small.
        fd = (PartsFD if info.get('in_parts') else get_suitable_downloader(
            info, {**params, 'external_downloader': None} if subtitle else params,
            to_stdout=(name == '-')))(self, params)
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
        # A site can refuse subtitles. That must not cost the user the video.
        ('''            except (DownloadError, ExtractorError, OSError, ValueError, *network_exceptions) as err:
                msg = f'Unable to download video subtitles for {sub_lang!r}: {err}'
''', '''            except (DownloadError, ExtractorError, OSError, ValueError, *network_exceptions) as err:
                if '__refused_subtitles' in info_dict:
                    info_dict['__refused_subtitles'][sub_lang] = err
                    continue
                msg = f'Unable to download video subtitles for {sub_lang!r}: {err}'
''', 1),
        ('''    def close(self):
        self.save_cookies()
''', '''    def close(self):
        self.save_cookies()
        try:
            _keep_visitor(self)
        except Exception as error:
            self.write_debug(f'The visitor is not kept: {error}')
''', 1),
        ('''        sub_files = self._write_subtitles(info_dict, temp_filename)
        if sub_files is None:
            return
        files_to_move.update(dict(sub_files))
''', '''        subtitles = _Subtitles(self, info_dict, temp_filename)
        files_to_move.update(subtitles.get_first())
''', 1),
        ('''        if self.params.get('skip_download'):
            info_dict['filepath'] = temp_filename
''', '''        if self.params.get('skip_download'):
            files_to_move.update(subtitles.get_rest())
            info_dict['filepath'] = temp_filename
''', 1),
        ('''                fixup()
                try:
                    replace_info_dict(self.post_process(dl_filename, info_dict, files_to_move))
''', '''                fixup()
                files_to_move.update(subtitles.get_rest())
                try:
                    replace_info_dict(self.post_process(dl_filename, info_dict, files_to_move))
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
    # Connections that do not fit in here are closed after each part.
    NETWORK: (
        ('            max_retries=urllib3.util.retry.Retry(False),\n',
         '            max_retries=urllib3.util.retry.Retry(False),\n            pool_maxsize=32,\n', 1),
    ),
    FRAGMENTS: (
        ('import contextlib\n', 'import collections\nimport contextlib\n', 1),
        ('import struct\nimport time\n', 'import struct\nimport threading\nimport time\n', 1),
        ('''            'downloader_options': info_dict.get('downloader_options', {}),
''', '''            'downloader_options': info_dict.get('downloader_options', {}),
            'watch': ctx.get('watch'),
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
        # A link that YouTube refuses stays refused. The app then gets a new one.
        ('''                except (HTTPError, IncompleteRead) as err:
''', '''                except (HTTPError, IncompleteRead) as err:
                    # The server may not like so many connections.
                    ctx['watch'].top = ctx['watch'].threads
                    if getattr(err, 'status', None) == 403 and (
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
    WEBVTT: (
        # An empty line inside a text breaks it off. As a player does, only leave out what is behind
        # it, not the whole file.
        ('''        block = CueBlock.parse(parser)
        if block:
            yield block
            continue

        raise ParseError(parser)
''', '''        block = CueBlock.parse(parser)
        if block:
            yield block
            continue

        parser.consume(re.compile(r'[^\\r\\n]+'))
''', 1),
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
            # Captions of US television are in the picture as well. Others are kept: MP4 has its own
            # kind of subtitles.
            change = ['-map', '-0:s'] if 'eia_608' in stderr else ['-c:s', 'mov_text']
            stderr, returncode = _run_and_report([*cmd[:-1], *change, cmd[-1]], self.to_screen)
        if returncode not in variadic(expected_retcodes):
''', 1),
        # MP4 cannot hold everything, for example the fonts of subtitles. The file is good as it is.
        ('''        self.run_ffmpeg(filename, outpath, self._options(target_ext))

        info['filepath'] = outpath
''', '''        try:
            self.run_ffmpeg(filename, outpath, self._options(target_ext))
        except FFmpegPostProcessorError as error:
            if self._ACTION != 'remuxing':
                raise
            if os.path.exists(outpath):
                os.remove(outpath)
            self.report_warning(f'{error}. The file stays {source_ext}')
            return [], info

        info['filepath'] = outpath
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


class _Watch:
    \"\"\"Looks after the connections of one download\"\"\"
    SECONDS = 2
    FAST_ENOUGH = 5 << 19  # 2.5 MB/s for each connection

    def __init__(self, info, threads):
        is_youtube = YOUTUBE in (info.get('url') or '')
        self.is_over = False
        self.first_timeout = 6 if is_youtube else 15
        # Many sites give each connection only a little, whatever the phone can take.
        self.threads = threads
        self.most = self.top = max(threads, 24 if is_youtube else 16)
        self.pool, self.lock = None, threading.Lock()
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
            if seconds < self.SECONDS or self.threads >= self.top:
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

    def on_finished(self, size, seconds):
        if size and seconds:
            self.speeds.append(size / seconds)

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
from .downloader.parts import (
    PART_SIZE, PROVEN, PageInstead, PartsFD, give_up, page_instead, prepare, state_file)
from .networking import Request as _Request
from .utils import parse_http_range, parse_qs, urljoin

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
        if result[0] or parts.get('in_parts') != 'other' or len(done) > PROVEN:
            return result
    except Exception as error:
        # What is there already is kept for the next try. aria2c would begin again.
        if parts.get('in_parts') != 'other' or len(done) > PROVEN or isinstance(error, PageInstead):
            raise
    ydl.to_screen('[download] Going on without parts')
    # Nothing has failed yet.
    ydl._download_retcode = exit_code
    give_up(f'{name}.part')
    return ydl.dl(name, {**info, 'is_ready': True})


def _in_parts(ydl, name, info):
    \"\"\"The same download for PartsFD, or unchanged if that is not possible\"\"\"
    part = f'{name}.part'
    size = _size_for_parts(ydl, info, os.path.exists(state_file(part)))
    if not size or not prepare(part, size):
        # A single connection cannot go on with a file that has gaps.
        give_up(part)
        return info
    return {
        **info,
        'filesize': size,
        'downloader_options': {},
        'in_parts': 'youtube' if PART_LINKS.match(info['url']) else 'other',
    }


def _size_for_parts(ydl, info, has_begun):
    \"\"\"The size of a file that can be loaded in parts, else None

    Also when aria2c is on. It asks each connection for a long piece of the file, and many servers
    are only fast at the beginning of an answer. It gets what cannot be loaded in parts.
    \"\"\"
    url = info.get('url') or ''
    other_downloader = ydl.params.get('external_downloader') or {}
    if (info.get('protocol') not in ('http', 'https') or info.get('fragments')
            or info.get('is_live') or info.get('request_data') or info.get('impersonate')
            or info.get('section_start') or info.get('section_end')
            or (ydl.params.get('concurrent_fragment_downloads') or 1) < 2
            or isinstance(other_downloader, str)):
        return None
    if PART_LINKS.match(url):
        size = info.get('filesize') or int_or_none(parse_qs(url).get('clen', [None])[0])
    else:
        size = _size_if_parts_work(ydl, info, has_begun)
    return size if size and size >= 2 * PART_SIZE else None


def _size_if_parts_work(ydl, info, has_begun):
    headers = {**(info.get('http_headers') or {}), 'Range': 'bytes=0-1', 'Accept-Encoding': 'identity'}
    try:
        with contextlib.closing(ydl.urlopen(_Request(info['url'], headers=headers))) as response:
            start, end, size = parse_http_range(response.headers.get('Content-Range'))
            if response.status == 206 and (start, end) == (0, 1):
                return size
            page = page_instead(response)
    except Exception:
        if has_begun:
            # Parts have worked before. What is there is worth another try.
            raise
        return None
    if page:
        # It would be saved as the video.
        raise page
    return None
'''
NEW_FILE = '''import collections
import contextlib
import os
import re
import threading
import time

from .common import FileDownloader
from ..networking import Request
from ..networking.exceptions import HTTPError, IncompleteRead, TransportError
from ..utils import DownloadError, parse_http_range, update_url_query
from ..utils.progress import ProgressCalculator

PART_SIZE = 2 << 20
# Up to 32 MB with one request
MOST_AT_ONCE = 16
# So many parts show that a server can be asked for parts.
PROVEN = 4
NO_LIMIT = 1000
TO_DO, RUNNING, DONE = range(3)


class NotThePart(TransportError):
    \"\"\"The answer is not what was asked for\"\"\"


class PageInstead(TransportError):
    \"\"\"The site sent a page, which says itself what is wrong. Another try gets the same page\"\"\"


def page_instead(answer):
    if 'html' not in (answer.headers.get('Content-Type') or ''):
        return None
    try:
        text = answer.read(20000).decode('utf-8', 'replace').lstrip()
    except Exception:
        return None
    title = text[:1] == '<' and re.search('<title>([^<]+)', text)
    return PageInstead(f'The site sent a page instead of the file: {title[1].strip()}') if title else None


class PartsFD(FileDownloader):
    \"\"\"Gets one file with several connections, each of which writes to its own place in the file

    A file for each part would be simpler. But in the Downloads folder of a phone, making, renaming
    and deleting a file takes longer than filling it. "<file>.part-done" says which parts are there.
    \"\"\"
    FAST_ENOUGH = 5 << 19  # 2.5 MB/s for each connection

    def real_download(self, filename, info):
        self.info, self.size, self.is_youtube = info, info['filesize'], info['in_parts'] == 'youtube'
        self.threads = self.params.get('concurrent_fragment_downloads') or 1
        # Many sites give each connection only a little, whatever the phone can take.
        self.most = self.top = max(self.threads, 24 if self.is_youtube else 32)
        self.rate_limit = self.params.get('ratelimit')
        self.at_once, self.most_at_once = 1, 1 if self.is_youtube or self.rate_limit else MOST_AT_ONCE
        self.lock = threading.Condition()
        self.is_over, self.error = False, None
        self.running, self.idle, self.limit, self.refused_at = set(), 0, NO_LIMIT, 0
        self.refused, self.failures = set(), collections.Counter()
        self.waits, self.speeds = collections.deque(maxlen=8), collections.deque(maxlen=12)
        self.reconnects, self.slow_at = collections.Counter(), collections.deque(maxlen=3)
        self.try_more_at, self.patience, self.usual_wait = 0, 15, 0
        self.looked_at, self.bytes, self.best = 0, 0, 0
        self.received, self.began, self.last_data = 0, time.monotonic(), time.monotonic()
        # The caller looks at this.
        self.finished = info.get('done', [])

        name = self.temp_name(filename)
        self.report_destination(filename)
        self.file = os.open(name, os.O_RDWR | os.O_CREAT, 0o666)
        self.state = _open_state(name, self.size)
        marks = os.pread(self.state, -(-self.size // PART_SIZE), len(_head(self.size)))
        self.parts = [DONE if mark == 49 else TO_DO for mark in marks]
        self.have = [self._length(part) if state == DONE else 0 for part, state in enumerate(self.parts)]
        self.downloaded, self.next, self.to_do = sum(self.have), 0, self.parts.count(TO_DO)
        progress = ProgressCalculator(self.downloaded)
        progress.total = self.size

        workers = []
        self._start(workers, self.threads)
        while any(worker.is_alive() for worker in workers) and not self.error:
            time.sleep(0.1)
            self._look(workers)
            progress.update(self.downloaded - progress._initial)
            self._hook_progress({
                'status': 'downloading', 'filename': filename, 'tmpfilename': name,
                'downloaded_bytes': self.downloaded, 'total_bytes': self.size,
                'speed': progress.speed.smooth or None, 'eta': progress.eta.smooth,
                'elapsed': progress.elapsed,
            }, info)
        for worker in workers:
            # Nobody may write to the file when others go on with it.
            worker.join(10)
        if any(worker.is_alive() for worker in workers):
            raise self.error or DownloadError('A connection does not end')
        if not self.error:
            os.truncate(self.file, self.size)
        os.close(self.file)
        os.close(self.state)
        if self.error:
            raise self.error
        os.remove(state_file(name))
        self.try_rename(name, filename)
        self._hook_progress({
            'status': 'finished', 'filename': filename, 'downloaded_bytes': self.size,
            'total_bytes': self.size, 'elapsed': time.monotonic() - self.began,
        }, info)
        return True

    def _length(self, part):
        return min(self.size - part * PART_SIZE, PART_SIZE)

    def _start(self, workers, count):
        for _ in range(count):
            workers.append(threading.Thread(target=self._work, daemon=True))
            workers[-1].start()

    def _look(self, workers):
        \"\"\"Adds connections while they are slow, until that does not help any more\"\"\"
        now = time.monotonic()
        seconds = now - self.looked_at
        if seconds < 2 or self.threads >= self.top or self.limit < NO_LIMIT or self.rate_limit:
            return
        is_first, speed = not self.looked_at, (self.downloaded - self.bytes) / seconds
        self.looked_at, self.bytes = now, self.downloaded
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
            count = min(self.threads, self.most - self.threads)
            self.threads += count
            self._start(workers, count)

    def _work(self):
        try:
            while parts := self._take():
                self._get(parts)
        except BaseException as error:
            with self.lock:
                self.error = self.error or error
                self.is_over = True
                self.lock.notify_all()

    def _take(self):
        \"\"\"The next parts to get with one request, or none when there is nothing left\"\"\"
        with self.lock:
            while not self.is_over:
                while self.next < len(self.parts) and self.parts[self.next] == DONE:
                    self.next += 1
                if self.next == len(self.parts):
                    return None
                first = len(self.running) < self.limit and next(
                    (part for part in range(self.next, len(self.parts)) if self.parts[part] == TO_DO), None)
                if first is False or first is None:
                    # Another connection may leave something to this one.
                    self.idle += first is None
                    self.lock.wait(1)
                    self.idle -= first is None
                    continue
                # At the end, all connections should have something to do.
                last = first + max(min(self.at_once, self.to_do // self.threads), 1)
                taken = [first]
                while taken[-1] + 1 < min(last, len(self.parts)) and self.parts[taken[-1] + 1] == TO_DO:
                    taken.append(taken[-1] + 1)
                for part in taken:
                    self.parts[part] = RUNNING
                self.to_do -= len(taken)
                self.running.add(first)
                return taken
        return None

    def _get(self, parts):
        first, error = parts[0], None
        start, end = first * PART_SIZE + self.have[first], parts[-1] * PART_SIZE + self._length(parts[-1])
        asked_at = time.monotonic()
        try:
            with contextlib.closing(self._ask(start, end)) as answer:
                waited = time.monotonic() - asked_at
                count = 0
                while count < len(parts):
                    if not self._save(answer, parts[count]):
                        self._on_slower(count)
                        break
                    count += 1
                    self._share(parts, count)
                else:
                    self._learn(len(parts), waited, time.monotonic() - asked_at)
        except (HTTPError, TransportError) as problem:
            error = problem
        finally:
            with self.lock:
                together = len(self.running)
                self.running.discard(first)
                for part in parts:
                    if self.parts[part] == RUNNING:
                        self.parts[part] = TO_DO
                        self.to_do += 1
                self.lock.notify_all()
        if error and not self.is_over:
            time.sleep(self._pause_after(error, first, together))

    def _share(self, parts, count):
        \"\"\"Leaves half of what is still to come to a connection that has nothing to do\"\"\"
        with self.lock:
            left = len(parts) - count
            if not self.idle or self.to_do or left < 2 or len(self.speeds) < 4:
                return
            # The other one has to wait for the server first.
            seconds = left * PART_SIZE / sorted(self.speeds)[len(self.speeds) // 2]
            if seconds < 2 * self.usual_wait:
                return
            keep = count + (left + 1) // 2
            for part in parts[keep:]:
                self.parts[part] = TO_DO
            self.to_do += len(parts) - keep
            del parts[keep:]
            self.lock.notify_all()

    def _ask(self, start, end):
        url, headers = self.info['url'], {**self.info['http_headers'], 'Accept-Encoding': 'identity'}
        if self.is_youtube:
            url = update_url_query(url, {'range': f'{start}-{end - 1}'})
        else:
            headers['Range'] = f'bytes={start}-{end - 1}'
        # A server that has shown that it can answer gets less time.
        timeout = 6 if self.is_youtube or len(self.speeds) >= 4 else 8
        answer = self.ydl.urlopen(Request(url, headers=headers, extensions={'timeout': timeout}))
        size = answer.headers.get('Content-Length')
        if self.is_youtube and size == str(end - start) or not self.is_youtube and answer.status == 206 and (
                parse_http_range(answer.headers.get('Content-Range'))[:2] == (start, end - 1)):
            return answer
        with contextlib.closing(answer):
            raise page_instead(answer) or NotThePart(f'{size} bytes sent, {end - start} expected')

    def _save(self, answer, part):
        \"\"\"Writes one part. Returns False if a new connection should go on with it\"\"\"
        began, before = time.monotonic(), self.have[part]
        while (left := self._length(part) - self.have[part]) > 0:
            block = answer.read(min(left, 16384 if self.rate_limit else 131072))
            if not block:
                raise IncompleteRead(self.have[part], left)
            if self.is_over:
                return False
            position = part * PART_SIZE + self.have[part]
            while block:
                written = os.pwrite(self.file, block, position)
                block, position = block[written:], position + written
            now = time.monotonic()
            with self.lock:
                count = position - part * PART_SIZE - self.have[part]
                self.have[part] += count
                self.downloaded += count
                self.received += count
                self.last_data = now
                ahead = self.rate_limit and self.received / self.rate_limit - (now - self.began)
            if ahead and ahead > 0:
                time.sleep(min(ahead, 5))
            elif left > count and self._is_too_slow(part, now - began, self.have[part] - before):
                return False
        os.pwrite(self.state, b'1', len(_head(self.size)) + part)
        with self.lock:
            self.parts[part] = DONE
            self.speeds.append(max(self.have[part] - before, 1) / max(time.monotonic() - began, 0.001))
            self.finished.append(part)
        return True

    def _is_too_slow(self, part, seconds, size):
        \"\"\"Whether the other connections are much faster\"\"\"
        if seconds < 2 or len(self.speeds) < 4 or self.reconnects[part] >= 3:
            return False
        if size / seconds > sorted(self.speeds)[len(self.speeds) // 2] / 4:
            return False
        self.reconnects[part] += 1
        return True

    def _learn(self, count, waited, seconds):
        \"\"\"Asks for more at once while much of the time goes by before the server sends anything\"\"\"
        with self.lock:
            if self.most_at_once < MOST_AT_ONCE and 0 < self.try_more_at < time.monotonic():
                # It may have been the network. If not, the next try comes later.
                self.most_at_once *= 2
                self.patience *= 2
                self.try_more_at = time.monotonic() + self.patience
            self.usual_wait = waited
            if count < self.at_once:
                return
            self.waits.append(waited / seconds)
            usual = sorted(self.waits)[len(self.waits) // 2]
            if len(self.waits) < 4 or usual < 0.08:
                return
            self.at_once = min(self.at_once * (4 if usual > 0.3 else 2), self.most_at_once)
            self.waits.clear()

    def _on_slower(self, count):
        \"\"\"Some servers send only the first megabytes of each answer fast: then it is always the same part\"\"\"
        with self.lock:
            self.slow_at.append(count)
            if count and len(self.slow_at) == 3 and max(self.slow_at) - min(self.slow_at) <= 1:
                self.most_at_once = max(min(self.slow_at), 1)
                self.at_once = min(self.at_once, self.most_at_once)
                self.try_more_at = time.monotonic() + self.patience
                self.slow_at.clear()

    def _pause_after(self, error, part, together):
        \"\"\"How long to wait before the next try. Raises the error if that is no use\"\"\"
        with self.lock:
            now = time.monotonic()
            self.failures[part] += 1
            failures, status = self.failures[part], getattr(error, 'status', None)
            if isinstance(error, PageInstead):
                raise error
            if self.is_youtube:
                # A link that YouTube refuses stays refused. The app then gets a new one.
                if status == 403 or failures > 10:
                    raise error
                return min(2 ** failures / 2, 30)
            if isinstance(error, (HTTPError, NotThePart)):
                # The server may not like so many connections.
                is_second_time = part in self.refused
                self.refused.add(part)
                if is_second_time and not self.speeds and self.running <= self.refused:
                    # Not too many: the server does not answer anyone.
                    raise error
                # All that were too many are refused at the same time.
                if now - self.refused_at > 1:
                    if self.limit == 1:
                        raise error
                    self.limit, self.refused_at = max(min(self.limit, together) // 2, 1), now
                return 0.5
            # The network is gone, or the server does not want to go on.
            if failures > 2 and (len(self.finished) <= PROVEN or failures > 5 and now - self.last_data > 60):
                raise error
            return min(2 ** failures / 2, 8)


def state_file(name):
    return f'{name}-done'


def _head(size):
    return b'%020d\\n' % size


def _open_state(name, size):
    state = os.open(state_file(name), os.O_RDWR | os.O_CREAT, 0o666)
    count = -(-size // PART_SIZE)
    if os.pread(state, 21, 0) != _head(size) or os.fstat(state).st_size != 21 + count:
        os.truncate(state, 0)
        os.pwrite(state, _head(size) + b'0' * count, 0)
    return state


def prepare(name, size):
    \"\"\"Makes the parts out of what an earlier version, or a single connection, has left behind

    Returns False if it is not known what is there.\"\"\"
    if any(os.path.exists(f'{file}.aria2') for file in (name, name.removesuffix('.part'))):
        return False
    if os.path.exists(state_file(name)) or not os.path.exists(name):
        return True
    complete = min(os.path.getsize(name), size) // PART_SIZE
    index = re.compile(re.escape(os.path.basename(name)) + r'-Frag(\\d+)')
    folder = os.path.dirname(name) or '.'
    state, file = _open_state(name, size), os.open(name, os.O_RDWR)
    try:
        os.pwrite(state, b'1' * complete, 21)
        for entry in os.listdir(folder):
            part = index.fullmatch(entry)
            path = os.path.join(folder, entry)
            number = int(part[1]) - 1 if part else -1
            if number >= complete and os.path.getsize(path) == min(size - number * PART_SIZE, PART_SIZE):
                with open(path, 'rb') as content:
                    os.pwrite(file, content.read(), number * PART_SIZE)
                os.pwrite(state, b'1', 21 + number)
            if entry.startswith(f'{os.path.basename(name)}-Frag'):
                os.remove(path)
    finally:
        os.close(file)
        os.close(state)
    # The list of an earlier version
    with contextlib.suppress(FileNotFoundError):
        os.remove(f'{name.removesuffix(".part")}.ytdl')
    return True


def give_up(name):
    \"\"\"Keeps what is there without gaps, for a single connection to go on with\"\"\"
    if os.path.exists(state_file(name)):
        with open(state_file(name), 'rb') as state:
            marks = state.read()[21:]
        complete = len(marks) - len(marks.lstrip(b'1'))
        if os.path.exists(name):
            os.truncate(name, min(complete * PART_SIZE, os.path.getsize(name)))
        os.remove(state_file(name))
'''
SUBTITLES = '''
import glob
import math

YOUTUBE_SITE = 'https://www.youtube.com/'


class _Subtitles:
    \"\"\"Gets the subtitles of one video. A site that refuses some of them does not stop the video

    YouTube sends its machine translations only to visitors that it has known for a minute, and
    answers "Too Many Requests" to all others (yt-dlp issue 13831). For yt-dlp, each run is a new
    visitor. So the app keeps the one of an earlier run, which needs no waiting.
    \"\"\"
    WAIT = 62
    TRIES = 3

    def __init__(self, ydl, info, filename):
        self.ydl, self.info, self.filename = ydl, info, filename
        self.is_all = ydl.params.get('skip_download')
        self.rest, self.errors = {}, {}
        self.has_some = self.has_translation = False
        self.visitors = self._known_visitors()
        self.last_visitor = self.visitors[-1][1]
        self._leave_out_translations()

    def _option(self, site, name):
        return (self.ydl.params.get('extractor_args') or {}).get(site, {}).get(name, ())

    def _leave_out_translations(self):
        \"\"\"For automatic captions, yt-dlp ignores the option that turns the translations off\"\"\"
        wanted = self.info.get('requested_subtitles') or {}
        spoken = {language: sub for language, sub in wanted.items() if not _is_translation(sub)}
        if 'translated_subs' in self._option('youtube', 'skip') and spoken and len(spoken) < len(wanted):
            self.info['requested_subtitles'] = spoken

    def _known_visitors(self):
        \"\"\"Pairs of a time and cookies: from then on, YouTube knows this visitor long enough\"\"\"
        opened = self.info.get('epoch') or time.time()
        if self.ydl.params.get('cookiefile'):
            # The browser of the app has them for longer.
            return [(0, None), (opened + self.WAIT, None)]
        kept = {_name_of(visitor['cookies']): visitor for visitor in _kept_visitors(self.ydl).values()}
        visitors = [(visitor['since'] + self.WAIT, visitor['cookies']) for visitor in kept.values()]
        if self.ydl.cookiejar.get_cookies_for_url(YOUTUBE_SITE):
            visitors.append((opened + self.WAIT, None))
        return sorted(visitors, key=lambda visitor: visitor[0]) or [(opened + self.WAIT, None)]

    def get_first(self):
        subtitles = self.info.get('requested_subtitles')
        if not subtitles:
            return self.ydl._write_subtitles(self.info, self.filename) or ()
        self.rest = {language: sub for language, sub in subtitles.items() if _is_translation(sub)}
        files = self._get({language: sub for language, sub in subtitles.items() if language not in self.rest})
        if self.rest and self.visitors[0][0] <= time.time():
            files += self._get_as(self.visitors.pop(0)[1])
        return files

    def get_rest(self):
        if not self.rest:
            return ()
        # Other steps have replaced the entries in the meantime.
        self.rest = {language: self.info['requested_subtitles'][language] for language in self.rest}
        files = []
        for _ in range(self.TRIES - 1):
            broken = {language: sub for language, sub in self.rest.items() if not self._is_limited(language)}
            if not broken:
                break
            time.sleep(2)
            files += self._get(broken)
        # In a playlist, the first videos show whether waiting helps.
        may_wait, is_last = getattr(self.ydl, '_refused_videos', 0) < 2, False
        while any(map(self._is_limited, self.rest)):
            if self.visitors:
                ready, cookies = self.visitors.pop(0)
            elif self.is_all and may_wait and (self.has_translation or not self.has_some and not is_last):
                # Once more for what the user came for, and then for as long as something comes.
                is_last = True
                ready, cookies, self.has_translation = time.time() + self.WAIT, self.last_visitor, False
            else:
                break
            if ready > time.time():
                if not may_wait:
                    continue
                if self._leave_to_app():
                    break
                self._wait(ready)
            files += self._get_as(cookies)
        self._finish()
        for step in self.ydl._pps['before_dl']:
            if files and type(step).__name__ == 'FFmpegSubtitlesConvertorPP':
                self.info['__files_to_move'] = dict(files)
                self.info.update(self.ydl.run_pp(step, self.info))
                files = list(self.info.pop('__files_to_move').items())
        return files

    def _is_limited(self, language):
        return language not in self.errors or _is_limit(self.errors[language])

    def _get_as(self, cookies):
        \"\"\"Goes on for as long as this visitor gets something\"\"\"
        own = self._change_cookies(map(_to_cookie, cookies)) if cookies else None
        files, count = [], 0
        try:
            while self.rest and len(self.rest) != count:
                if count:
                    time.sleep(1)
                count = len(self.rest)
                files += self._get(self.rest)
        finally:
            if own is not None:
                self._change_cookies(own)
        if cookies and self.rest and any(map(_is_limit, self.errors.values())):
            _forget_visitor(self.ydl, cookies)
        return files

    def _change_cookies(self, cookies):
        jar = self.ydl.cookiejar
        old = [cookie for cookie in jar if cookie.domain.endswith('youtube.com')]
        for cookie in old:
            jar.clear(cookie.domain, cookie.path, cookie.name)
        for cookie in cookies:
            jar.set_cookie(cookie)
        return old

    def _get(self, subtitles):
        \"\"\"Saves these. Those that do not come are in self.rest then\"\"\"
        files = []
        # A refused translation must not hold up the others.
        waiting = dict(sorted(subtitles.items(), key=lambda entry: _is_translation(entry[1])))
        count = len(self.info['requested_subtitles'])
        for language, sub in list(waiting.items()):
            if count > 1:
                self.ydl.to_screen(f'[subtitles] {count - len({*self.rest, *waiting}) + 1}/{count}')
            refused = {}
            try:
                files += self.ydl._write_subtitles({
                    **self.info, 'requested_subtitles': {language: sub}, '__refused_subtitles': refused,
                }, self.filename) or ()
            except Exception as error:
                refused[language] = error
            if refused:
                name = subtitles_filename(self.filename, language, sub['ext'], self.info.get('ext'))
                for leftover in glob.glob(f'{glob.escape(name)}*'):
                    os.remove(leftover)
            self.errors.pop(language, None)
            if not refused:
                del waiting[language]
                self.has_some = True
                self.has_translation |= _is_translation(sub)
                continue
            self.errors.update(refused)
            if _is_limit(refused[language]) and _is_translation(sub):
                break  # The site would refuse the next ones as well.
        self.rest = {**{language: sub for language, sub in self.rest.items() if language not in subtitles}, **waiting}
        return files

    def _wait(self, until):
        while time.time() < until:
            self.ydl.to_screen(f'[subtitles] {math.ceil(until - time.time())}')
            time.sleep(min(1, max(until - time.time(), 0)))

    def _leave_to_app(self):
        \"\"\"The app gets them with a download of their own, so that the video is there at once\"\"\"
        is_part_of_video = any(type(step).__name__ == 'FFmpegEmbedSubtitlePP' for step in self.ydl._pps['post_process'])
        if self.is_all or is_part_of_video or 'later' not in self._option('seal', 'subtitles'):
            return False
        self.ydl.to_screen(f'[subtitles] Later: {", ".join(self.rest)}')
        self._leave_out_rest()
        return True

    def _leave_out_rest(self):
        self.info['requested_subtitles'] = {
            language: sub for language, sub in self.info['requested_subtitles'].items() if language not in self.rest}
        self.rest = {}

    def _finish(self):
        if not self.rest:
            return
        languages = ', '.join(self.rest)
        error = next(iter(self.errors.values()), '')
        self.ydl.to_screen(f'[subtitles] Refused: {languages}')
        self.ydl._refused_videos = getattr(self.ydl, '_refused_videos', 0) + 1
        self._leave_out_rest()
        if self.is_all and not self.has_some:
            self.ydl.report_error(f'The site refused the subtitles {languages}: {error}')


def _kept_visitors(ydl):
    \"\"\"The oldest one that still works, and the one of the last run\"\"\"
    kept = ydl.cache.load('youtube-visitor', 'visitors') or {}
    return {name: visitor for name, visitor in kept.items() if time.time() - visitor['since'] < 7 * 24 * 3600}


def _keep_visitor(ydl):
    \"\"\"Only the cookies that YouTube gives to everyone who opens it without an account\"\"\"
    if ydl.params.get('cookiefile') or ydl.params.get('cookiesfrombrowser'):
        return
    cookies = [{key: getattr(cookie, key) for key in ('name', 'value', 'domain', 'path', 'secure', 'expires')}
               for cookie in ydl.cookiejar.get_cookies_for_url(YOUTUBE_SITE)]
    kept = _kept_visitors(ydl)
    if not cookies or any(_name_of(visitor['cookies']) == _name_of(cookies) for visitor in kept.values()):
        return
    last = {'since': time.time(), 'cookies': cookies}
    ydl.cache.store('youtube-visitor', 'visitors', {'oldest': kept.get('oldest') or kept.get('last') or last, 'last': last})


def _forget_visitor(ydl, cookies):
    kept = _kept_visitors(ydl)
    ydl.cache.store('youtube-visitor', 'visitors', {
        name: visitor for name, visitor in kept.items() if _name_of(visitor['cookies']) != _name_of(cookies)})


def _name_of(cookies):
    values = {cookie['name']: cookie['value'] for cookie in cookies}
    return values.get('VISITOR_INFO1_LIVE') or str(sorted(values.items()))


def _to_cookie(cookie):
    return http.cookiejar.Cookie(
        0, cookie['name'], cookie['value'], None, False, cookie['domain'], True,
        cookie['domain'].startswith('.'), cookie['path'], True, cookie['secure'], cookie['expires'],
        cookie['expires'] is None, None, None, {})


def _is_translation(sub):
    return 'tlang=' in (sub.get('url') or '')


def _is_limit(error):
    return 'HTTP Error 429' in str(error)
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
ADDITIONS = {EXTERNAL: RECORDING, DOWNLOAD: IN_PARTS + SUBTITLES, FRAGMENTS: WATCH, FFMPEG: ALL_AT_ONCE}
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


def add_compiled(copy, name, source):
    code = compile(source, name, 'exec', dont_inherit=True)
    source_hash = importlib.util.source_hash(source)
    copy.writestr(name + 'c', bootstrap._code_to_hash_pyc(code, source_hash, False))


def main(original, copy):
    with open(copy, 'wb') as file:
        file.write(b'#!/usr/bin/env python3\n')
    with zipfile.ZipFile(original) as old, zipfile.ZipFile(copy, 'a', zipfile.ZIP_DEFLATED) as new:
        for name in old.namelist():
            source = change(name, old.read(name))
            new.writestr(name, source)
            if is_needed_by_every_run(name):
                add_compiled(new, name, source)
        new.writestr(PARTS, NEW_FILE)
        add_compiled(new, PARTS, NEW_FILE.encode())


main(*sys.argv[1:])
