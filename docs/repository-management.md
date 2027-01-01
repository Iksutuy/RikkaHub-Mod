# Repository management — RikkaHub-Mod

RikkaHub-Mod 是 [rikkahub/rikkahub](https://github.com/rikkahub/rikkahub) 的个人修改版（fork），用于在
Android 版 RikkaHub 上做定制需求。上游 README 明确说明不接受 Pull Request，因此所有改动只保留在本 fork。

## Layout and remotes

| Remote | URL | Purpose |
| --- | --- | --- |
| `origin` | `https://github.com/Iksutuy/RikkaHub-Mod.git` | Fork；分支、PR 与发布的唯一目标 |
| `upstream` | `https://github.com/rikkahub/rikkahub.git` | 上游源码；只做 fetch 与 merge forward |

本地 `master` 跟踪 `origin/master`。功能分支基于 `master`，推送到 `origin`，通过 PR 合入 fork 的
`master`。Fork 中从上游复制来的其他分支只读，不在其上开发。

```bash
git fetch upstream --prune
git switch -c feat/<topic> origin/master
# ... commit with Conventional Commits ...
git push -u origin feat/<topic>
gh pr create --base master --head feat/<topic> --fill
```

上游同步：`git fetch upstream --prune` 后在 `sync/upstream-YYYYMMDD` 分支
`git merge upstream/master`（不 rebase、不 force-push 已共享分支），解决冲突并验证后 PR 合入 `master`。

## Fork-only files and upstream merges

- `docs/repository-management.md`（本文件）与 `.gitignore` 中的 `/docs/local/` 条目由 fork 维护。
- `docs/local/` 记录本地工作笔记（不入库、不被上游影响）。
- 业务改动尽量小而自包含；涉及上游已有文件时保持最小 diff，便于上游同步时解决冲突。

## Build environment

通用要求（与上游 CI 一致）：JDK 21、Android SDK（platform `android-37.2`、build-tools `37.0.0`）、
NDK `28.2.13676358`、CMake `3.22.1`、Node 22+ 与 pnpm 11+。`app/build.gradle.kts` 的
`signingConfigs.release` 从 `local.properties` 读取 `storeFile` / `storePassword` / `keyAlias` /
`keyPassword`；这些内容不入库。

本机（沙箱环境）已验证的配置与命令：

- `local.properties`：`sdk.dir=/root/Projects/.tools/android-sdk`（已 gitignore）。
- `GRADLE_USER_HOME=/root/Projects/.gradle-home`（`/root/.gradle` 在沙箱只读），
  `ANDROID_USER_HOME=/root/Projects/.tools/android-user-home`。
- `app/google-services.json` 必须有（Google Services 插件要求）；本机使用占位文件，
  已被 `app/.gitignore` 忽略，不提交到 Git。
- `web-ui` 需先安装依赖：`pnpm install --frozen-lockfile`（`web` 模块的 `preBuild` 会执行 `pnpm run build`）。

```bash
cd /root/Projects/RikkaHub-Mod
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export GRADLE_USER_HOME=/root/Projects/.gradle-home
export ANDROID_USER_HOME=/root/Projects/.tools/android-user-home
(cd web-ui && pnpm install --frozen-lockfile)
./gradlew :app:assembleGithubDebug
```

基线（2027-01-01）：`BUILD SUCCESSFUL in 13m 58s`，296 个任务，产物位于
`app/build/outputs/apk/github/debug/`（universal / arm64-v8a / x86_64），
`applicationId=me.rerere.rikkahub.debug`、`versionName=3.5.1`、`versionCode=205`。
构建日志中的 Kotlin daemon `Read-only file system` 报错来自 `/root/.local/share/kotlin/daemon`，
不会导致构建失败；后续可通过设置可写的 `HOME`/`XDG_DATA_HOME` 消除。

## CI and cloud builds

- `.github/workflows/ci.yml` 在 push 到 `master`、PR 到 `master` 以及手工 `workflow_dispatch` 时运行；
  使用 JDK 21、Node 22 + pnpm 11，安装 web-ui 依赖后构建 debug APK、运行 search/app 单测与
  `spotlessCheck`，并把 `app/build/outputs/apk/github/debug/*.apk` 上传为 artifact
  `rikkahub-mod-github-debug`。
- CI 不提交真实 Firebase 配置：有仓库 secret `GOOGLE_SERVICES_JSON` 时写为
  `app/google-services.json`，否则复制 `.github/ci/google-services.json` 占位文件。
- 上游 `release.yml` / `daily-build.yml` 在 fork 中保持禁用（依赖上游 secrets）。
- `.github/workflows/release-fork.yml` 在推送 `*-mod.*` tag 时构建签名 release APK 并创建正式
  GitHub Release；发布说明从 `docs/releases/<tag>.md` 读取，产物为
  `rikkahub-mod-<tag>-arm64-v8a.apk`、`rikkahub-mod-<tag>-universal.apk` 与 `mapping-<tag>.zip`。

## Versioning and releases

- 版本号在 `app/build.gradle.kts` 的 `versionCode` / `versionName`。
- Fork 版本规则：`<上游版本>-mod.<序号>`（如 `3.5.1-mod.1`），每次发布递增 `versionCode`（首个为 206）；
  tag 与 `versionName` 必须一致，且先提交 `docs/releases/<tag>.md`。
- 发布流程：合并发布 PR 后推送 tag → CI 构建签名 release APK → 自动创建 GitHub Release。
- Release 签名使用仓库外生成的 keystore，通过 GitHub Actions secrets 注入：
  `RELEASE_KEYSTORE_BASE64`、`RELEASE_STORE_PASSWORD`、`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD`。
  不得改用 debug 签名或临时密钥。
- `applicationId` 保持 `me.rerere.rikkahub`（debug 变体为 `me.rerere.rikkahub.debug`）。
  release 包与官方签名不同，不能覆盖安装官方版；需先卸载官方版（本地数据不互通）。
- 许可证：上游为 AGPL-3.0，fork 保持 AGPL-3.0，不改许可证。

## Tests and checks

```bash
./gradlew test          # JVM 单元测试
./gradlew lint          # Android Lint
./gradlew spotlessCheck # 格式检查（只检查相对 origin/master 改动过的文件）
```
