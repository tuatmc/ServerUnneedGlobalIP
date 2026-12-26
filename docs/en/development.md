# Development

[日本語](../ja/development.md)

## Development environment

- Set it up with [mise](https://mise.jdx.dev/getting-started.html)
  - macOS, Linux: `curl -fsSL https://mise.run | sh`
  - Windows (PowerShell): `irm https://mise.run/powershell | iex`
  - `run_windows` is used so that the tasks also run on Windows

```
mise install
mise run setup
mise run client <runtime:version>
mise run server <runtime:version>
mise run format
mise run build [runtime:version]
mise run test
```

- `mise install` installs the tools in `mise.toml`, and `mise run setup` does the setup needed for development
  - JDK 25 runs Gradle and JDK 21 compiles the core. JDK 8 and 17 only run the tests of `core/java8`
- Write `<runtime:version>` with the same spelling as the directory names (example: `mise run client Fabric:26.3`)
- `mise run build` builds everything if nothing is specified
  - If a version is specified, only that version is built, without the format and lint checks

## Directories

- There is a directory for the core program and one for each runtime. Each runtime directory contains the versions

```
.
├── docs
├── build
├── core
├── Fabric
├── Forge
└── NeoForge
```

- `core` has a directory for each Java version, such as `core/java21`. Each one has all of its code and tests, and they share nothing
- The source is shared, and the module of each version compiles it with its own Minecraft

| Directory | Contents |
| --- | --- |
| `core/java21/src/main` | Code that does not touch Minecraft |
| `core/java21/src/minecraft`, `core/java21/src/minecraftClient` | Code and resources that touch Minecraft but not the runtime. `minecraftClient` is for the client |
| `core/java21/src/minecraft-<version>`, `core/java21/src/minecraftClient-<version>` | The parts of the above that differ between Minecraft versions. Every version has the same class names |
| `core/java8/src/main` | The same code for Java 8. No module uses it yet |
| `<runtime>/src` | Code and resources that touch the runtime and do not differ between versions. `client` is for the client |
| `<runtime>/<version>/src` | Code that touches the runtime and differs between versions |

- Split code that differs between versions into small classes, and put a copy in each version even if some versions have the same contents
  - For mixins, put only those with different argument types or counts in each version
- Build settings common to the runtimes, such as reading the shared directories above, are in `gradle/mod.gradle.kts`
- Write shared code with Java 21 syntax. In `core/java8`, use only the syntax and API of Java 8
  - Fix bugs of the core in both `core/java21` and `core/java8`
- Put tests of shared code in `Fabric/src/test`. They run only in the newest Fabric module, so that they do not run more than once
- The tests of `core/java8` run on Java 8 (`test`) and Java 17 (`testOnJava17`). `mise run build` runs both, and `mise run test` only the first
- The format and lint checks run only once, in `core` and the runtime modules. The runtime modules handle the files in the version directories
- The versions of Minecraft, Fabric API, Fabric Loader, Forge and NeoForge are written in `gradle/libs.versions.toml` for each Minecraft version
  - The Minecraft version used for the build is `<runtime>-minecraft-mc<version>`, and is raised for each runtime. On NeoForge, it is determined by the NeoForge version
- The build uses the newest loader. The minimum version required from users is written separately in `<runtime>-min-mc<version>`, and this one goes into the mod metadata
  - Minecraft snapshots are not supported. Loaders for official Minecraft releases are supported at or above the minimum version, including betas
  - The value of the minimum version is the oldest version confirmed to work, not counting betas. Raise it by hand only when compatibility breaks
  - If the loader has no official release (on Forge, no recommended version) for the oldest Minecraft version of a module, write a beta confirmed to work, and review it when the release is out. Example: 26.1 on Forge and NeoForge

## Supported versions

| Runtime | Version | Supported |
| --- | --- | --- |
| Fabric | 26.4 | Yes |
| .. | 26.3 | Yes |
| .. | 26.2 | Yes |
| .. | 26.1 | Yes |
| .. | 1.21.1 | Yes |
| Forge | 26.4 | Yes |
| .. | 26.3 | Yes |
| .. | 26.2 | Yes |
| .. | 26.1 | Yes |
| .. | 1.21.1 | Yes |
| NeoForge | 26.4 | Yes |
| .. | 26.3 | Yes |
| .. | 26.2 | Yes |
| .. | 26.1 | Yes |
| .. | 1.21.1 | Yes |

- Fabric needs Fabric API

## Adding a new Minecraft version

- When a loader supports a new official release, GitHub Actions (`.github/workflows/new-minecraft.yml`) opens a PR for that loader only, from the branch `minecraft/<runtime>/<version>` to `main`
  - What counts as support, and the loader version used, depend on the loader
    - Fabric: Fabric supports the release and a Fabric API for it is out. The newest stable Fabric Loader is used, never a beta
    - Forge: a Forge for the release is out. The recommended version is used, or the latest one if there is none
    - NeoForge: a NeoForge for the release is out. The newest official release is used, or the newest beta if there is none
  - It checks every 6 hours. It can also be run by hand. Snapshots and loaders for snapshots are not covered
  - If the format and lint checks, the core tests and the build of that jar succeed, it is merged into `main` automatically and Release is run. If they fail, the draft PR remains
  - Even if `main` advances in the meantime, it is merged without building again unless there is a conflict. Everything is built in the Release after the merge
  - PRs whose target is no longer `main`, and PRs that got more commits, are not merged
- For a series without a module (such as 26.5), a scaffold is added
  - The scaffold is just a copy of the newest module of that runtime with the loader version and similar values replaced
  - If another runtime has a module of the same series, the module gets the same name
  - For a series that no runtime has, no PRs of other runtimes are opened while a PR for that series is open, so that the shared code is fixed first
  - Nothing is done if there is already a PR (including closed ones) for that runtime and series
- For a patch release of a series with a module (such as 26.4.1), no module is added. The Minecraft and loader versions used for the build are raised in `gradle/libs.versions.toml`
  - The module name (26.4) and the minimum version stay the same, and one jar supports both 26.4 and 26.4.1
  - Nothing is done if there is already a PR (including closed ones) for that runtime and patch release. 1.21.x is not covered
- If a PR remains as a draft, open the failed run from "CI" in the PR
  - If it is a temporary failure such as a network error, press "Re-run failed jobs", and it continues up to the merge
  - Otherwise, fix it on the branch of the PR and push. The CI of the PR runs (all jars are built if code was changed). When it passes, test it in the real game, and a person reviews and merges it
- After it is released automatically, check startup, the display in the server list and joining in the real game. For a patch release, also check them on the version of the module name
- A scaffold is released with the build version as its minimum version. If an older version is confirmed to work, open a PR to `main` that lowers it together with the table in `usage.md`. The person who merges it replaces that jar in the Release
- If one jar cannot support both because of a patch release, do one of the following
  - Choose the differing part by version at runtime
  - Rename the module to 26.4.1 and drop support for 26.4
  - Add a module for 26.4.1 and narrow the range of 26.4 to the versions before it. From the next patch release, only the newest module of the series is raised
- Detecting and rewriting can also be done locally. Python 3.11 or later is needed

```
./scripts/minecraft/detect.py
./scripts/minecraft/update.py Fabric 26.5
./scripts/minecraft/update.py NeoForge 26.4.1
```

## CI/CD

- CI/CD runs on GitHub Actions. mise is not used there
- Branches
  - `main`: what is released. Release is updated every time it changes
  - `dev`: mod features under development
- The base of a work branch and the target of its PR depend on the change

| Change | Base and target | Merge into `main` |
| --- | --- | --- |
| Anything that includes at least one change to mod features | `dev` | A person merges the PR from `dev` to `main` |
| New loaders and Minecraft versions (Renovate, `new-minecraft.yml`) | `main` | Automatic if CI passes |
| Manual changes that go with them (lowering the minimum version, fixing a new module and so on) | `main` | A person |
| Changes to anything other than mod code (`.github/`, `scripts/`, `docs/`, `Readme.md`, `renovate.json`, `mise.toml`, `config/` and so on) | `main` | A person |

- A change to mod features is a change to files that can change the contents of the jars (`core/`, `Fabric/`, `Forge/`, `NeoForge/`, `gradle/`, `*.gradle.kts`, `gradle.properties`, `gradlew*`, `LICENSE`, `licenses/`). Changes to support new loaders and Minecraft versions are excluded
- The person who merged into `main` checks that its Release run (including the merge into `dev`) succeeded
- PRs from `dev` to `main`
  - Before opening one, test in the real game. In Actions, also check for failures of runs started by a bot (such as the Release after an automatic merge), because failures are not notified
  - Merge it with a merge commit. Do not squash. Do not delete `dev` after the merge
  - If `main` is merged into `dev` while the PR is open, the CI of the latest commit waits for approval. Press "Approve workflows to run" in the PR to run it
- Write `Closes`, which closes an issue, in the PR to `main`. It does not close the issue in a PR to `dev`, so write them all in the PR from `dev` to `main`
- `main` has no rules (such as requiring PRs or approvals). If you add some, make sure they do not stop `POST /merges` in `new-minecraft.yml` and the automatic merges of Renovate. Do not make the jar jobs required checks, because they do not run in some PRs
- Before opening a PR to `dev`, make sure `mise run build` passes locally, because PRs to `dev` do not run builds and tests
- PR checks (`.github/workflows/ci.yml`)

| PR | What runs |
| --- | --- |
| PR to `dev` | Only the format and lint checks |
| PR to `main` | All builds and tests, including the format and lint checks. For a PR that changes only loader version lines, only those jars are built |

- In a PR to `main`, if only the lines for each Minecraft version (`-mc<digits>`) in `gradle/libs.versions.toml` changed, only the jars of those lines are built (`scripts/ci/modules.sh`)
  - The start of the line name determines the runtime, and the digits after `-mc` determine the version. The digits are the version directory name without the dots (`neoforge-mc261` is `NeoForge:26.1`)
  - If even one other file or line (such as `forge-gradle`) changed, everything is built. The format and lint checks and the core tests always run
  - This is decided by the diff of the whole PR, so even if `main` is merged into the PR, the changes of `main` are not counted
  - Locally, you can check it with `./scripts/ci/modules.sh <base> <head>`. If it prints nothing, everything is built

- Building everything (`.github/workflows/build.yml`)
  - Each jar is built in its own job, in parallel. The list of jobs is made from the `<runtime>/<version>` directories, so the workflow does not need changes when a version is added
  - If one fails, the others still run to the end. The failed jar can be identified by the job name, such as `Forge:26.3`
  - The core tests run only once, in a separate job. Locally, `mise run build <runtime:version>` builds the same jar
- Cache
  - The Gradle plugins and other things that every job uses share one cache
  - Preparing Forge (decompiling and so on) takes 4 to 8 minutes for each version, so the result is saved for each jar. When the Forge version is raised, the result of the previous version is read and only the difference is prepared
    - PRs from `renovate/` only read it and do not save. The result of a PR cannot be read from elsewhere, and if results pile up, those of `main` are evicted from the 10GB limit
  - Fabric and NeoForge need only about 1 minute to prepare, so nothing is saved
  - Building everything takes about 2 minutes with the cache, 3 to 4 minutes when the Forge version was raised, and about 9 minutes without the cache
- Release (`.github/workflows/release.yml`)
  - When `main` changes, everything is built. The automatic merge of `new-minecraft.yml` does not trigger it, because it is a push with `GITHUB_TOKEN`, so that workflow runs it
  - If there is no Release for `version` in `gradle.properties`, the tag `v<version>` and a Release are created and published with the jars. If even one jar is missing, it is not published
  - If that version is already published, the jars in the Release are replaced with the built ones. After all new jars are uploaded, jars that are not in the build are deleted. The tag is not moved
    - A jar with the same name but different contents is not replaced, and a warning is shown. The cause is a forgotten raise of `version`, an update of the tools used for the build, an update to a patch release on Fabric, or a fix to a minimum version or a new module
    - To replace it without changing `version`, delete that jar from the Release and run Release on `main`. Only jars with the deleted names are uploaded again
  - A person decides `version`, and raises it only when mod features changed, before opening the PR from `dev` to `main`. It is not raised for loader updates or added Minecraft versions
  - The name of a jar is `serverunneedglobalip-<version>-<loader>-<Minecraft>-<loader version>.jar`. The loader version is the one used for the build, and on Fabric it is that of Fabric Loader
  - It is published only when the repository variable `RELEASE_ENABLED` is `true`. Otherwise, only the build runs
  - After a failure, or to publish after setting the variable, choose Release in Actions and press `Run workflow` on `main`. A remaining draft or unfinished replacement is continued
  - Nothing is published unless it is the latest commit of `main`, so that rerunning an old run does not bring back old jars
  - When creating a new Release, it fails if a tag of the same version exists on another commit. Delete the tag or raise the version
  - Do not enable immutable releases on GitHub, because jars could no longer be replaced after publishing
  - Separately from the build, `main` is merged into `dev`
    - It fails if there is a conflict. Merge `main` into a branch made from `dev`, fix the conflict, and open a PR to `dev`. It is tried again automatically the next time `main` changes
    - If it fails with HTTP 403, do the merge with your own token that can change workflows (`gh api 'repos/{owner}/{repo}/merges' -f base=dev -f head=main`). PRs that changed `.github/workflows/` have been merged automatically, but `GITHUB_TOKEN` may be refused if `dev` also changed the same workflow
- When a new version of a mod runtime is out, renovate opens a PR
  - There is one PR for each runtime, to `main`. It raises only the version used for the build
  - A PR whose CI has all succeeded is merged automatically the next time Renovate runs (about 4 hours later, up to 2 PRs at a time)
    - It is not merged if CI failed, has not finished, or has no result
    - To stop a PR, add the label `stop-updating`. If you only close it, it is created again and merged
  - It looks for new versions about every 4 hours. While no Renovate PR has ever been merged, this is once a day
  - It proposes only versions for the Minecraft versions of the current modules. It does not propose versions for snapshots
  - NeoForge betas are proposed only for Minecraft versions that use a beta. When the official release is out, that one is proposed
  - If the next version comes out before the merge, the same PR is updated
  - If the build does not pass, fix it on the branch of that PR. After a manual commit, Renovate neither updates nor merges the PR, so a person merges it
  - The settings in `renovate.json` on `main` are used. To stop it, add `"enabled": false` in `main` and close the remaining PRs

## License

- The mod itself is under the MIT License ([LICENSE](../../LICENSE)). It is included at the root of every jar
- night-config, which is bundled (Jar-in-Jar) in the Fabric jars, is under LGPL-3.0. The full texts of LGPL-3.0 and GPL-3.0 and a notice are included in `licenses/night-config/` of every Fabric jar (the originals are in `Fabric/licenses/night-config/`)
- jsch, which is bundled (Jar-in-Jar) in every jar, is under a BSD license. JZlib inside it is also under BSD, and jBCrypt is under ISC. The full texts and a notice are included in `licenses/jsch/` of every jar (the originals are in `licenses/jsch/`)

## Implementation policy

### Namespace

- `dev.sugawa`

### ModID

- `serverunneedglobalip`

### Wording

- Write logs (everything from info to debug) and exception messages in English. Write texts shown on the screen in `lang/`, for each Minecraft language
  - Write the comments in the config files and the mod description in English too
- Write source comments, Javadoc, commit messages and PRs in English
- When you change `docs/ja` or `docs/en`, make the same change in both
- When you change a config item, also change the example files in `docs/ja/config` and `docs/en/config`
  - The ones in `docs/en/config` are the same as the files generated with the default values. The ones in `docs/ja/config` differ only in that the comments are in Japanese

### Config

- See [howtowork.md](howtowork.md#config) for the list of config items and their default values
- core does not read the config files
  - core has a config management class, and the code of each runtime passes a config provider to it
  - core gets the values through the config provider
- Forge, NeoForge
  - The config provider is implemented with the standard config feature of each
  - On NeoForge, the config type for servers (`SERVER`, or `SYNCED` on 26.3 and later) is not used, so that the server settings are not sent to players
  - On NeoForge, the standard feature is not allowed to recreate files that cannot be read as toml or files edited while running. The values read at startup stay in use
  - On NeoForge, when missing config items and the like are added, unknown items and comments written by the user are removed. The original file remains as `.bak`
    - The comments are compared too, so changing the description of a config item rewrites existing files once at the next start
  - On Forge, the file is read only once with the standard config definition (`ForgeConfigSpec`), and it is not registered with Forge's management
    - If it were registered, it would be reread and rewritten on edits while running, and written back at shutdown too. The server that the player joins could also change the values
    - Adding missing config items and the like works in the same way as on NeoForge, and the original file remains as `.bak`
- Fabric
  - There is no standard config feature, so the config provider is implemented from scratch
  - It reads toml files with the same names and format, in the same directory as on Forge and NeoForge
  - A toml library is embedded in the Fabric jars
- core writes a value only when it writes the path of a key that was created automatically or is in the default location to `KEY`
  - If it cannot write it, it warns and continues. The next start uses the same key in the default location
  - Relative paths are based on the game directory passed by the runtime
- When core writes the value of a config item, on every runtime it rereads the file with Night Config, changes only that item, and writes the file
- When missing config items are added and when a value is written, the file is overwritten in place instead of replaced, so that its permissions do not change. Night Config does the formatting
  - The standard feature of NeoForge replaces the file, so before registering, the file is corrected and written with `ModConfigSpec`, and the standard feature is not left to correct it
  - `.bak` is created with the same name as the standard of Forge and NeoForge. NeoForge's own backup does not run if the mod adds the items first, and it is private and cannot be called, so the mod makes its own. Fabric does not create one
- On every runtime, a file that cannot be read as toml is not rewritten
  - The server shows the reason and the action to take, and does not start ServerUnneedGlobalIP. Minecraft keeps running
  - The client logs the error and uses the default values

| Type | File name | Location |
| --- | --- | --- |
| `CLIENT` | `<modid>-client.toml` | `config` |
| `COMMON` | `<modid>-common.toml` | `config` |
| `SERVER` | `<modid>-server.toml` | `config` |
