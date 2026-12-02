# เทมเพลต: Build APK → GitHub Release (Kotlin / Android)

> ใช้ซ้ำได้ทุกโปรเจค Kotlin/Android  
> แทนค่าตัวแปรที่เขียนเป็น `<...>` ด้วยค่าของโปรเจคนั้นๆ  
> หลักการ: ตรวจสอบก่อนแก้ → verify ก่อน publish → 1 release = 1 commit + 1 tag

---

## 0. หลักการยึดก่อนเสมอ

1. **อย่าแก้ของผู้ใช้ก่อนตรวจสอบ** — ดู `git status` ก่อนเสมอ
2. **Source of truth = โค้ด** — เวอร์ชันมาจาก `app/build.gradle.kts`, ไม่ใช่เดาจากชื่อไฟล์
3. **ตรวจสอบก่อนประกาศสำเร็จ** — manifest, checksum, asset บน GitHub ต้องตรง
4. **1 release = 1 commit + 1 tag** — อย่าปน release กับ commit อื่น
5. **Publish เป็น irreversible** — ตรวจ asset/notes ให้พร้อมก่อน `gh release create`

---

## 1. Preflight (ตรวจสภาพแวดล้อม + repo)

```bash
# เครื่องมือ
java -version
echo "JAVA_HOME=$JAVA_HOME"
echo "ANDROID_HOME=$ANDROID_HOME"
echo "GRADLE_HOME=$GRADLE_HOME"
sdkmanager --version
adb version

# repo
git status --short --branch
git remote -v
git log -5 --oneline --decorate
git tag --sort=-version:refname | head -10
gh auth status
gh release list --limit 10
```

ตัดสินใจจาก preflight:

| คำถาม | ดูจาก |
|---|---|
| เวอร์ชันใหม่คืออะไร | tag ล่าสุด + `versionCode/versionName` ใน `app/build.gradle.kts` |
| มีของผู้ใช้ค้างไหม | `git status` (M / D / ??) |
| release เก่าใช้ APK แบบไหน | `gh release view <tag> --json assets` |
| มี keystore สำหรับ release-signed ไหม | `KEYSTORE_PATH`, `my-upload-key.jks` |
| build จะพังเพราะไฟล์หายไหม | grep หา `R.font`, `R.raw` เทียบกับไฟล์ที่ถูกลบ |

---

## 2. ติดตั้ง Gradle + Android SDK แบบ Global (Windows, ไม่ต้อง admin)

หลักการ: **pin version → download → verify SHA256 → extract → ตั้ง env → verify**

```powershell
$version = '<GRADLE_VERSION>'              # เช่น 9.3.1
$target  = "$env:USERPROFILE\Tools\gradle"
$zip     = "$env:TEMP\gradle-$version-bin.zip"
$zipUrl  = "https://services.gradle.org/distributions/gradle-$version-bin.zip"
$shaUrl  = "$zipUrl.sha256"

Invoke-WebRequest -Uri $zipUrl -OutFile $zip -UseBasicParsing

# ⚠️ สำคัญ: response เป็น byte[] ต้อง decode ก่อน split
$shaResp = Invoke-WebRequest -Uri $shaUrl -UseBasicParsing
$shaText = if ($shaResp.Content -is [byte[]]) {
  [Text.Encoding]::UTF8.GetString($shaResp.Content)
} else { [string]$shaResp.Content }
$expected = ($shaText -split '\s+')[0].Trim().ToLower()

$actual = (Get-FileHash $zip -Algorithm SHA256).Hash.ToLower()
if ($actual -ne $expected) { throw "SHA mismatch: $actual vs $expected" }

Expand-Archive $zip "$env:TEMP\gradle-stage" -Force
Copy-Item "$env:TEMP\gradle-stage\gradle-$version\*" $target -Recurse -Force

[Environment]::SetEnvironmentVariable('GRADLE_HOME', $target, 'User')
$p = [Environment]::GetEnvironmentVariable('Path','User')
$parts = @($p -split ';' | Where-Object { $_.Trim() -ne '' -and $_ -ine "$target\bin" })
[Environment]::SetEnvironmentVariable('Path', (@("$target\bin") + $parts) -join ';', 'User')

& "$target\bin\gradle.bat" --version
```

SDK (ถ้ามีอยู่แล้วแค่ verify):

```powershell
$sdk = "$env:LOCALAPPDATA\Android\Sdk"
[Environment]::SetEnvironmentVariable('ANDROID_HOME',     $sdk, 'User')
[Environment]::SetEnvironmentVariable('ANDROID_SDK_ROOT', $sdk, 'User')
# Path ต้องมี: ...\Android\Sdk\cmdline-tools\latest\bin และ ...\Android\Sdk\platform-tools
sdkmanager --version
```

**กับดักที่เจอจริง**

- `Content` จาก `.sha256` เป็น `byte[]` → ถ้า split ตรงๆ จะได้ `"98"` (ASCII ของ `'b'`) แล้ว checksum fail ทั้งที่ zip ถูกต้อง
- แก้ env ใน registry → **ต้องเปิด shell/IDE ใหม่** ถึงจะเห็น PATH ใหม่
- ไม่มี admin → ทำ User scope อย่าพยายาม Machine scope

---

## 3. จัดการ working tree (ขั้นตอนที่คนมักข้าม)

| สถานะ | ความหมาย | การตัดสินใจ |
|---|---|---|
| `M app/build.gradle.kts` | มีคน bump version ไว้ | เก็บไว้ ใช้เป็น source of truth |
| `M README.md` | มีคนแก้ข้อความ | เก็บไว้ |
| `D font/*.ttf` แต่โค้ดใช้ `R.font.*` | **build จะพัง** | `git restore -- <files>` |
| `D gradle.properties` | หาย `-Xmx2g` → D8 OOM | `git restore -- gradle.properties` |
| `D gradlew.bat`, wrapper props | ตั้งใจใช้ global Gradle | ปล่อย deletion ได้ |

```bash
# ตรวจหาการอ้างอิงก่อนลบ/กู้
grep -rn "R.font\|R.raw" app/src/main --include=*.kt --include=*.xml

# กู้เฉพาะที่จำเป็น
git restore -- app/src/main/res/font/<file>.ttf gradle.properties
```

> ถ้าไม่แน่ใจว่าการลบตั้งใจหรือไม่ → **ถามผู้ใช้ก่อน** อย่าเดา

---

## 4. เทมเพลต `build.sh` (ใช้ซ้ำได้ทุกโปรเจค Kotlin)

```bash
#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"
MODE="${1:-debug}"

# 1) หา Gradle: global → PATH → wrapper → cache
GRADLE_CMD=""
if [ -n "${GRADLE_HOME:-}" ] && [ -x "$GRADLE_HOME/bin/gradle" ]; then
  GRADLE_CMD="$GRADLE_HOME/bin/gradle"
elif command -v gradle >/dev/null 2>&1; then
  GRADLE_CMD="$(command -v gradle)"
elif [ -x "./gradlew" ]; then
  GRADLE_CMD="./gradlew"
else
  GRADLE_CMD=$(find "$HOME/.gradle/wrapper/dists" -type f -name gradle 2>/dev/null | head -n 1 || true)
fi
[ -n "$GRADLE_CMD" ] || { echo "[Build] Gradle not found" >&2; exit 1; }

# 2) ตั้ง SDK env ถ้าไม่มี
if [ -z "${ANDROID_HOME:-}" ] && [ -z "${ANDROID_SDK_ROOT:-}" ]; then
  for C in "$HOME/AppData/Local/Android/Sdk" "$HOME/Android/Sdk" "/opt/android-sdk"; do
    [ -d "$C" ] && { export ANDROID_HOME="$C" ANDROID_SDK_ROOT="$C"; break; }
  done
else
  export ANDROID_HOME="${ANDROID_HOME:-$ANDROID_SDK_ROOT}"
  export ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-$ANDROID_HOME}"
fi

# 3) อ่านเวอร์ชันจากโค้ด
VERSION=$(grep -E '^[[:space:]]*versionName[[:space:]]*=' app/build.gradle.kts \
  | head -n1 | sed -E 's/.*versionName[[:space:]]*=[[:space:]]*"([^"]+)".*/\1/')

echo "[Build] Gradle=$GRADLE_CMD  SDK=${ANDROID_HOME:-<unset>}  Version=$VERSION"

run_gradle_safe() {
  "$GRADLE_CMD" "$@" && return 0
  echo "[Build] retry without incremental/cache..." >&2
  "$GRADLE_CMD" "$@" -Pkotlin.incremental=false --no-configuration-cache
}

publish_apk() {
  local src="$1"
  [ -f "$src" ] || { echo "[Build] APK missing: $src" >&2; return 1; }
  local dest="$(dirname "$src")/<APP_NAME>-$VERSION.apk"
  cp "$src" "$dest"
  echo "[Build] APK: $dest ($(wc -c < "$dest" | tr -d ' ') bytes)"
  command -v sha256sum >/dev/null && echo "[Build] SHA256: $(sha256sum "$dest" | cut -d' ' -f1)"
}

case "$MODE" in
  debug)   run_gradle_safe :app:assembleDebug;   publish_apk app/build/outputs/apk/debug/app-debug.apk ;;
  release) run_gradle_safe :app:assembleRelease; publish_apk app/build/outputs/apk/release/app-release.apk ;;
  bundle)  run_gradle_safe :app:bundleRelease ;;
  test)    run_gradle_safe :app:testDebugUnitTest ;;
  verify)  run_gradle_safe :app:testDebugUnitTest :app:assembleDebug; publish_apk app/build/outputs/apk/debug/app-debug.apk ;;
  clean)   "$GRADLE_CMD" :app:clean ;;
  *) echo "Usage: ./build.sh [debug|release|bundle|test|verify|clean]" >&2; exit 1 ;;
esac
```

เปลี่ยน `<APP_NAME>` เป็นชื่อแอป (เช่น `prism-flow`)

---

## 5. Build + ตรวจสอบผล

```bash
bash -n build.sh                          # 1. ตรวจ syntax
"$GRADLE_HOME/bin/gradle" --stop           # 2. ลบ daemon เก่าที่กิน memory

GRADLE_HOME="<PATH_TO_GRADLE>" bash build.sh debug

# 3. ตรวจ APK
apkanalyzer manifest application-id <APK>
apkanalyzer manifest version-name   <APK>
apkanalyzer manifest version-code   <APK>
apkanalyzer manifest min-sdk        <APK>
sha256sum <APK>
```

**เช็กลิสต์ผ่าน build**

- [ ] `BUILD SUCCESSFUL`
- [ ] `versionName` ตรงกับ `build.gradle.kts`
- [ ] `versionCode` เพิ่มจาก release ก่อนหน้า
- [ ] `applicationId`, `minSdk` ตรงที่ตั้งใจ
- [ ] SHA256 บันทึกไว้ใส่ release notes

---

## 6. Commit → Push → Tag → Release

```bash
git add -A
git commit -m "release: v<VERSION> - <short summary of new features>"
git push origin main

git tag -a v<VERSION> -m "<Project> v<VERSION>"
git push origin v<VERSION>
```

เขียน notes ลงไฟล์:

```markdown
# <Project> v<VERSION>

## Download
- `<APP_NAME>-<VERSION>.apk` (<SIZE> bytes)
- Android <MIN>+, 64-bit (<ABIs>)
- SHA256: `<HASH>`

## What's new
- <feature 1>
- <feature 2>

## Build details
- Gradle <VER>, AGP <VER>, Kotlin <VER>
- <debug-signed / release-signed>
```

```bash
gh release create v<VERSION> \
  --repo <OWNER>/<REPO> \
  --title "<Project> v<VERSION>" \
  --notes-file release-notes.md \
  <PATH_TO_APK>
```

ตรวจอีกครั้ง:

```bash
gh release view v<VERSION> --repo <OWNER>/<REPO> --json tagName,assets,url
git status --short --branch     # ต้องสะอาด
```

---

## 7. Error playbook (จากสิ่งที่เจอจริง)

| อาการ | สาเหตุ | แก้ |
|---|---|---|
| `D8: OutOfMemoryError` / daemon thrashing | `gradle.properties` หาย → heap 512 MiB | กู้คืน `-Xmx2g`, `workers.max=2`, Kotlin in-process |
| `R.font.xxx` unresolved | ไฟล์ฟอนต์ถูกลบแต่โค้ดยังใช้ | `git restore` ฟอนต์ หรือแก้ `Type.kt` |
| `gradle: command not found` | PATH ยังไม่เห็นของใหม่ | ใช้ `GRADLE_HOME/bin/gradle` หรือเปิด shell ใหม่ |
| SHA256 mismatch ทั้งที่ zip ถูก | `.sha256` เป็น `byte[]` | decode UTF8 ก่อน split |
| `sdkmanager` เตือน XML v4 | cmdline-tools เก่า | cosmetic; อัพเดต cmdline-tools ได้ |
| `gh` ขึ้นบัญชีผิด | มีหลาย account | ใส่ `--repo <OWNER>/<REPO>` เสมอ |
| `java_pid*.hprof` ปรากฏ | JVM OOM dump | `rm -f java_pid*.hprof` |
| push SSH fail | remote เป็น SSH | ตรวจ key หรือ `gh auth setup-git` |

---

## 8. Checklist ก่อนตอบผู้ใช้ว่าสำเร็จ

- [ ] working tree สะอาด / commit ครบ
- [ ] tag pushed ขึ้น remote
- [ ] release มี asset ครบ ขนาด + SHA256 ตรงไฟล์ local
- [ ] manifest version/code/minSdk ตรง
- [ ] บอกผู้ใช้ถึงข้อยกเว้นที่ตัดสินใจแทน (เช่น debug-signed, ไฟล์ที่กู้คืน, deletion ที่ commit ไป)
- [ ] แจ้งให้เปิด shell ใหม่เพื่อ PATH

---

## 9. วิธี reuse ในโปรเจคใหม่ (สรุปสั้นๆ)

1. Copy section 2 (install) → เปลี่ยน `<GRADLE_VERSION>`
2. Copy section 4 (`build.sh`) → เปลี่ยน `<APP_NAME>`
3. Bump `versionCode/versionName` ใน `app/build.gradle.kts`
4. ทำ preflight → triage → build → verify
5. commit → push → tag → `gh release create`
6. ใช้ checklist ข้อ 8 ปิดท้าย

---

## 10. ตัวอย่างค่าจากโปรเจค PrismFlow v1.1 (เก็บไว้เป็น reference)

| ตัวแปร | ค่าจริง |
|---|---|
| `<GRADLE_VERSION>` | `9.3.1` |
| `GRADLE_HOME` | `C:\Users\A\Tools\gradle` |
| `<APP_NAME>` | `prism-flow` |
| `<VERSION>` | `1.1` (`versionCode 2`) |
| `<OWNER>/<REPO>` | `indyshares/PrismFlow` |
| APK | `app/build/outputs/apk/debug/prism-flow-1.1.apk` |
| ขนาด | `145318091` bytes |
| SHA256 | `1ef7cf70bba2999b8c6272652ea0f787ccef2387c4255ab560505eb6ff1231fa` |
| Release | `https://github.com/indyshares/PrismFlow/releases/tag/v1.1` |
| Commit | `73d3f27` |

---

## 11. หมายเหตุเรื่อง signing

- ถ้าไม่มี `my-upload-key.jks` / `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD` → ใช้ **debug-signed** แล้วระบุใน release notes ให้ชัด (เหมือน v1.0)
- ถ้าต้อง release-signed จริง → หยุดก่อน publish แล้วขอ keystore จากเจ้าของ repo
- อย่า commit keystore หรือ `.env` ลง repo (เช็ค `.gitignore`)
