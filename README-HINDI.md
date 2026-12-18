# MineTpa 1.0.0 — Source + GitHub Build Guide

## Features
- `/tpa` opens a 27-slot styled menu.
- Send TPA opens an online-player selector.
- Click a player head/name to send request.
- Accept, deny, cancel buttons and `/tpaccept`, `/tpdeny`, `/tpacancel`.
- Configurable expiry and cooldown; request timeout cleanup.
- Permission: `minetpa.use` (default true).

## Important compatibility note
This starter source targets the Paper API 1.21.4 and Java 25 because the exact API artifact for the server label “26.3” has not been independently verified here. Do not assume it is guaranteed compatible with your 26.3 server. Build and test on a copy/staging server first. If 26.3 is a future/new API line, update the `paper-api` dependency in `pom.xml` to the matching official Paper API version after confirming its release notes.

## Mobile-friendly GitHub Actions build
1. GitHub app/site kholo and sign in.
2. `New repository` → name `MineTpa` → Public or Private → Create repository.
3. ZIP extract karo. Extracted `MineTpa` folder ke andar ki files/folders repository ke root me upload karo. `pom.xml`, `src`, `README-HINDI.md` root par dikhne chahiye.
4. Repository me `Actions` tab → `set up a workflow yourself` choose karo.
5. File name `.github/workflows/build.yml` rakho, then paste:

```yaml
name: Build MineTpa
on:
  workflow_dispatch:
  push:
    branches: [ main ]
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '25'
          cache: maven
      - name: Build plugin
        run: mvn -B clean package
      - uses: actions/upload-artifact@v4
        with:
          name: MineTpa-JAR
          path: target/MineTpa-1.0.0.jar
```
6. `Commit changes` dabao. Actions workflow run hoga.
7. Green tick aane par workflow open karo → `Artifacts` → `MineTpa-JAR` download karo → ZIP extract karo. Andar `MineTpa-1.0.0.jar` milega.
8. Server band karo, JAR `plugins` folder me upload karo, server start karo. `plugins/MineTpa/config.yml` banega.

## Commands
- `/tpa` — menu
- `/tpa <player>` — direct request
- `/tpaccept`, `/tpdeny`, `/tpacancel`

## Notes
- This is starter source aligned to the Paper 26.3 API line; it has not been compiled or tested on your hosting panel in this session. Test on a backup/staging server before production.
- If a player is in another world, the plugin currently permits teleporting across worlds.
- Keep backups and test permissions/config on a test server before production.
