"""Writes a faster copy of yt-dlp's zip file. Usage: fast_ytdlp.py <yt-dlp> <copy>

1. yt-dlp contains only source files, which Python compiles again at every start. The copy also has
   the compiled files of everything that every run needs.
2. yt-dlp can keep YouTube's player, which takes most of the time of reading a video. This is off
   because yt-dlp does not delete old players. The app does that itself (FastYtDlp.kt).

A change that does not fit the version of yt-dlp is left out. The rest still works.
"""
import importlib._bootstrap_external as bootstrap
import importlib.util
import sys
import zipfile

EJS = 'yt_dlp/extractor/youtube/jsc/_builtin/ejs.py'
VIDEO = 'yt_dlp/extractor/youtube/_video.py'
CHANGES = {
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
    return text.encode()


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
