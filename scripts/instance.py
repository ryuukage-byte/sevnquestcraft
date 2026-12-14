"""A light dev/play instance for SevnQuest Craft + NihongoCraft, in ./instance.

  python scripts/instance.py build    assemble instance/ from the SevnDragon pack (mods, configs, packs)
  python scripts/instance.py launch   copy the newest sevnquestcraft + nihongocraft jars in, then start
                                      the game (offline). Env: SEVNQ_RAM (default 4G), SEVNQ_USER.

Only performance, visual and QoL mods are taken from SevnDragon; no content mods, no Sinytra
Connector. It reuses SevnDragon's NeoForge version file and Minecraft's own libraries and Java,
so nothing is downloaded. instance/ is gitignored.
"""
import json
import os
import re
import shutil
import subprocess
import sys
import time
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
GD = ROOT / "instance"
MC = Path(os.environ["APPDATA"]) / ".minecraft"
PACK = MC / "versions" / "sevndragon"
VERSION_JSON = PACK / "sevndragon.json"
CLIENT_JAR = PACK / "sevndragon.jar"
JAVA = MC / "runtime/java-runtime-delta/windows/java-runtime-delta/bin/java.exe"
NIHONGO_LIBS = ROOT.parent / "nihongocraft" / "build" / "libs"

# Jar name prefixes taken from SevnDragon's mods/ (dependencies included).
MODS = [
    # performance
    "sodium-neoforge", "sodium-extra", "lithium", "modernfix", "ferritecore", "alltheleaks",
    "ImmediatelyFast", "entityculling", "moreculling", "BadOptimizations", "dynamic-fps", "noisium",
    "Clumps", "fastasyncworldsave", "AI-Improvements", "iris",
    # visuals
    "skinlayers3d", "coolrain", "wakes", "grassiergrass", "swinginglanterns", "a_good_place",
    "AmbientSounds", "TravelersTitles", "ItemBorders", "Neat", "visualoverhaul", "fallingtrees",
    "entity_model_features", "entity_texture_features",
    # quality of life
    "jei-", "Jade-", "JadeAddons", "appleskin", "enchdesc", "xaerominimap", "xaeroworldmap",
    "InventoryProfilesNext", "MouseTweaks", "smoothswapping", "craftingtweaks", "BeezzCraft",
    "EasyAnvils", "netherportalfix", "gravestone", "LeavesBeGone", "doubledoors", "carryon", "veinminer",
    # exploration and dragons
    "DistantHorizons", "Explorify", "bookofdragons", "faunaengine", "geckolib", "cristellib",
    # libraries the above need
    "balm", "CreativeCore", "Iceberg", "Prism", "libIPN", "kotlinforforge", "KotlinLangForge", "puzzleslib", "bookshelf",
    "prickle", "collective", "midnightlib", "YungsApi", "pandalib", "cupboard", "cloth-config",
]
RESOURCE_PACKS = ["FreshAnimations_v1.11.2_1.20+.zip", "FA+All_Extensions-v1.10.2.zip", "p1kls-3D-Items.zip"]
SHADER = "ComplementaryReimagined_r5.9.3.zip"
PACK_ORDER = ["vanilla", "mod_resources"] + [f"file/{p}" for p in RESOURCE_PACKS] + [
    "visualoverhaul:rounddiscs", "visualoverhaul:nobrewingbottles", "visualoverhaul:fancyfurnace",
    "visualoverhaul:coloredwaterbucket"]


def build() -> None:
    mods = GD / "mods"
    mods.mkdir(parents=True, exist_ok=True)
    jars = sorted(p.name for p in (PACK / "mods").glob("*.jar"))
    for prefix in MODS:
        hits = [j for j in jars if j.startswith(prefix)]
        if len(hits) != 1:
            sys.exit(f"'{prefix}' matches {hits} in {PACK / 'mods'}")
        shutil.copy2(PACK / "mods" / hits[0], mods / hits[0])

    # Configs are small; take them all (unused ones are ignored by the game).
    shutil.copytree(PACK / "config", GD / "config", dirs_exist_ok=True)
    (GD / "resourcepacks").mkdir(exist_ok=True)
    for p in RESOURCE_PACKS:
        shutil.copy2(PACK / "resourcepacks" / p, GD / "resourcepacks" / p)
    (GD / "shaderpacks").mkdir(exist_ok=True)
    shutil.copy2(PACK / "shaderpacks" / SHADER, GD / "shaderpacks" / SHADER)

    # Shaders installed but off: turn on with Iris' key (K) when the machine can take it.
    (GD / "config" / "iris.properties").write_text(
        "allowUnknownShaders=false\ncolorSpace=SRGB\ndisableUpdateMessage=true\nenableDebugOptions=false\n"
        f"enableShaders=false\nmaxShadowRenderDistance=4\nshaderPack={SHADER}\n", encoding="utf-8")

    # SevnDragon's options (keybinds, Beezz on Ctrl) with this instance's packs and lighter view.
    opts = (PACK / "options.txt").read_text(encoding="utf-8").lstrip("﻿")
    opts = re.sub(r"(?m)^resourcePacks:.*$", "resourcePacks:" + json.dumps(PACK_ORDER), opts)
    opts = re.sub(r"(?m)^incompatibleResourcePacks:.*$", "incompatibleResourcePacks:[]", opts)
    opts = re.sub(r"(?m)^renderDistance:.*$", "renderDistance:10", opts)
    opts = re.sub(r"(?m)^simulationDistance:.*$", "simulationDistance:6", opts)
    (GD / "options.txt").write_text(opts, encoding="utf-8")
    print(f"instance ready: {len(list(mods.glob('*.jar')))} mods in {mods}")


def newest(folder: Path, name: str) -> Path | None:
    def key(p: Path):
        return [int(x) for x in re.findall(r"\d+", p.stem.split("-", 1)[1])]
    found = [p for p in folder.glob(f"{name}-*.jar") if not p.stem.endswith(("-sources", "-javadoc"))]
    return max(found, key=key) if found else None


def sync_dev_jars() -> None:
    """Put the newest local builds of the two mods in, replacing older copies."""
    mods = GD / "mods"
    for folder, name in [(ROOT / "build" / "libs", "sevnquestcraft"), (NIHONGO_LIBS, "nihongocraft")]:
        jar = newest(folder, name)
        if jar is None:
            sys.exit(f"no {name} jar in {folder}: build it first (gradlew build)")
        for old in mods.glob(f"{name}-*.jar"):
            old.unlink()
        shutil.copy2(jar, mods / jar.name)
        print("mod", jar.name)


def rules_ok(rules) -> bool:
    if not rules:
        return True
    allowed = False
    for r in rules:
        match = "features" not in r and r.get("os", {}).get("name") in (None, "windows")
        if match:
            allowed = r["action"] == "allow"
    return allowed


def launch(dry: bool) -> None:
    if not (GD / "mods").is_dir():
        build()
    sync_dev_jars()
    j = json.loads(VERSION_JSON.read_text(encoding="utf-8"))
    cp = []
    for lib in j["libraries"]:
        if not rules_ok(lib.get("rules")):
            continue
        art = lib.get("downloads", {}).get("artifact")
        if art:
            cp.append(str(MC / "libraries" / art["path"]))
        else:
            g, a, v, *c = lib["name"].split(":")
            cp.append(str(MC / "libraries" / g.replace(".", "/") / a / v / f"{a}-{v}{'-' + c[0] if c else ''}.jar"))
    cp = list(dict.fromkeys(cp)) + [str(CLIENT_JAR)]
    user = os.environ.get("SEVNQ_USER", "Player")
    sub = {
        "natives_directory": str(GD / "natives"), "launcher_name": "SevnQuestCraft", "launcher_version": "1",
        "classpath": ";".join(cp), "library_directory": str(MC / "libraries"), "classpath_separator": ";",
        "version_name": j["id"], "game_directory": str(GD), "assets_root": str(MC / "assets"),
        "assets_index_name": j["assets"], "auth_player_name": user,
        "auth_uuid": str(uuid.uuid3(uuid.NAMESPACE_DNS, "OfflinePlayer:" + user)), "auth_access_token": "0",
        "clientid": "0", "auth_xuid": "0", "user_type": "legacy", "version_type": "release",
        "resolution_width": "1280", "resolution_height": "720",
    }

    def fill(v: str) -> str:
        for k, x in sub.items():
            v = v.replace("${" + k + "}", x)
        return v

    def args(lst):
        out = []
        for a in lst:
            if isinstance(a, str):
                out.append(fill(a))
            elif rules_ok(a.get("rules")):
                vals = a["values"] if isinstance(a["values"], list) else [a["values"]]
                out += [fill(x) for x in vals]
        return out

    ram = os.environ.get("SEVNQ_RAM", "4G")
    jvm = [f"-Xms{ram}", f"-Xmx{ram}", "-XX:+UseZGC", "-XX:+ZGenerational", "-Dfile.encoding=UTF-8"]
    cmd = [str(JAVA)] + jvm + args(j["arguments"]["jvm"]) + [j["mainClass"]] + args(j["arguments"]["game"])
    (GD / "natives").mkdir(exist_ok=True)
    (GD / "logs").mkdir(exist_ok=True)
    if dry:
        print(" ".join(cmd[:8]), "...", j["mainClass"])
        return
    log = open(GD / "logs" / f"launch-{int(time.time())}.log", "w")
    p = subprocess.Popen(cmd, cwd=GD, stdout=log, stderr=subprocess.STDOUT)
    print("log", log.name, "pid", p.pid)


if __name__ == "__main__":
    what = sys.argv[1] if len(sys.argv) > 1 else "launch"
    if what == "build":
        build()
    elif what == "launch":
        launch("--dry" in sys.argv)
    else:
        sys.exit(__doc__)
