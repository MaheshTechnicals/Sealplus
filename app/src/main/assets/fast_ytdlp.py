"""Writes a faster copy of yt-dlp's zip file. Usage: fast_ytdlp.py <yt-dlp> <copy>

1. yt-dlp contains only source files, which Python compiles again at every start. The copy also has
   the compiled files of everything that every run needs.
2. yt-dlp can keep YouTube's player, which takes most of the time of reading a video. This is off
   because yt-dlp does not delete old players. The app does that itself (FastYtDlp.kt).
3. YouTube sends the first megabytes of each request fast and the rest slowly. The copy asks for
   small parts, and for as many at once as "Multi-threaded download" says.
4. To join picture and sound, yt-dlp wrote the whole file up to six times: for the sound, the
   subtitles and the metadata, each time once more to move the index to the start. The copy does
   all of it at once, and says how far it is.

A change that does not fit the version of yt-dlp is left out. The rest still works.
"""
import importlib._bootstrap_external as bootstrap
import importlib.util
import sys
import zipfile

EJS = 'yt_dlp/extractor/youtube/jsc/_builtin/ejs.py'
DOWNLOAD = 'yt_dlp/YoutubeDL.py'
FRAGMENTS = 'yt_dlp/downloader/fragment.py'
FFMPEG = 'yt_dlp/postprocessor/ffmpeg.py'
VIDEO = 'yt_dlp/extractor/youtube/_video.py'
CHANGES = {
    DOWNLOAD: (
        ('''    def dl(self, name, info, subtitle=False, test=False):
''', '''    def dl(self, name, info, subtitle=False, test=False):
        if not subtitle and not test:
            info = _in_parts(self, name, info)
''', 1),
    ),
    FRAGMENTS: (
        ('class FragmentFD(FileDownloader):\n',
         'class FragmentFD(FileDownloader):\n    NEEDS_ALL_PARTS = True\n', 1),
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
                    if getattr(err, 'status', None) == 403 and (
                            info_dict.get('filesize') or '.googlevideo.com/' in fragment['url']):
                        raise
''', 1),
        ("state['total_bytes_estimate'] = progress.total",
         "state['total_bytes' if info_dict.get('filesize') else 'total_bytes_estimate'] = progress.total",
         1),
    ),
    FFMPEG: (
        # Only needed to play a file while it loads from the web. For a large one it takes as long
        # as writing it a second time.
        ('''                args += ['-movflags', '+faststart']
''', '''                if sum(os.path.getsize(path) for path, _ in input_path_opts if path) < 100 << 20:
                    args += ['-movflags', '+faststart']
''', 1),
        ('import subprocess\nimport time\n', 'import subprocess\nimport threading\nimport time\n', 1),
        ('''        _, stderr, returncode = Popen.run(
            cmd, text=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE, stdin=subprocess.PIPE)
        if returncode not in variadic(expected_retcodes):
''', '''        stderr, returncode = _run_and_report(cmd, self.to_screen)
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
IN_PARTS = '''

from .downloader.fragment import FragmentFD
from .utils import update_url_query

# Paused downloads count in parts of this size.
PART_SIZE = 2 << 20
PART_LINKS = re.compile(r'https://[^/]+\\.googlevideo\\.com/videoplayback\\?')


def _in_parts(ydl, name, info):
    \"\"\"The same download as a list of small parts, or unchanged if that is not possible\"\"\"
    size, url = info.get('filesize'), info.get('url') or ''
    other_downloader = ydl.params.get('external_downloader') or {}
    if (not size or size < 2 * PART_SIZE or not PART_LINKS.match(url) or info.get('fragments')
            or info.get('protocol') not in ('http', 'https')
            or info.get('section_start') or info.get('section_end')
            or (ydl.params.get('concurrent_fragment_downloads') or 1) < 2
            or isinstance(other_downloader, str) or 'http' in other_downloader
            or not getattr(FragmentFD, 'NEEDS_ALL_PARTS', False)
            or not _can_go_on_in_parts(name)):
        return info
    starts = range(0, size, PART_SIZE)
    return {
        **info,
        'protocol': 'http_dash_segments',
        'downloader_options': {},
        'fragments': [{
            'url': update_url_query(url, {'range': f'{start}-{min(start + PART_SIZE, size) - 1}'}),
        } for start in starts],
    }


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
ADDITIONS = {DOWNLOAD: IN_PARTS, FFMPEG: ALL_AT_ONCE}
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
