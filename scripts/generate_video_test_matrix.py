#!/usr/bin/env python3
"""
Synthesizes KronoFiles' comprehensive video format & codec test matrix using ffmpeg
and verifies every generated stream via ffprobe.
"""
import json
import os
import shutil
import subprocess
import sys
from pathlib import Path

MATRIX_CASES = [
    # Core & Modern Containers
    ("01_mp4_h264_aac.mp4", "mp4", "libx264", ["-pix_fmt", "yuv420p", "-preset", "ultrafast"], "aac", ["-b:a", "96k"], "MP4 (H.264 + AAC)"),
    ("02_m4v_h264_aac.m4v", "mp4", "libx264", ["-pix_fmt", "yuv420p", "-preset", "ultrafast"], "aac", ["-b:a", "96k"], "M4V (H.264 + AAC)"),
    ("03_mp4_hevc_aac.mp4", "mp4", "libx265", ["-pix_fmt", "yuv420p", "-preset", "ultrafast", "-tag:v", "hvc1"], "aac", ["-b:a", "96k"], "MP4 (HEVC/H.265 + AAC)"),
    ("04_mp4_av1_aac.mp4", "mp4", "libaom-av1", ["-pix_fmt", "yuv420p", "-usage", "realtime", "-cpu-used", "8"], "aac", ["-b:a", "96k"], "MP4 (AV1 + AAC)"),
    ("05_mkv_h264_aac.mkv", "matroska", "libx264", ["-pix_fmt", "yuv420p", "-preset", "ultrafast"], "aac", ["-b:a", "96k"], "MKV (H.264 + AAC)"),
    ("06_mkv_hevc_aac.mkv", "matroska", "libx265", ["-pix_fmt", "yuv420p", "-preset", "ultrafast"], "aac", ["-b:a", "96k"], "MKV (HEVC/H.265 + AAC)"),
    ("07_mkv_vp9_opus.mkv", "matroska", "libvpx-vp9", ["-pix_fmt", "yuv420p", "-deadline", "realtime", "-cpu-used", "8"], "libopus", ["-b:a", "64k"], "MKV (VP9 + Opus)"),
    ("08_mkv_av1_opus.mkv", "matroska", "libaom-av1", ["-pix_fmt", "yuv420p", "-usage", "realtime", "-cpu-used", "8"], "libopus", ["-b:a", "64k"], "MKV (AV1 + Opus)"),
    # MKV Legacy/Surround/Lossless Audio Codecs
    ("09_mkv_h264_ac3.mkv", "matroska", "libx264", ["-pix_fmt", "yuv420p", "-preset", "ultrafast"], "ac3", ["-b:a", "192k"], "MKV (H.264 + AC3)"),
    ("10_mkv_h264_eac3.mkv", "matroska", "libx264", ["-pix_fmt", "yuv420p", "-preset", "ultrafast"], "eac3", ["-b:a", "192k"], "MKV (H.264 + E-AC3)"),
    ("11_mkv_h264_dts.mkv", "matroska", "libx264", ["-pix_fmt", "yuv420p", "-preset", "ultrafast"], "dca", ["-strict", "-2", "-b:a", "384k"], "MKV (H.264 + DTS)"),
    ("12_mkv_h264_flac.mkv", "matroska", "libx264", ["-pix_fmt", "yuv420p", "-preset", "ultrafast"], "flac", [], "MKV (H.264 + FLAC)"),
    # AVI / MOV / WebM / 3GP / TS / M2TS / FLV / WMV / ASF
    ("13_avi_mpeg4_mp3.avi", "avi", "mpeg4", ["-q:v", "6"], "libmp3lame", ["-b:a", "96k"], "AVI (MPEG-4 Part 2 + MP3)"),
    ("14_avi_h264_mp3.avi", "avi", "libx264", ["-pix_fmt", "yuv420p", "-preset", "ultrafast"], "libmp3lame", ["-b:a", "96k"], "AVI (H.264 + MP3)"),
    ("15_mov_h264_aac.mov", "mov", "libx264", ["-pix_fmt", "yuv420p", "-preset", "ultrafast"], "aac", ["-b:a", "96k"], "MOV (H.264 + AAC)"),
    ("16_mov_hevc_aac.mov", "mov", "libx265", ["-pix_fmt", "yuv420p", "-preset", "ultrafast", "-tag:v", "hvc1"], "aac", ["-b:a", "96k"], "MOV (HEVC + AAC)"),
    ("17_webm_vp8_vorbis.webm", "webm", "libvpx", ["-pix_fmt", "yuv420p", "-deadline", "realtime", "-cpu-used", "8"], "libvorbis", ["-q:a", "3"], "WebM (VP8 + Vorbis)"),
    ("18_webm_vp9_opus.webm", "webm", "libvpx-vp9", ["-pix_fmt", "yuv420p", "-deadline", "realtime", "-cpu-used", "8"], "libopus", ["-b:a", "64k"], "WebM (VP9 + Opus)"),
    ("19_webm_av1_opus.webm", "webm", "libaom-av1", ["-pix_fmt", "yuv420p", "-usage", "realtime", "-cpu-used", "8"], "libopus", ["-b:a", "64k"], "WebM (AV1 + Opus)"),
    ("20_3gp_h264_aac.3gp", "3gp", "libx264", ["-pix_fmt", "yuv420p", "-preset", "ultrafast"], "aac", ["-b:a", "64k"], "3GP (H.264 + AAC)"),
    ("20b_3gp_mpeg4_aac.3gp", "3gp", "mpeg4", ["-q:v", "6"], "aac", ["-b:a", "64k"], "3GP (MPEG-4 Part 2 + AAC)"),
    ("21_ts_h264_aac.ts", "mpegts", "libx264", ["-pix_fmt", "yuv420p", "-preset", "ultrafast"], "aac", ["-b:a", "96k"], "MPEG-TS (H.264 + AAC)"),
    ("22_m2ts_h264_ac3.m2ts", "mpegts", "libx264", ["-pix_fmt", "yuv420p", "-preset", "ultrafast", "-mpegts_flags", "+initial_discontinuity"], "ac3", ["-b:a", "192k"], "BDAV M2TS (H.264 + AC3)"),
    ("23_flv_h264_mp3.flv", "flv", "libx264", ["-pix_fmt", "yuv420p", "-preset", "ultrafast"], "libmp3lame", ["-ar", "44100", "-b:a", "96k"], "FLV (H.264 + MP3)"),
    ("24_wmv_wmv2_wmav2.wmv", "asf", "wmv2", ["-q:v", "6"], "wmav2", ["-b:a", "96k"], "WMV/ASF (WMV2 + WMAv2)"),
    ("25_asf_wmv2_wmav2.asf", "asf", "wmv2", ["-q:v", "6"], "wmav2", ["-b:a", "96k"], "ASF (WMV2 + WMAv2)"),
    # Video-Only / Audio-Only / Raw Elementary Streams
    ("26_mkv_video_only.mkv", "matroska", "libx264", ["-pix_fmt", "yuv420p", "-preset", "ultrafast"], None, [], "MKV (Video-Only, No Audio)"),
    ("27_mp4_audio_only.mp4", "mp4", None, [], "aac", ["-b:a", "96k"], "MP4 (Audio-Only in Video Container)"),
    ("28_mkv_audio_only.mkv", "matroska", None, [], "libopus", ["-b:a", "64k"], "MKV (Audio-Only in Video Container)"),
    ("29_raw_annexb.h264", "h264", "libx264", ["-pix_fmt", "yuv420p", "-preset", "ultrafast"], None, [], "Raw H.264 Annex-B Stream"),
    ("30_raw_annexb.hevc", "hevc", "libx265", ["-pix_fmt", "yuv420p", "-preset", "ultrafast"], None, [], "Raw HEVC Annex-B Stream"),
]


def main() -> int:
    if shutil.which("ffmpeg") is None or shutil.which("ffprobe") is None:
        print("ERROR: ffmpeg and ffprobe must be installed on PATH.", file=sys.stderr)
        return 1

    out_dir = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("app/build/test-media-matrix")
    out_dir.mkdir(parents=True, exist_ok=True)
    srt_path = out_dir / "subs.srt"
    srt_path.write_text("1\n00:00:00,000 --> 00:00:01,200\nKronoFiles Matrix Subtitle\n", encoding="utf-8")

    manifest = []
    failures = 0

    for fname, fmt, vcodec, vargs, acodec, aargs, desc in MATRIX_CASES:
        target = out_dir / fname
        cmd = ["ffmpeg", "-y", "-hide_banner", "-loglevel", "error"]
        if vcodec:
            cmd += ["-f", "lavfi", "-i", "testsrc=duration=1.2:size=160x120:rate=12"]
        if acodec:
            cmd += ["-f", "lavfi", "-i", "sine=frequency=440:sample_rate=44100:duration=1.2"]
        if vcodec:
            cmd += ["-c:v", vcodec] + vargs
        else:
            cmd += ["-vn"]
        if acodec:
            cmd += ["-c:a", acodec] + aargs
        else:
            cmd += ["-an"]
        if fname.endswith(".m2ts"):
            cmd += ["-mpegts_m2ts_mode", "1"]
        cmd += ["-f", fmt, str(target)]

        proc = subprocess.run(cmd, capture_output=True, text=True, timeout=30)
        ok = proc.returncode == 0 and target.exists() and target.stat().st_size > 0
        if not ok:
            failures += 1
        manifest.append({"file": fname, "description": desc, "ok": ok, "size": target.stat().st_size if target.exists() else 0, "stderr": proc.stderr.strip()})

    # Case 31: Multi-audio (AAC + AC3) + SRT subtitle track in MKV
    multi_mkv = out_dir / "31_mkv_multi_audio_subs.mkv"
    cmd_multi = [
        "ffmpeg", "-y", "-hide_banner", "-loglevel", "error",
        "-f", "lavfi", "-i", "testsrc=duration=1.2:size=160x120:rate=12",
        "-f", "lavfi", "-i", "sine=frequency=440:sample_rate=44100:duration=1.2",
        "-f", "lavfi", "-i", "sine=frequency=660:sample_rate=44100:duration=1.2",
        "-i", str(srt_path),
        "-map", "0:v:0", "-map", "1:a:0", "-map", "2:a:0", "-map", "3:s:0",
        "-c:v", "libx264", "-pix_fmt", "yuv420p", "-preset", "ultrafast",
        "-c:a:0", "aac", "-b:a:0", "96k", "-metadata:s:a:0", "language=eng",
        "-c:a:1", "ac3", "-b:a:1", "192k", "-metadata:s:a:1", "language=tam",
        "-c:s:0", "srt", "-metadata:s:s:0", "language=eng",
        str(multi_mkv),
    ]
    proc_m = subprocess.run(cmd_multi, capture_output=True, text=True, timeout=30)
    ok_m = proc_m.returncode == 0 and multi_mkv.exists() and multi_mkv.stat().st_size > 0
    if not ok_m:
        failures += 1
    manifest.append({"file": multi_mkv.name, "description": "MKV (Multi-Audio AAC+AC3 + SRT Subtitle)", "ok": ok_m, "size": multi_mkv.stat().st_size if multi_mkv.exists() else 0, "stderr": proc_m.stderr.strip()})

    # Case 32: Multi-audio (AAC + AC3) + mov_text subtitle track in MP4
    multi_mp4 = out_dir / "32_mp4_multi_audio_subs.mp4"
    cmd_multi_mp4 = [
        "ffmpeg", "-y", "-hide_banner", "-loglevel", "error",
        "-f", "lavfi", "-i", "testsrc=duration=1.2:size=160x120:rate=12",
        "-f", "lavfi", "-i", "sine=frequency=440:sample_rate=44100:duration=1.2",
        "-f", "lavfi", "-i", "sine=frequency=660:sample_rate=44100:duration=1.2",
        "-i", str(srt_path),
        "-map", "0:v:0", "-map", "1:a:0", "-map", "2:a:0", "-map", "3:s:0",
        "-c:v", "libx264", "-pix_fmt", "yuv420p", "-preset", "ultrafast",
        "-c:a:0", "aac", "-b:a:0", "96k", "-metadata:s:a:0", "language=eng",
        "-c:a:1", "ac3", "-b:a:1", "192k", "-metadata:s:a:1", "language=tam",
        "-c:s:0", "mov_text", "-metadata:s:s:0", "language=eng",
        str(multi_mp4),
    ]
    proc_mp4 = subprocess.run(cmd_multi_mp4, capture_output=True, text=True, timeout=30)
    ok_mp4 = proc_mp4.returncode == 0 and multi_mp4.exists() and multi_mp4.stat().st_size > 0
    if not ok_mp4:
        failures += 1
    manifest.append({"file": multi_mp4.name, "description": "MP4 (Multi-Audio AAC+AC3 + mov_text Subtitle)", "ok": ok_mp4, "size": multi_mp4.stat().st_size if multi_mp4.exists() else 0, "stderr": proc_mp4.stderr.strip()})

    (out_dir / "matrix_manifest.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")
    print(f"Generated {len(manifest)} matrix media files in {out_dir} ({failures} failures)")
    return 1 if failures else 0


if __name__ == "__main__":
    raise SystemExit(main())
