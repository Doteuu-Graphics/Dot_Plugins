"""Writes a version of a mod into index.json from the jars in build/release.

    gradlew build
    python -I tools/make_index.py dot-chat            adds the version to index.json
    python -I tools/make_index.py dot-chat --out x    writes the result to another file, to look at it first

Run it with the very files that go into the GitHub release: size and hashes are taken from them.
"""
import argparse
import hashlib
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DOWNLOADS = "https://github.com/Doteuu-Graphics/Dot_Plugins/releases/download"


def version_of(mod_id: str) -> str:
    key = mod_id.replace("-", "_") + "_version"
    found = re.search(rf"^{key}=(.+)$", (ROOT / "gradle.properties").read_text("utf-8"), re.M)
    if not found:
        sys.exit(f"{key} is not in gradle.properties")
    return found[1].strip()


def describe(jar: Path, kind: str, about: dict, tag: str) -> dict:
    data = jar.read_bytes()
    return {
        "kind": kind,
        "side": about["side"],
        "name": jar.name,
        "url": f"{DOWNLOADS}/{tag}/{jar.name}",
        "size": len(data),
        "sha256": hashlib.sha256(data).hexdigest(),
        "sha512": hashlib.sha512(data).hexdigest(),
        "requires": about["requires"],
    }


def main() -> None:
    args = argparse.ArgumentParser(description="Writes a version of a mod into index.json.")
    args.add_argument("mod", help="folder of the mod, such as dot-chat")
    args.add_argument("--out", type=Path, default=ROOT / "index.json")
    args = args.parse_args()

    about = json.loads((ROOT / args.mod / "mod.json").read_text("utf-8"))
    version = version_of(about["id"])
    tag = f"{about['id']}-v{version}"
    files = []
    for kind, details in about["files"].items():
        name = re.compile(rf"{re.escape(about['id'])}-{kind}-{re.escape(version)}(\+[\w.]+)?\.jar")
        jars = [p for p in (ROOT / "build" / "release").glob("*.jar") if name.fullmatch(p.name)]
        if len(jars) != 1:
            sys.exit(f"expected one {kind} jar of {version} in build/release, found {len(jars)}; run gradlew build first")
        files.append(describe(jars[0], kind, details, tag))

    index = json.loads((ROOT / "index.json").read_text("utf-8"))
    entry = next((m for m in index["mods"] if m["id"] == about["id"]), None)
    if entry is None:
        entry = {"id": about["id"], "versions": []}
        index["mods"].append(entry)
    older = [v for v in entry["versions"] if v["version"] != version]
    entry.update({k: about[k] for k in ("name", "nameKo", "summary", "license")})
    # newest first
    entry["versions"] = [{"version": version, "gameVersions": about["gameVersions"], "files": files}] + older
    ordered = {k: entry[k] for k in ("id", "name", "nameKo", "summary", "license", "versions")}
    index["mods"] = [ordered if m is entry else m for m in index["mods"]]
    args.out.write_text(json.dumps(index, ensure_ascii=False, indent=2) + "\n", "utf-8", newline="\n")
    print(f"{args.out.name}: {about['id']} {version}, {len(files)} files, release tag {tag}")


if __name__ == "__main__":
    main()
