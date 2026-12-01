"""Generate independent draft Gradle ports from the pinned compatibility registry."""
import argparse
import json
import re
from pathlib import Path
from .common import REGISTRY, require, write_json

MOD_ID = re.compile(r"[a-z][a-z0-9_]{1,63}")
VER = re.compile(r"[0-9]+(?:\.[0-9]+){1,3}(?:-[a-zA-Z0-9.-]+)?")
ORDER = {"forge": 0, "neoforge": 1, "fabric": 2}


def matrix():
    return [(mc, loader) for mc, entry in REGISTRY["minecraft"].items()
            for loader in entry["loaders"]]


def select(targets):
    available = {loader + "-mc" + mc: (mc, loader) for mc, loader in matrix()}
    if targets == ["all"]:
        return [(mc, loader) for mc, loader in available.values()
                if REGISTRY["minecraft"][mc].get("standard", True)]
    if targets == ["extended"]:
        return list(available.values())
    require(targets and len(targets) == len(set(targets))
            and set(targets) <= set(available), "Invalid or duplicate target")
    return [available[target] for target in targets]


def tomlstr(value):
    return json.dumps(value, ensure_ascii=False)


def write(path, content):
    file = Path(path)
    file.parent.mkdir(parents=True, exist_ok=True)
    file.write_text(content, encoding="utf-8")


def forge_mods_toml(slug, name, description, version, mc, loader, loader_version):
    dependency = loader
    return (
        'modLoader="javafml"\n'
        f'loaderVersion="{loader_version}"\n'
        'license="All Rights Reserved"\n'
        '[[mods]]\n'
        f'modId="{slug}"\n'
        f'version="{version}"\n'
        f'displayName={tomlstr(name)}\n'
        f'description={tomlstr(description)}\n'
        f'[[dependencies.{slug}]]\n'
        f'modId="{dependency}"\n'
        'mandatory=true\n'
        f'versionRange="[{REGISTRY["minecraft"][mc]["loaders"][loader]["version"].split(".")[0]},)"\n'
        'ordering="NONE"\n'
        'side="BOTH"\n'
        f'[[dependencies.{slug}]]\n'
        'modId="minecraft"\n'
        'mandatory=true\n'
        f'versionRange="[{mc}]"\n'
        'ordering="NONE"\n'
        'side="BOTH"\n'
    )


def forge_112_build(slug, archive, package, version, mc, loader_version, mappings):
    return f"""buildscript {{
    repositories {{
        maven {{ url = 'https://maven.minecraftforge.net' }}
        mavenCentral()
    }}
    dependencies {{
        classpath 'net.minecraftforge.gradle:ForgeGradle:3.+'
    }}
}}

apply plugin: 'net.minecraftforge.gradle'
apply plugin: 'eclipse'
apply plugin: 'maven-publish'

group = '{package}'
version = '{version}'
archivesBaseName = '{archive}'
sourceCompatibility = targetCompatibility = compileJava.sourceCompatibility = compileJava.targetCompatibility = '1.8'

minecraft {{
    mappings channel: 'snapshot', version: '{mappings}'
    runs {{
        client {{
            workingDirectory project.file('run')
        }}
        server {{
            workingDirectory project.file('run')
            args '--nogui'
        }}
    }}
}}

dependencies {{
    minecraft 'net.minecraftforge:forge:{mc}-{loader_version}'
}}

tasks.withType(JavaCompile).configureEach {{
    options.encoding = 'UTF-8'
}}
"""


def forge_legacy_build(slug, archive, package, version, mc, cfg, loader_version, runtime_java, build_java):
    forge_gradle = cfg["forge_gradle"]
    mods = f"""mods {{
                    {slug} {{
                        source sourceSets.main
                    }}
                }}"""
    java_source = "1.8" if runtime_java == 8 else str(runtime_java)
    return f"""plugins {{
    id 'net.minecraftforge.gradle' version '{forge_gradle}'
    id 'java'
}}

group = '{package}'
version = '{version}'
base.archivesName = '{archive}'

java.toolchain.languageVersion = JavaLanguageVersion.of({build_java})

minecraft {{
    mappings channel: 'official', version: '{mc}'
    runs {{
        client {{
            workingDirectory project.file('run')
            {mods}
        }}
        server {{
            workingDirectory project.file('run')
            args '--nogui'
            {mods}
        }}
    }}
}}

dependencies {{
    minecraft 'net.minecraftforge:forge:{mc}-{loader_version}'
}}

tasks.withType(JavaCompile).configureEach {{
    options.encoding = 'UTF-8'
    sourceCompatibility = '{java_source}'
    targetCompatibility = '{java_source}'
    {'options.release = ' + str(runtime_java) if build_java > runtime_java else ''}
}}
"""


def generate(spec, out):
    slug = spec["id"]
    version = spec["version"]
    name = spec["name"]
    description = spec["description"]
    require(isinstance(slug, str) and MOD_ID.fullmatch(slug), "Invalid mod ID")
    require(isinstance(version, str) and VER.fullmatch(version), "Invalid version")
    require(all(isinstance(value, str) and value.strip() and len(value) <= 500
                and not any(ord(char) < 32 for char in value)
                for value in (name, description)), "Invalid display name/description")
    mode = spec.get("mode", "server")
    require(mode in ("server", "client"), "Invalid side")
    targets = select(spec.get("targets", ["all"]))
    out = Path(out).resolve()
    require(not out.exists(), "Output already exists; no overwrite")
    require("projects" not in out.parts,
            "Generate into a draft directory outside projects; enroll manually after implementation")
    out.mkdir(parents=True)
    cohort = [loader + "-mc" + mc for mc, loader in targets]
    result = []

    for mc, loader in targets:
        mc_config = REGISTRY["minecraft"][mc]
        loader_config = mc_config["loaders"][loader]
        runtime_java = mc_config["java"]
        build_java = loader_config.get("build_java", runtime_java)
        loader_version = loader_config["version"]
        modern = mc.startswith("26.")
        legacy_moddev = mc == "1.20.1" and loader in ("forge", "neoforge")
        forge_112 = loader == "forge" and mc == "1.12.2"
        forge_legacy = loader == "forge" and mc in ("1.16.5", "1.18.2", "1.19.2")

        root = out / f"{slug}-{loader}-{mc}"
        root.mkdir()
        archive = f"{slug}-{loader}-mc{mc}"
        package = "dev.minemods.mod_" + slug

        if loader == "fabric":
            plugin_id = "net.fabricmc.fabric-loom" if modern else "fabric-loom"
            dependencies = f"minecraft 'com.mojang:minecraft:{mc}'\n"
            if not modern:
                dependencies += "mappings loom.officialMojangMappings()\n"
            dependencies += (
                f"{'implementation' if modern else 'modImplementation'} "
                f"'net.fabricmc:fabric-loader:{loader_version}'"
            )
            build = f"""plugins {{
    id '{plugin_id}' version '{loader_config["loom"]}'
}}

group = '{package}'
version = '{version}'
base.archivesName = '{archive}'
java.toolchain.languageVersion = JavaLanguageVersion.of({build_java})

dependencies {{
    {dependencies.replace(chr(10), chr(10) + '    ')}
}}

tasks.withType(JavaCompile).configureEach {{
    options.encoding = 'UTF-8'
    options.release = {runtime_java}
}}
"""
            entrypoint_type = "ClientModInitializer" if mode == "client" else "ModInitializer"
            entrypoint_method = "onInitializeClient" if mode == "client" else "onInitialize"
            source = (
                f"package {package};\n"
                f"import net.fabricmc.api.{entrypoint_type};\n"
                f"public final class EntryPoint implements {entrypoint_type} {{\n"
                f"    @Override public void {entrypoint_method}() {{}}\n"
                f"}}\n"
            )
            write_json(root / "src/main/resources/fabric.mod.json", {
                "schemaVersion": 1,
                "id": slug,
                "version": version,
                "name": name,
                "description": description,
                "environment": "client" if mode == "client" else "*",
                "entrypoints": {"client" if mode == "client" else "main": [package + ".EntryPoint"]},
                "depends": {
                    "fabricloader": ">=" + loader_version,
                    "minecraft": mc,
                    "java": ">=" + str(runtime_java)
                }
            })
            maven = "https://maven.fabricmc.net/"
            settings = (
                "pluginManagement { repositories { "
                f"maven {{ url = '{maven}' }}; "
                "gradlePluginPortal(); mavenCentral() } }\n"
                f"rootProject.name = '{archive}'\n"
            )

        elif forge_112:
            build = forge_112_build(slug, archive, package, version, mc, loader_version,
                                    loader_config["mappings"])
            source = (
                f"package {package};\n"
                "import net.minecraftforge.fml.common.Mod;\n"
                f"@Mod(modid = \"{slug}\", name = \"{name}\", version = \"{version}\", "
                f"acceptedMinecraftVersions = \"[{mc}]\")\n"
                "public final class EntryPoint { public EntryPoint() {} }\n"
            )
            write_json(root / "src/main/resources/META-INF/mcmod.info", [{
                "modid": slug,
                "name": name,
                "description": description,
                "version": version,
                "mcversion": mc,
                "url": "",
                "updateUrl": "",
                "authorList": [],
                "credits": "",
                "logoFile": "",
                "screenshots": [],
                "dependencies": []
            }])
            settings = f"rootProject.name = '{archive}'\n"
            maven = "https://maven.minecraftforge.net"

        elif forge_legacy:
            build = forge_legacy_build(slug, archive, package, version, mc, loader_config,
                                       loader_version, runtime_java, build_java)
            source = (
                f"package {package};\n"
                "import net.minecraftforge.fml.common.Mod;\n"
                f"@Mod(\"{slug}\")\n"
                "public final class EntryPoint { public EntryPoint() {} }\n"
            )
            loader_floor = {"1.16.5": "[36,)", "1.18.2": "[40,)", "1.19.2": "[43,)"}
            write(root / "src/main/resources/META-INF/mods.toml",
                  forge_mods_toml(slug, name, description, version, mc, loader, loader_floor[mc]))
            maven = "https://maven.minecraftforge.net"
            settings = (
                "pluginManagement { repositories { "
                f"maven {{ url = '{maven}' }}; "
                "gradlePluginPortal(); mavenCentral() } }\n"
                f"rootProject.name = '{archive}'\n"
            )

        else:
            plugin = (
                "id 'java-library'; id 'net.neoforged.moddev.legacyforge' version '2.0.147'"
                if legacy_moddev else
                "id 'java-library'; id 'net.neoforged.moddev' version '2.0.148'"
            )
            if legacy_moddev:
                loader_property = "forgeVersion" if loader == "forge" else "neoForgeVersion"
                loader_code = (
                    "legacyForge { enable { " + loader_property + "='" + mc + "-" + loader_version
                    + "' }; runs { client { client() }; server { server() } }; "
                    "mods { " + slug + " { sourceSet(sourceSets.main) } } }"
                )
            else:
                loader_code = (
                    "neoForge { version='" + loader_version
                    + "'; runs { client { client() }; server { server() } }; "
                    "mods { " + slug + " { sourceSet(sourceSets.main) } } }"
                )
            build = (
                f"plugins {{ {plugin} }}\n"
                f"group='{package}'\n"
                f"version='{version}'\n"
                f"base.archivesName='{archive}'\n"
                f"java.toolchain.languageVersion=JavaLanguageVersion.of({build_java})\n"
                f"{loader_code}\n"
                f"tasks.withType(JavaCompile).configureEach {{ options.encoding='UTF-8'; options.release={runtime_java} }}\n"
            )
            annotation = "net.minecraftforge.fml.common.Mod" if loader == "forge" or mc == "1.20.1" else "net.neoforged.fml.common.Mod"
            source = (
                f"package {package};\n"
                f"import {annotation};\n"
                f"@Mod(\"{slug}\")\n"
                f"public final class EntryPoint {{ public EntryPoint() {{}} }}\n"
            )
            dependency_floor = "[47,)" if mc == "1.20.1" else "[1,)"
            meta = (
                'modLoader="javafml"\n'
                f'loaderVersion="{dependency_floor}"\n'
                'license="All Rights Reserved"\n'
                '[[mods]]\n'
                f'modId="{slug}"\n'
                f'version="{version}"\n'
                f'displayName={tomlstr(name)}\n'
                f'description={tomlstr(description)}\n'
            )
            dependency = "forge" if mc == "1.20.1" else loader
            for dependency_id, version_range in ((dependency, dependency_floor), ("minecraft", f"[{mc}]")):
                meta += (
                    f'[[dependencies.{slug}]]\n'
                    f'modId="{dependency_id}"\n'
                    'mandatory=true\n'
                    f'versionRange="{version_range}"\n'
                    'ordering="NONE"\n'
                    'side="BOTH"\n'
                )
            metadata_path = ("src/main/resources/META-INF/mods.toml"
                             if loader == "forge" or mc == "1.20.1"
                             else "src/main/resources/META-INF/neoforge.mods.toml")
            write(root / metadata_path, meta)
            maven = "https://maven.neoforged.net/releases"
            settings = (
                "pluginManagement { repositories { "
                f"maven {{ url = '{maven}' }}; "
                "gradlePluginPortal(); mavenCentral() } }\n"
                f"rootProject.name = '{archive}'\n"
            )

        write(root / "build.gradle", build)
        write(root / "settings.gradle", settings)
        write(root / "gradle.properties", "org.gradle.jvmargs=-Xmx2G\norg.gradle.daemon=false\n")
        write(root / ("src/main/java/" + package.replace(".", "/") + "/EntryPoint.java"), source)

        pack = {"description": name}
        if modern:
            pack.update(min_format=min(mc_config["resource"], mc_config["data"]),
                        max_format=max(mc_config["resource"], mc_config["data"]))
        else:
            pack["pack_format"] = mc_config["resource"][0]
        write_json(root / "src/main/resources/pack.mcmeta", {"pack": pack})

        profile = {
            "slug": slug,
            "version": version,
            "minecraft": mc,
            "loader": loader,
            "java": str(runtime_java),
            "build_java": str(build_java),
            "gradle": loader_config["gradle"],
            "jar_glob": archive + "-" + version + ".jar",
            "qa": {
                "mode": mode,
                "loader_version": loader_version,
                "release_targets": cohort
            },
            "draft": True
        }
        if mode == "server":
            profile["qa"]["scenario"] = f"tools/qa/scenarios/{slug}.json"
        write_json(root / "build-profile.json", profile)
        write(root / "README.md",
              f"# {name} — DRAFT\nMinecraft {mc}, {loader}, runtime Java {runtime_java}, "
              f"build JDK {build_java}, Gradle {loader_config['gradle']}.\n"
              "Run gradle clean build. This empty entrypoint is a scaffold, NOT the implemented mod. "
              "Implement features, add real resources and regression assertions; remove draft only after review.\n")
        result.append({
            "target": loader + "-mc" + mc,
            "directory": root.name,
            "profile": profile
        })

    write_json(out / "scaffold-manifest.json", {
        "schema": 1,
        "id": slug,
        "version": version,
        "status": "draft-not-release",
        "ports": result
    })
    write_json(out / "scenario-draft.json", {
        "schema": 1,
        "name": name + " — implement gameplay assertions",
        "steps": []
    })
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("spec")
    parser.add_argument("--out", required=True)
    args = parser.parse_args()
    rows = generate(json.loads(Path(args.spec).read_text("utf-8")), args.out)
    print("Generated", len(rows), "DRAFT ports; no gameplay implementation or release approval")
