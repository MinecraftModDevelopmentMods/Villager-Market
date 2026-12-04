"""Validate the exact runtime jars assembled by CI or downloaded for publication."""
import json
import sys
import tomllib
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
MOD = "villagermarket"
PACKAGE = "net/modcrafters/minecraft/villagermarket/"
TARGETS = [
    ("forge", "1.12.2", 8, "mcmod.info", "VillagerMarket"),
    ("forge", "1.20.1", 17, "META-INF/mods.toml", "forge/VillagerMarketForge"),
    ("neoforge", "1.21.1", 21, "META-INF/neoforge.mods.toml", "neoforge/VillagerMarketNeoForge"),
    ("neoforge", "26.3", 25, "META-INF/neoforge.mods.toml", "neoforge/VillagerMarketNeoForge"),
    ("fabric", "26.3", 25, "fabric.mod.json", "fabric/VillagerMarketFabric"),
]


def require(condition, message):
    if not condition:
        raise ValueError(message)


def metadata_ok(jar, loader, game, java, descriptor, version):
    raw = jar.read(descriptor).decode()
    require("${" not in raw, "unexpanded metadata")
    if game == "1.12.2":
        info, = json.loads(raw)
        require(info["modid"] == MOD and info["mcversion"] == game, "legacy identity")
        license_name = info["license"]
    elif loader == "fabric":
        info = json.loads(raw)
        deps = info["depends"]
        require(info["id"] == MOD and info["environment"] == "*", "Fabric identity")
        require(deps["minecraft"] == "~" + game and deps["java"] == f">={java}"
                and "fabric-api" in deps and "fabricloader" in deps, "Fabric dependencies")
        require(set(info["entrypoints"]) == {"client", "main"}, "unexpected Fabric entry point")
        license_name = info["license"]
    else:
        data = tomllib.loads(raw)
        info, = data["mods"]
        require(data["modLoader"] == "javafml" and info["modId"] == MOD, "FML identity")
        deps = {d["modId"]: d for d in data["dependencies"][MOD]}
        upper = {"1.20.1": "1.20.2", "1.21.1": "1.21.2", "26.3": "26.4"}[game]
        require(deps["minecraft"]["versionRange"] == f"[{game}, {upper})", "Minecraft range")
        for key in ("minecraft", loader):
            dep = deps[key]
            require(dep["side"] == "BOTH" and dep["versionRange"]
                    and (dep.get("mandatory") is True or dep.get("type") == "required"), key)
        license_name = data["license"]
    require(info["version"] == version and license_name == "All Rights Reserved", "version or license")


def verify(path, version, loader, game, java, descriptor, entry):
    with ZipFile(path) as jar:
        names = set(jar.namelist())
        require(jar.testzip() is None, "corrupt zip entry")
        require(names.intersection(t[3] for t in TARGETS) == {descriptor}, "wrong loader metadata")
        metadata_ok(jar, loader, game, java, descriptor, version)
        license_path = "LICENSE" if game == "1.12.2" else "LICENSE_Villager Market"
        require(jar.read(license_path).decode().splitlines() == (ROOT / "LICENSE").read_text().splitlines(),
                "license text differs from checkout")
        require(PACKAGE + entry + ".class" in names, "missing loader entry point")
        recipes = {"1.12.2": "assets/villagermarket/recipes", "1.20.1": "data/villagermarket/recipes"}
        require("assets/villagermarket/textures/gui/sprites/similar.png" in names, "missing Similar icon")
        for block in ("villager_market", "market_automaton"):
            json.loads(jar.read(f"{recipes.get(game, 'data/villagermarket/recipe')}/{block}.json"))
            json.loads(jar.read(f"assets/villagermarket/blockstates/{block}.json"))
            model = json.loads(jar.read(f"assets/villagermarket/models/block/{block}.json"))
            if game == "1.12.2":
                for texture in model["textures"].values():
                    if texture.startswith(MOD + ":"):
                        require(f"assets/{MOD}/textures/{texture.split(':')[1]}.png" in names, texture)
        for name in names:
            require(not any(part in name for part in ("/gametest/", "GameTests", "UpgradeScenario",
                        "StandChecks", "MarketChecks", "TestPlayer", "wide.nbt", "empty.nbt")), name)
            if name.startswith(PACKAGE) and name.endswith(".class"):
                require(int.from_bytes(jar.read(name)[6:8], "big") == java + 44, "wrong Java version in " + name)
        if loader == "forge":
            block = "AutomatonBlock" if java == 8 else "block/MarketAutomatonBlock"
            require((b"func_" if java == 8 else b"m_") in jar.read(PACKAGE + block + ".class"),
                    "expected reobfuscated Forge methods")
    print("Verified", path.name)


def main(directory, version):
    expected = {f"{MOD}-{loader}-{game}-{version}.jar": (loader, game, *rest)
                for loader, game, *rest in TARGETS}
    paths = list(directory.rglob("*.jar"))
    actual = {p.name for p in paths}
    require(len(paths) == len(expected) and actual == expected.keys(),
            f"Expected five distinct runtime jars. Found {len(paths)}, missing {expected.keys() - actual}, "
            f"unexpected {actual - expected.keys()}")
    for path in sorted(paths):
        try:
            verify(path, version, *expected[path.name])
        except Exception as error:
            raise SystemExit(f"{path}: {error}") from error


if __name__ == "__main__":
    main(Path(sys.argv[1]), sys.argv[2])
