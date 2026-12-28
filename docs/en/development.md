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
mise run client <runtime:version> [oldest|newest]
mise run server <runtime:version> [oldest|newest]
mise run format
mise run build [runtime:version]
mise run test
mise run raise <a|b|c> <target>... <changelog>
```

- `mise install` installs the tools in `mise.toml`, and `mise run setup` does the setup needed for development
  - JDK 25 runs Gradle and JDK 21 compiles the core. JDK 8 and 17 run the tests of `core/java8`. JDK 8, 16 and 17 run Minecraft 1.20.4 and earlier in development
  - Run `mise install` again when `mise.toml` changes. If one JDK is missing, `JDK8`, `JDK16` and `JDK17` are all empty
- Write `<runtime:version>` with the same spelling as the directory names (example: `mise run client Fabric:26.2`)
  - `client` and `server` run the oldest Minecraft and loader of the module, or the newest ones with `newest`
  - They start the mod too. With the default settings, `server` contacts the STUN servers and opens a real tunnel to srv.us. NeoForge does not ask for the EULA first. To keep it local, run it without a network
- `mise run build` builds everything if nothing is specified, which prepares every Minecraft. Build the modules you changed instead
  - If a version is specified, only that version is built, without the format and lint checks

## Directories

- There is a directory for the core program and one for each runtime. Each runtime directory contains the modules
- A module builds one jar. It is named after the oldest Minecraft version of the range that the jar supports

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
- The source is shared, and each module compiles it with its own Minecraft

| Directory | Contents |
| --- | --- |
| `core/java21/src/main` | Code that does not touch Minecraft |
| `core/java21/src/minecraft`, `core/java21/src/minecraftClient` | Code and resources that touch Minecraft but not the runtime. `minecraftClient` is for the client |
| `core/java21/src/minecraft-<version>`, `core/java21/src/minecraftClient-<version>` | The parts of the above that differ between Minecraft versions |
| `core/java8/src/main` | The same code for Java 8 |
| `core/java8/src/minecraft`, `core/java8/src/minecraftClient` | Resources, and code that uses neither Minecraft nor a loader: only the JDK, `core/java8` and the libraries that Minecraft ships (Netty, log4j, Gson, Guava) and Night Config |
| `core/java8/src/minecraft-<version>`, `core/java8/src/minecraftClient-<version>` | Code that touches Minecraft, from 1.17. Before that, the class names of Minecraft on Forge and Fabric differ, so this code is in `<runtime>/java8/src` |
| `Forge/java8/declaration` | Template of the constants for the `@Mod` annotation up to 1.12.2 |
| `<runtime>/<core>/src/main`, `<runtime>/<core>/src/client` | Code and resources that touch the runtime, for the modules with that core. `client` is for the client |
| `<runtime>/<core>/src/main-<version>`, `<runtime>/<core>/src/client-<version>` | The parts of the above that differ between versions |
| `<runtime>/<module>/src/main` | Files of only one module |

- A module reads the folder without a version, and the newest folder with a version that is not newer than the module. Example: `Forge/1.21.6` reads `minecraft-1.20.5` and `main-1.21.6`
  - Every folder with a version has all classes that differ in any version, with the same names, even if some have the same contents. Split such code into small classes. For mixins, these are those with different argument types or counts
  - The build fails if such a folder is not named after a module that reads it
- Build settings common to the runtimes, such as reading the shared directories above, are in `gradle/mod.gradle.kts`
- Write shared code with Java 21 syntax. In `core/java8`, use only the syntax and API of Java 8
  - The folders with a version are compiled for the Java of the oldest Minecraft of the module: 8 before 1.17, 16 for 1.17 and 17 from 1.18. `compatibilityLevel` of the mixins and `java` in `fabric.mod.json` get the same number
  - Fabric modules of `core/java8` have no separate source set for the client, because Loom cannot split Minecraft before 1.18
  - Each variant exists only where a loader needs it
  - Fix bugs of the core in both `core/java21` and `core/java8`
- Put tests of shared code in `Fabric/<core>/src/test`. They run only in the newest Fabric module of that core, so that they do not run more than once
- The tests of `core/java8` run on Java 8 (`test`) and Java 17 (`testOnJava17`). `mise run build` runs both, and `mise run test` only the first
- The format and lint checks run only once, in `core` and the runtime modules. The runtime modules handle the files in the directories below them

## Declaration of a module

- `gradle.properties` of the module declares its jar. A directory with this file is a module, so no other file has to be changed to add one

```properties
# Forge/1.21.11/gradle.properties
version=2.0.0
changelog=First release on CurseForge.
core=java21
minecraftRange=[1.21.11,26.2)
newestMinecraft=26.1.2
loaderRange=[61.0.0,)
oldestBuildableLoader=61.0.1
newestLoader=64.1.8
```

| Key | Contents |
| --- | --- |
| `version` | Mod version of the jar |
| `changelog` | What is new in this version, in one line of English for players. It is shown on CurseForge and does not go into the jar |
| `core` | `java21` for Minecraft 1.20.5 and later, `java8` for 1.20.4 and earlier |
| `minecraftRange`, `loaderRange`, `fabricApiRange` | Ranges that the jar supports, in the form of Maven. They go into the mod metadata. `fabricApiRange` is only for Fabric |
| `newestMinecraft`, `newestLoader`, `newestFabricApi` | Newest version that is checked. Needed if and only if the range ends with `)` |
| `oldestBuildableMinecraft`, `oldestBuildableLoader`, `oldestBuildableFabricApi` | Used for the build instead of the start of the range, if the Gradle plugin cannot prepare that one |
| `mixinLevel` | Only for Forge with `core/java21`. `compatibilityLevel` of the mixins, if its Mixin does not know `JAVA_21` |
| `mappings` | Only for Forge before 1.17 where Mojang's names cannot be used, such as `stable:12-1.7.10`. The default is `official:<Minecraft>` |

- The jar is built with the oldest Minecraft, loader and Fabric API of its ranges, so it does not change when a new loader comes out
  - With `-Pend=newest`, Gradle compiles the same code with the newest ones instead, into `build/newest`, and creates no jar
  - For `core/java8`, it also creates the jar there, only to compare it. Names in these jars are changed after compiling, so the classes before that do not show everything
- End `minecraftRange` with `]` if a newer 1.x version needs another jar. In 26.x, end it with `)` at the next version that needs another jar, so that patch releases are included
- Only the newest module of each loader has no upper limit (`[26.4,)`), so that its jar may also work when a new Minecraft comes out. The tests of the scripts fail if the newest module has one, if another module has none, or if two ranges of a loader overlap
  - `max_format` in `pack.mcmeta` of the newest Forge module is the highest possible number for the same reason
- Set only the start of `loaderRange`. A loader whose development ended also gets an end
- Minecraft snapshots are not supported. Loaders for official Minecraft releases are supported from the start of the range, including betas
- What does not depend on the Minecraft version is in `gradle/libs.versions.toml`

## Versions and jar names

- The name of a jar is `serverunneedglobalip-<module>-<version>-<runtime>.jar`. Example: `serverunneedglobalip-26.2-2.0.0-neoforge.jar`
- Each jar has its own version `a.b.c`, which a person decides. No workflow changes it
  - `a`: the core was rewritten. It starts at 1 for `core/java8` and at 2 for `core/java21`
  - `b`: a new feature
  - `c`: a bug fix or a compatibility fix, such as a new upper limit
  - A jar for a new Minecraft that the jar before it does not work with starts at `a.b.0`, with the same `a.b` as that jar
- `mise run raise` raises one of them, sets the lower ones to 0 and writes the changelog. The target is a core or a module

```
mise run raise c java21 "Fix the reconnect after a lost tunnel."
mise run raise b Forge:1.20.6 Fabric:26.4 "Add a button to copy the address."
```

- Raise the version of every jar that changes for users, before opening the PR from `dev` to `main`. Changing only the `newest...` keys does not change the jar
  - A PR to `main` shows a notice for each module whose jar can change while its version stays. `./scripts/minecraft/changed.py --unraised <base> <head>` prints them locally

## Adding a new Minecraft version

- The newest jar has no upper limit, so it already starts on a new Minecraft. Check whether it works. If it does, no jar is published, and only the version is added to its file on CurseForge. Add a module only if it does not
  - Never choose code by the version at run time. The compiler and linters cannot check such code
- When a loader supports a new official release, GitHub Actions (`.github/workflows/new-minecraft.yml`) does this check. It opens a PR for that loader only, from the branch `minecraft/<runtime>/<version>` to `main`
  - What counts as support, and the loader version used, depend on the loader
    - Fabric: Fabric supports the release and a Fabric API for it is out. The newest stable Fabric Loader is used, never a beta
    - Forge: a Forge for the release is out. The latest version is used
    - NeoForge: a NeoForge for the release is out. The newest official release is used, or the newest beta if there is none
  - It checks every 6 hours. It can also be run by hand. Snapshots and loaders for snapshots are not covered
- The PR raises only the `newest...` keys in the `gradle.properties` of one module, both for a patch release (26.4.2) and for a new drop (26.5). CI uses these versions, and they do not go into the jar. The jar, its range and its version stay the same
- If the format and lint checks, the core tests and the build of that module with the oldest and the newest versions succeed, it is merged into `main` automatically and Release is run
  - Even if `main` advances in the meantime, it is merged without building again unless there is a conflict. Everything is built in the Release after the merge
  - PRs whose target is no longer `main`, and PRs that got more commits, are not merged
- Nothing is done if there is already a PR (including closed ones) for that runtime and release. Until it is merged or the range of the module ends before that release, nothing is proposed for later releases in the range either. For example, if the PR for 26.5 is not merged, 26.4.2 is still checked, but not 26.5.1 and 26.6
- If CI fails, nothing is merged and the PR remains as a draft
  - If the jar fails in the game or its code does not compile with the new Minecraft, an issue says what to do (see "[Check in the real game](#check-in-the-real-game)" for how issues are opened). A person adds a module as below
    - If the code can be changed so that one jar works with the whole range, that is possible too. Do so on the branch of the PR, and raise `c`
  - For anything else there is no issue. Open the failed run from "CI" in the PR and look at the failed job
    - If a download failed, press "Re-run failed jobs", and it continues up to the merge
    - Otherwise, fix the cause on the branch of the PR, such as a Gradle plugin that is too old to prepare the new Minecraft
  - After a push, the CI of the PR runs. When it passes, a person reviews and merges it

### Adding a module

1. Undo the automatic commit on the branch of the PR with `git revert HEAD`
2. End `minecraftRange` of the module that does not work with the release after the versions that work, such as `[26.4,26.5)`, and raise its `c`, such as `mise run raise c Fabric:26.4 "Support Minecraft 26.4.x only."`
3. Run `./scripts/minecraft/update.py <runtime> <version> --new-module`
   - It copies the module before the new one. The new module has no upper limit, or ends at the next module if there is one. Its `version` is `a.b.0` with the same `a.b`, and its `changelog` names the new Minecraft
   - It does not change the module before it
4. If code differs, add folders with the new version, such as `core/java21/src/minecraft-26.5`, as in "[Directories](#directories)". Start from a copy of the folder that the module before it reads
5. The loader and Fabric API that were found are the start of `loaderRange` and `fabricApiRange`. Lower them if older ones are confirmed to work
6. Add the module to the tables in `usage.md`, and give the row of the module before it an end, such as `26.4.x`

- Detecting and rewriting can also be done locally. Python 3.11 or later is needed

```
./scripts/minecraft/detect.py
./scripts/minecraft/update.py NeoForge 26.4.2
./scripts/minecraft/update.py Fabric 26.5 --new-module
```

## Check in the real game

- `scripts/compatibility/check.py` checks a jar with a real server and client, on the versions at one end of its ranges (`oldest` or `newest`), or on Minecraft versions inside the range with their newest loader (such as `26.4`). CI runs it for both ends, and `new-loaders.yml` for the versions inside

```
mise run build Forge:26.4
./scripts/compatibility/check.py Forge/26.4/build/libs/*.jar Forge:26.4 oldest
```

- It passes if the server starts, the server list shows the status that came over https, the player joins through UDP hole punching, the server sees the address of the player, and neither log has a warning or an error of the mod
- On Fabric, `oldest` also uses the newest loader with the oldest Minecraft. With `neoForgeRange`, the jar is also checked on NeoForge
- The games are downloaded without the mod. The mod is added after that, and the games run in a sandbox without a network. The STUN servers and the https tunnel are fake ones on 127.0.0.1
- The server is started with `eula=true`. Use it only if you agree to the [Minecraft EULA](https://aka.ms/MinecraftEULA)
- It exits with 1 if the jar failed, and with 75 if a download failed three times
- The logs and screenshots are in `build/compatibility/results`. The games stay in `build/compatibility` for the next time. Delete it when you are done, because it takes several GB
- It needs Linux on x86_64, Python 3.12 or later, `bubblewrap`, `xvfb`, `gcc`, `openssl`, `libxtst6`, `xrandr` and Mesa. No window is shown
- If a jar fails in a PR of Renovate or `new-minecraft.yml`, or in `new-loaders.yml`, an issue is opened. In every run, the logs are in the artifact `check-failed-<runtime>-<version>`
  - If the code does not compile with the newest versions in such a PR, that is reported too. PRs of people never open an issue
  - Each jar has one open issue. Its other failures are added as a comment
  - A failure that an issue of the jar already names is not reported again, also if the issue is closed

## CI/CD

- CI/CD runs on GitHub Actions. mise is not used there
- Branches
  - `main`: what is released
  - `dev`: mod features under development
- The base of a work branch and the target of its PR depend on the change

| Change | Base and target | Merge into `main` |
| --- | --- | --- |
| Anything that includes at least one change to mod features | `dev` | A person merges the PR from `dev` to `main` |
| New loaders and Minecraft versions (Renovate, `new-minecraft.yml`) | `main` | Automatic if CI passes |
| Manual changes that go with them (lowering the minimum version, fixing a new module and so on) | `main` | A person |
| Changes to anything other than mod code (`.github/`, `scripts/`, `docs/`, `Readme.md`, `renovate.json`, `mise.toml`, `config/` and so on) | `main` | A person |

- A change to mod features is a change to files that can change the contents of the jars (`core/`, `Fabric/`, `Forge/`, `NeoForge/`, `gradle/`, `*.gradle.kts`, `gradle.properties`, `gradlew*`, `LICENSE`, `licenses/`, `icon/icon.png`). Changes to support new loaders and Minecraft versions are excluded
- The person who merged into `main` checks that its Release run (including the merge into `dev`) succeeded
- PRs from `dev` to `main`
  - Before opening one, test in the real game what CI does not check, such as changed settings, error screens and the real srv.us. In Actions, also check for failures of runs started by a bot (such as the Release after an automatic merge), because failures are not notified
  - Merge it with a merge commit. Do not squash. Do not delete `dev` after the merge
  - If `main` is merged into `dev` while the PR is open, the CI of the latest commit waits for approval. Press "Approve workflows to run" in the PR to run it
- Write `Closes`, which closes an issue, in the PR to `main`. It does not close the issue in a PR to `dev`, so write them all in the PR from `dev` to `main`
- A ruleset of `main` requires a PR, but no checks and no approval. If you add rules, make sure they do not stop `POST /merges` in `new-minecraft.yml` and the automatic merges of Renovate. Do not make the jar jobs required checks, because they do not run in some PRs
- Before opening a PR to `dev`, build the modules you changed locally with `mise run build <runtime:version>`. CI builds all modules that the change can affect
- PR checks (`.github/workflows/ci.yml`)
  - The job `uploads` shows a table of what the PR would upload to CurseForge in the summary of the run. It fails if a version was raised with the old changelog
  - The format and lint checks, the core tests and the tests of the scripts (`python3 -m unittest discover -s scripts/tests`) always run
  - Only the modules that the changes can affect are built (`scripts/minecraft/changed.py`), in PRs to `dev` and to `main`

| Changed files | Modules built |
| --- | --- |
| `<runtime>/<module>/` | That module |
| `<runtime>/<core>/` | Those of that runtime and core |
| Other files in `<runtime>/` | Those of that runtime |
| `core/<core>/`, except the tests | Those of that core |
| `docs/`, `scripts/` except `scripts/compatibility/`, `icon/` except `icon.png`, `config/`, `*.md`, `renovate.json`, `mise.toml`, workflows other than `build.yml` | None |
| Anything else, such as `gradle/`, `build.yml`, `.github/actions/` and `scripts/compatibility/` | All |

- This is decided by the diff of the whole PR, so even if the base is merged into the PR, its changes are not counted
- Locally, you can check it with `./scripts/minecraft/changed.py <base> <head>`

- Building the modules (`.github/workflows/build.yml`)
  - Each module has its own job, in parallel. The list of jobs is made from the `gradle.properties` files, so the workflow does not need changes when a module is added
  - A job builds the jar and compiles the code with the newest versions of the ranges. A notice is shown if the classes of both differ (for `core/java8`, the contents of the jars), because then the jar may fail with the newest versions. `scripts/compatibility/differing.py` leaves out the one difference that is known to be harmless, in how `@ModifyArg` is stored
  - Then the jar is checked in the real game with the oldest and the newest versions (see "[Check in the real game](#check-in-the-real-game)")
  - The jar is uploaded as an artifact only if all of this passed. A re-run replaces the artifact of the earlier attempt
  - If one fails, the others still run to the end. The failed jar can be identified by the job name, such as `Forge:26.2`
  - The core tests run only once, in a separate job. Locally, `mise run build <runtime:version>` builds the same jar
- Cache
  - The Gradle plugins and other things that every job uses share one cache
  - Preparing Forge (decompiling and so on) takes 4 to 8 minutes for each version, so `main` saves the result for the oldest versions of each module. PRs only read it
    - The result for the newest versions is not saved, because each new loader would add one and push the others out of the 10GB limit
    - Until the result of a module is on `main`, and always for the newest versions, the job prepares Forge itself
  - Fabric and NeoForge need only about 1 minute to prepare, so nothing is saved
- Release (`.github/workflows/release.yml`)
  - When `main` changes, every module is built, and the jars stay available as artifacts for 30 days. If all pass, the jars whose version was raised are uploaded to CurseForge (see "[Publishing on CurseForge](#publishing-on-curseforge)")
  - Only one runs at a time, and the others wait for it
  - The automatic merge of `new-minecraft.yml` does not trigger it, because it is a push with `GITHUB_TOKEN`, so that workflow runs it
  - Separately from the build, `main` is merged into `dev`
    - It fails if there is a conflict. Merge `main` into a branch made from `dev`, fix the conflict, and open a PR to `dev`. If both raised a `version`, keep the higher one. It is tried again automatically the next time `main` changes
    - If it fails with HTTP 403, do the merge with your own token that can change workflows (`gh api 'repos/{owner}/{repo}/merges' -f base=dev -f head=main`). PRs that changed `.github/workflows/` have been merged automatically, but `GITHUB_TOKEN` may be refused if `dev` also changed the same workflow
- When a new version of a mod runtime is out, renovate opens a PR
  - There is one PR for each runtime, to `main`. It raises only `newestLoader` and `newestFabricApi` of the modules, so the jars stay the same. CI compiles the code with these versions
  - A PR whose CI has all succeeded is merged automatically the next time Renovate runs (about 4 hours later, up to 2 PRs at a time)
    - It is not merged if CI failed, has not finished, or has no result
    - To stop a PR, add the label `stop-updating`. If you only close it, it is created again and merged
  - It looks for new versions about every 4 hours. While no Renovate PR has ever been merged, this is once a day
  - It proposes only versions for the newest Minecraft version of each module. `new-loaders.yml` checks the others. It does not propose versions for snapshots, or for modules whose `loaderRange` has an end
  - NeoForge betas are proposed only for Minecraft versions that use a beta. When the official release is out, that one is proposed
  - If the next version comes out before the merge, the same PR is updated
  - If the build does not pass, fix it on the branch of that PR, and raise `c` of the jars that the fix changes. After a manual commit, Renovate neither updates nor merges the PR, so a person merges it
  - The settings in `renovate.json` on `main` are used. To stop it, add `"enabled": false` in `main` and close the remaining PRs
- New loaders for the older Minecraft versions of a range (`.github/workflows/new-loaders.yml`)
  - Once a day, it looks for the newest loader and Fabric API of every Minecraft version in the range of each jar, except the newest checked one. It builds the jars that have not passed with them yet from `main`, and checks them in the real game
  - It never opens a PR, and changes neither a commit nor a version. If a jar fails, it opens an issue
  - What passed is kept for 90 days in the artifact `checked-versions` of its last run, by the name of the jar. After a jar gets a new version, everything is checked again
    - If the artifact is damaged, delete it, and the one before it is used. To check everything again, delete all of them
  - What failed is checked again every day, and the run is red until it passes, a newer loader is out, or the jar gets a new version. If a download fails three times, the run is red too, but there is no issue
  - Not checked: a build that a newer one replaced on the same day, a Fabric API that does not name its exact Minecraft version (some before 1.18.2), and a loader after the end of a closed `loaderRange`
  - GitHub stops scheduled workflows after 60 days without activity in the repository. Enable them again in Actions

## Publishing on CurseForge

- To publish a change, raise the version of the jars with a changelog (`mise run raise`) and merge `dev` into `main`. There is no other step. Look at the table in the job `uploads` of the PR before the merge
- Release (`.github/workflows/release.yml`) uploads the files that it built and checked itself, if all jars of the run passed
  - It goes back over the commits of `main` to the last one whose run got through the job "Plan the uploads", and uploads every jar whose version is higher than any it had up to that commit. So the jars of a run that failed earlier are not lost. If only other things changed, nothing is uploaded
  - If GitHub does not show what the run of a commit did, because it was deleted or cancelled while it waited, the jars up to that commit count as uploaded, and a warning in the run says so. GitHub deletes runs after 90 days at the latest. Only jars that a failed run had left can be missing then
    - If one push brings several commits to `main`, such as with "Rebase and merge", only the last one gets a run. GitHub's list of pushes shows this, and that run uploads the jars of all of them
  - It never asks CurseForge which files exist. If a jar was uploaded on the website before `main` had its version, it is uploaded again when the version is raised
  - Before the first upload, it checks that CurseForge accepts the token, that the project ID is a number, and that CurseForge has every Minecraft version and loader. If anything is wrong, nothing is sent
  - It cannot check whether the project ID is the right one, so compare it with CurseForge before the first merge. The job "Check the uploads" shows it too
  - The scripts are in `scripts/curseforge/`
- A file is marked with every Minecraft release in the range of the jar up to the newest checked one, its loader, `Client` and `Server`. `Forge/1.20` also gets NeoForge. Fabric jars require Fabric API
- When a published jar passes the check on a new Minecraft version, that version is added to its file automatically (see "[Adding Minecraft versions to a published file](#adding-minecraft-versions-to-a-published-file)")
- If a version is raised again before it was published, its `changelog` has to cover everything since the last published one
- A version that `main` had before is not uploaded again, such as after a revert. Raise `c` instead

### Settings

- They are in Settings > Environments > `curseforge` of the repository. Only runs on `main` can read them

| Name | Kind | Value |
| --- | --- | --- |
| `CURSEFORGE_TOKEN` | Environment secret | A token from <https://authors.curseforge.com/#/settings/api-tokens> |
| `CURSEFORGE_PROJECT_ID` | Environment variable | The number of the project, which its overview in the author portal shows |

- After setting or correcting one, press "Re-run failed jobs" in the failed Release

### If an upload fails

- The first jar that is not stored stops the others. Look at the answer of CurseForge in the log of "Send the jar", fix the cause and press "Re-run failed jobs". Only the missing jars are sent
- If it is not clear whether CurseForge stored a jar, such as after a time-out, no re-run sends it again, and the job "Look for unclear uploads" stays red. Look at the "Files" tab of the project on CurseForge
  - If the jar is there and belongs in `files.json`, enter its file ID there (see "[Adding Minecraft versions to a published file](#adding-minecraft-versions-to-a-published-file)"). For another jar, do nothing
  - If it is not there after some minutes, upload it by hand as below
- If the build or the check failed, re-run the run of the newest commit of `main`, or push the fix. Older runs then upload nothing
- To upload a missing jar by hand, run Release on `main` with its module in `jars`, such as `Forge:1.20 Fabric:26.4`. This builds, checks and uploads just these jars
  - It does not know whether they were uploaded before, so look at the "Files" tab first. Do not re-run the failed uploads of an earlier run for the same jar after that
  - It refuses a jar that the next run uploads anyway. Without `jars`, a run that was started by hand uploads nothing
- A re-run is possible for 30 days. After that, upload the missing jars by hand

### Adding Minecraft versions to a published file

- Every 6 hours, `.github/workflows/add-minecraft-versions.yml` adds the Minecraft releases that a published file lacks: all in the range of the jar on `main`, up to the newest checked one. This includes a late one in between, such as 26.2.1, even before `new-loaders.yml` has checked it. It builds nothing. It can also be run by hand on `main`
- The upload API cannot list files, so `files.json` on the branch `curseforge-files` says which files there are. Never delete this branch
  - It has the jars whose range can still grow (those with `newestMinecraft`), each with its `version`, the ID of its `file`, the `minecraft` versions of the file, and the `commit` that it was built from. Release writes the entry after an upload
  - After changing the versions of a file on the website, change `minecraft` too. Otherwise the next addition can undo it
  - No version is ever removed automatically. Before removing one by hand, make sure that `main` does not declare it any more, or it is added again
- After a failure, it is tried again every 6 hours. The log names the jar

| Error | What to do |
| --- | --- |
| The file ID is not known | If Release has not uploaded the jar yet, finish that. Otherwise enter the jar in `files.json`. The ID and the versions are in the "Files" tab |
| The code changed after the upload | Raise `c` of the jar. If the change does not matter for Minecraft, set `commit` as the error says |
| CurseForge did not confirm the version | If the website shows the version, add it to `minecraft`. If the error stays, add it on the website, too |
| CurseForge does not list the version, or has several IDs | Wait. If the error stays, ask the support of CurseForge |

## License

- The mod itself is under the MIT License ([LICENSE](../../LICENSE)). It is included at the root of every jar
- night-config, which is bundled (Jar-in-Jar) in the Fabric jars, is under LGPL-3.0. The full texts of LGPL-3.0 and GPL-3.0 and a notice are included in `licenses/night-config/` of every Fabric jar (the originals are in `Fabric/licenses/night-config/`)
- jsch, which is bundled in every jar, is under a BSD license. JZlib inside it is also under BSD, and jBCrypt is under ISC. The full texts and a notice are included in `licenses/jsch/` of every jar (the originals are in `licenses/jsch/`)
- The Forge and NeoForge jars of `core/java8` contain the classes of jsch, and up to 1.13.2 also those of night-config (the one in Forge for 1.13.2 is too old), moved to `dev.sugawa.serverunneedglobalip.library`. The other jars contain the unchanged libraries (Jar-in-Jar). The moved ones have their own notices, in `core/java8/licenses/`
  - From 1.17, they also contain the classes of jsch for Java 9 to 16, which ED25519 needs. Forge before 1.17 cannot read such classes

## Implementation policy

### Namespace

- `dev.sugawa`

### ModID

- `serverunneedglobalip`

### Wording

- Write logs (everything from info to debug) and exception messages in English. Write texts shown on the screen in `lang/`, for each Minecraft language
  - `core/java8` logs with log4j, because Minecraft before 1.18.2 has no slf4j. Old versions evaluate `${...}` in messages, so pass every value that is not a number, an enum or a literal through `LogText.of`. In code for Minecraft, log only one finished string, optionally with an exception, because old versions lack the other methods
  - The build converts the language files to `.lang` for Forge up to 1.12.2
  - Write the comments in the config files and the mod description in English too
- Write source comments, Javadoc, commit messages and PRs in English
- When you change `docs/ja` or `docs/en`, make the same change in both
- When you change a config item, also change the example files in `docs/ja/config` and `docs/en/config`
  - The ones in `docs/en/config` are the same as the files that the `core/java21` jars generate with the default values. `core/java8` differs only in the default and the comment of `GENERATE_KEY_TYPE` and in the example in the comment of `KEY`. The ones in `docs/ja/config` differ only in that the comments are in Japanese

### Config

- See [howtowork.md](howtowork.md#config) for the list of config items and their default values
- core does not read the config files
  - core has a config management class, and the code of each runtime passes a config provider to it
  - core gets the values through the config provider
- Forge, NeoForge with `core/java21`
  - The config provider is implemented with the standard config feature of each
  - On NeoForge, the config type for servers (`SERVER`, or `SYNCED` on 26.3 and later) is not used, so that the server settings are not sent to players
  - On NeoForge from 1.21, the standard feature is not allowed to recreate files that cannot be read as toml or files edited while running. The values read at startup stay in use
  - When missing config items and the like are added, unknown items and comments written by the user are removed. The original file remains as `.bak`
    - The comments are compared too, so changing the description of a config item rewrites existing files once at the next start
  - On Forge, and on NeoForge for 1.20.5 and 1.20.6, the file is read only once with the standard config definition (`ForgeConfigSpec`, `ModConfigSpec`), and it is not registered with the loader
    - If it were registered, it would be reread and rewritten on edits while running, and written back at shutdown too. The server that the player joins could also change the values
- `core/java8`, on every runtime
  - One config provider reads the files with Night Config, because Forge before 1.13 has no standard config feature for toml
  - When it adds missing config items, it keeps unknown items and comments. The original file remains as `.bak`
- Fabric with `core/java21`
  - There is no standard config feature, so the config provider is implemented from scratch
  - It reads toml files with the same names and format, in the same directory as on Forge and NeoForge
  - A toml library is embedded in the Fabric jars
- core writes a value only when it writes the path of a key that was created automatically or is in the default location to `KEY`
  - If it cannot write it, it warns and continues. The next start uses the same key in the default location
  - Relative paths are based on the game directory passed by the runtime
- When core writes the value of a config item, on every runtime it rereads the file with Night Config, changes only that item, and writes the file
- When missing config items are added and when a value is written, the file is overwritten in place instead of replaced, so that its permissions do not change. Night Config does the formatting
  - The standard feature of NeoForge from 1.21 replaces the file, so before registering, the file is corrected and written with `ModConfigSpec`, and the standard feature is not left to correct it
  - `.bak` is created with the same name as the standard of Forge and NeoForge. NeoForge's own backup does not run if the mod adds the items first, and it is private and cannot be called, so the mod makes its own. Fabric with `core/java21` does not create one
- On every runtime, a file that cannot be read as toml is not rewritten
  - The server shows the reason and the action to take, and does not start ServerUnneedGlobalIP. Minecraft keeps running
  - The client logs the error and uses the default values

| Type | File name | Location |
| --- | --- | --- |
| `CLIENT` | `<modid>-client.toml` | `config` |
| `COMMON` | `<modid>-common.toml` | `config` |
| `SERVER` | `<modid>-server.toml` | `config` |
