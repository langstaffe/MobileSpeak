"""Build an offline component index with shared license texts."""
import json
import os
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
DISPLAY_NAMES = ("MobileSpeak", "tsclientlib", "Opus", "nnnoiseless", "DPDFNet",
           "Sherpa-ONNX", "ONNX Runtime", "Earshot", "Rubato", "KissFFT", "Oboe")
NAMES = {name.lower(): name for name in DISPLAY_NAMES}
NAMES.update({"sherpaonnx": "Sherpa-ONNX", "onnxruntime": "ONNX Runtime",
              "realfft": "RealFFT", "nlohmannjson": "nlohmann/json"})


def runtime_packages(targets):
    cargo = Path(os.environ.get("CARGO_HOME", Path.home() / ".cargo")) / "bin/cargo"
    executable = str(cargo) if cargo.exists() else "cargo"
    packages = {}
    direct = set()
    for target in targets:
        # Metadata includes features requested by dev-dependencies. Ask Cargo for
        # the actual normal dependency tree, then use metadata to find its files.
        def run(command, *args):
            return subprocess.check_output(
                [executable, command, "--locked", "--offline", *args],
                cwd=ROOT / "native", text=True,
            )

        tree = run("tree", "-p", "mobilespeak_core", "--target", target,
                   "--edges", "normal,no-proc-macro", "--prefix", "depth",
                   "--format", " {p}", "--color", "never")
        required = set()
        for line in tree.splitlines():
            depth, name, version, *_ = line.split()
            if depth != "0":
                key = (name, version[1:])
                required.add(key)
                if depth == "1":
                    direct.add(key)
        metadata = json.loads(run("metadata", "--format-version", "1", "--filter-platform", target))
        matched = set()
        for package in metadata["packages"]:
            key = (package["name"], package["version"])
            if key in required:
                matched.add(key)
                packages[package["id"]] = package
        if not required or required != matched:
            raise ValueError(f"Cannot resolve runtime licenses for {target}: {required - matched}")
    return packages.values(), direct


def license_files(package):
    folder = Path(package["manifest_path"]).parent
    files = sorted(p for p in folder.iterdir() if p.is_file() and
                   p.name.upper().startswith(("LICENSE", "LICENCE", "COPYING", "NOTICE")))
    options = (package["license"] or "").replace("/", " OR ").split(" OR ")
    # Select MIT only for a simple alternative. Retain notices and combined obligations.
    if set(options) == {"MIT", "Apache-2.0"} and (folder / "LICENSE-MIT").is_file():
        files = [p for p in files if p.name != "LICENSE-APACHE"]
    if files:
        return files
    name = package["name"]
    if name == "git-testament":
        return [ROOT / "licenses/git-testament-BSD.txt"]
    if name in ("ts-bookkeeping", "tsproto-packets", "tsproto-structs", "tsproto-types"):
        return [ROOT / "licenses/tsclientlib-MIT.txt"]
    if name in ("earshot", "realfft"):
        return [ROOT / "licenses/audio" / (NAMES[name] + "-MIT.txt")]
    if "Apache-2.0" in options:
        return [ROOT / "licenses/tsclientlib-APACHE.txt"]
    raise ValueError(f"Missing license for {name}")


def chunks(text):
    # Keep large notices readable without laying out the whole file at once.
    chunk = ""
    # Reflow wrapped prose, preserving paragraph, list and attribution boundaries.
    text = re.sub(r"(?<=[a-zA-Z,])\n[ \t]*(?=[A-Za-z])(?!Copyright\b)", " ", text)
    for line in text.splitlines(keepends=True):
        if chunk and len(chunk) + len(line) > 2000:
            yield chunk.rstrip()
            chunk = ""
        while len(line) > 2000:
            cut = line.rfind(" ", 0, 2000)
            if cut < 1:
                break
            yield line[:cut]
            line = line[cut + 1:]
        chunk += line
    if chunk:
        yield chunk.rstrip()


def bundle(targets, output):
    texts = []
    indices = {}
    components = {}

    def add(name, body):
        key = " ".join(body.split())
        if not key:
            raise ValueError(f"Empty license for {name}")
        if key not in indices:
            indices[key] = len(texts)
            texts.append(list(chunks(body.strip())))
        ids = components.setdefault(name, [])
        if indices[key] not in ids:
            ids.append(indices[key])

    add("MobileSpeak", (ROOT / "LICENSE").read_text())
    notices = (ROOT / "THIRD_PARTY_NOTICES.md").read_text()
    add("Third-party notices", re.sub(r"^#+ ", "", notices, flags=re.MULTILINE)
        .replace("`", "").replace("\n  ", " "))
    packages, direct = runtime_packages(targets)
    # The app embeds the model and calls Sherpa directly. Its FFT and ONNX
    # libraries, and libopus brought in by audiopus_sys, are transitive.
    primary = {"DPDFNet", "Sherpa-ONNX"}
    android = any("android" in target for target in targets)
    if android:
        primary.update(("Oboe", "libc++"))
        # build_android_core.sh stages libc++_shared.so directly from the NDK.
        revision = os.environ.get("MOBILESPEAK_NDK_VERSION", "28.2.13676358")
        notice = ROOT / "licenses/android" / f"libc++-{revision}.txt"
        add("libc++", notice.read_text(encoding="utf-8"))
    for path in sorted((ROOT / "licenses").rglob("*")):
        if not path.is_file() or path.name.startswith("."):
            continue
        if path.parent == ROOT / "licenses/android" or path.name == "git-testament-BSD.txt":
            continue
        if path.name.startswith("oboe-") and not android:
            continue
        stem = path.name.split("-")[0]
        add(NAMES.get(stem.lower(), stem), path.read_text(encoding="utf-8-sig"))
    # Group versions by display name. add() retains every distinct notice.
    for package in sorted(packages, key=lambda p: (p["name"], p["version"])):
        name = package["name"]
        title = NAMES.get(name, name)
        if (name, package["version"]) in direct:
            primary.add(title)
        for path in license_files(package):
            add(title, path.read_text(encoding="utf-8-sig"))

    if android:
        # Android modules verified against their published POMs (including inherited
        # licenses). Reuse the standard Apache text already bundled for Oboe.
        reviewed = set((ROOT / "tool/android-apache-2.0.txt").read_text().splitlines())
        apache = (ROOT / "licenses/oboe-Apache-2.0.txt").read_text()
        add("Google Material Symbols Rounded", apache)
        for entry in os.environ.get("MOBILESPEAK_ANDROID_LIBRARIES", "").splitlines():
            depth, coordinate = entry.split(":", 1)
            if coordinate == "com.google.oboe:oboe:1.9.3":
                continue
            if coordinate not in reviewed:
                raise ValueError(f"Review the Android license for {coordinate} before packaging")
            group, name, _ = coordinate.split(":")
            # Distinguish unrelated libraries such as Rust tracing and AndroidX tracing.
            title = f"{group}:{name}" if name in components else name
            if depth == "direct":
                primary.add(title)
            add(title, apache)

    def component(name):
        return {"name": name, "sections": [{"id": index} for index in components[name]]}

    others = components.keys() - primary - {"MobileSpeak", "Third-party notices"}
    catalog = {
        "primary": [component("MobileSpeak")] + [component(n) for n in sorted(primary, key=str.lower)],
        "others": [component(n) for n in sorted(others, key=str.lower)],
        "notices": component("Third-party notices"),
        "texts": texts,
    }
    output.parent.mkdir(parents=True, exist_ok=True)
    payload = json.dumps(catalog, ensure_ascii=False).encode("utf-8")
    if not output.exists() or output.read_bytes() != payload:
        output.write_bytes(payload)


if __name__ == "__main__":
    if len(sys.argv) < 3:
        sys.exit("usage: package_licenses.py TARGET [TARGET ...] OUTPUT")
    bundle(sys.argv[1:-1], Path(sys.argv[-1]))
