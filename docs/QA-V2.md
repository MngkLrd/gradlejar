# MineMods QA v2: contributor guide

Canonical content moved to [docs/qa/QA-V2.md](qa/QA-V2.md). Use that document; this compatibility page is not a duplicate policy. See [task index](README.md).

## P0 — compatibility and release policy

See [canonical document](qa/QA-V2.md).

## Example build-profile.json

See [canonical document](qa/QA-V2.md).

## P1 — real assertions and packages

See [canonical document](qa/QA-V2.md).

## P2 — evidence and client experimentation

See [canonical document](qa/QA-V2.md).

## Migration

See [canonical document](qa/QA-V2.md).

## P3 — modpack compatibility

See [canonical document](qa/QA-V2.md).

## P4 — engineering diagnostics

See [canonical document](qa/QA-V2.md).

## P5 — project factory and release preparation

See [canonical document](qa/QA-V2.md).

## P6 — shared sources and incremental QA

See [canonical document](qa/QA-V2.md).

## P7 — bulk QA and Control Center

See [canonical document](qa/QA-V2.md).

## P8.1 — player action library pilot

See [canonical document](qa/QA-V2.md).

## P8/P9 — validated bot and declared coverage

See [canonical document](qa/QA-V2.md).

## Historical package retirement

See [canonical document](qa/QA-V2.md).


### Extended legacy Forge target

The compatibility registry includes an explicitly extended Minecraft 1.12.2 / Forge target for legacy products that still require Java 8. It uses Forge 14.23.5.2838, Gradle 4.10.3, the legacy mcmod.info descriptor and the Forge universal server JAR. This target is not part of the standard release matrix; it still runs strict JAR validation and isolated dedicated-server QA.
