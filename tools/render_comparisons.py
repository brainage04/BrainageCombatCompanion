#!/usr/bin/env python3
"""Make labelled 26.3/1.7 side-by-side comparisons from the real BM client captures."""
from pathlib import Path
import subprocess


def main():
    evidence = Path(__file__).resolve().parents[1] / "evidence"
    source = evidence / "screenshots"
    destination = evidence / "comparisons"
    destination.mkdir(exist_ok=True)
    font = subprocess.check_output(["fc-match", "sans", "-f", "%{file}"], text=True)
    modes = ("26_3", "1_7")
    for reference in sorted(source.glob("26_3-*.png")):
        state = reference.name.removeprefix("26_3-")
        view = ("crop=96:64:592:328,scale=400:267:flags=neighbor,format=rgb24,pad=400:291:0:24:color=black"
                if state == "cooldown-empty.png" else
                "scale=400:225,format=rgb24,pad=400:249:0:24:color=black")
        command = ["ffmpeg", "-nostdin", "-hide_banner", "-loglevel", "warning", "-filter_complex_threads", "1"]
        filters = []
        for column, mode in enumerate(modes):
            command.extend(["-threads", "1", "-i", str(source / f"{mode}-{state}")])
            filters.append(f"[{column}:v]{view},"
                           f"drawtext=fontfile='{font}':text='{mode.replace('_', '.')}':fontsize=16:fontcolor=white:x=8:y=2[p{column}]")
        filters.append("[p0][p1]hstack=inputs=2[out]")
        command.extend(["-filter_complex", ";".join(filters), "-map", "[out]", "-frames:v", "1", "-update", "1",
                        "-threads", "1", "-y", str(destination / state)])
        subprocess.run(command, check=True)
        print(destination / state, flush=True)


if __name__ == "__main__":
    main()
