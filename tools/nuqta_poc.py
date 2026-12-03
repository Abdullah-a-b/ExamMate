"""Run the desktop Nuqta experiment. Requires pdftoppm, PyMuPDF, Pillow and llama-mtmd-cli.
Pass paths to the local PDF, official Q4_K_M GGUF and f16 vision projector.
Outputs stay local. Use a new output folder for each run.
"""
import argparse
import hashlib
import io
import json
import subprocess
import time
from pathlib import Path

PROMPT = ("Convert this document to Markdown: headings, paragraphs, lists and tables in "
          "reading order. Include only the diacritics visible in the image.")


def images(pdf, dest, mode):
    if mode == "pages":
        prefix = dest / "page"
        subprocess.run(["pdftoppm", "-scale-to", "1500", "-jpeg", pdf, prefix], check=True)
        yield from sorted(dest.glob("page-*.jpg"), key=lambda p: int(p.stem.split("-")[-1]))
        return

    import pymupdf
    from PIL import Image

    seen = set()
    with pymupdf.open(pdf) as doc:
        for page in doc:
            for index, image in enumerate(page.get_images(), 1):
                data = doc.extract_image(image[0])["image"]
                key = hashlib.sha256(data).digest()
                if key in seen:
                    continue
                seen.add(key)
                path = dest / f"photo-{page.number + 1}-{index}.jpg"
                with Image.open(io.BytesIO(data)) as source:
                    rgb = source.convert("RGB")
                    rgb.thumbnail((1250, 1664))
                    rgb.save(path, quality=94)
                yield path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("pdf", "model", "mmproj", "cli", "out"):
        parser.add_argument("--" + name, required=True, type=Path)
    parser.add_argument("--mode", choices=("pages", "photos"), required=True)
    args = parser.parse_args()
    args.out.mkdir(parents=True, exist_ok=False)
    results = []
    for image in images(args.pdf, args.out, args.mode):
        command = [args.cli, "-m", args.model, "--mmproj", args.mmproj, "--image", image,
                   "-p", PROMPT, "--temp", "0", "-n", "4096", "-c", "8192", "-t", "6"]
        with image.with_suffix(".txt").open("wb") as out, image.with_suffix(".log").open("wb") as log:
            start = time.perf_counter()
            result = subprocess.run(command, stdout=out, stderr=log, check=False)
            results.append(dict(image=image.name, exit_code=result.returncode, seconds=time.perf_counter()-start))
        (args.out / "timing.json").write_text(json.dumps(results, indent=2), encoding="utf-8")
        result.check_returncode()


if __name__ == "__main__":
    main()
