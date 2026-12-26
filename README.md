# MetaForge

![MetaForge logo](composeApp/src/commonMain/composeResources/drawable/metaforge_logo.png)

## Team
- Anselmus Herpin Hasugian, [@forkaton](https://github.com/forkaton): Android lead, Draft Arena & recommendation engine
- Adi Septriansyah, [@Protoflicker](https://github.com/Protoflicker): KMP/iOS lead, data layer, CI & release

## Description
**MetaForge** adalah draft advisor *multiplatform* (Android, iOS, Windows) untuk *Mobile Legends: Bang Bang*. Aplikasi ini menyarankan **ban & pick** dari data tier, counter, synergy, dan lane, jadi pemain tidak perlu menghafal 134 hero untuk draft 30 detik.

## Features
- **New draft:** satu halaman sebelum draft mulai, dengan urutan yang sama seperti di game: rank, main *Solo / Duo / Trio / Squad*, tim *Blue* (pick pertama) atau *Red*, pick ke berapa, dan lane. Rank, party, dan lane diingat dari draft sebelumnya. Semuanya bisa diganti di tengah draft lewat tombol di kanan bawah.
- **Draft Simulator:** susunannya sama dengan layar draft di game. Tim sendiri di kiri, lawan di kanan, ban di atas, tab lane dan potret hero di tengah, satu tombol besar di bawah. Urutan pick 1-2-2-2-2-1, jumlah ban mengikuti rank (Epic=3, Legend=4, Mythic=5).
- **Tap lalu Confirm:** tap hero untuk melihatnya di kartu yang menyala, lalu tekan *Ban* atau *Confirm*. Tap kedua di hero yang sama juga mengonfirmasi. Kartu bisa diisi di luar urutan, diganti, atau dikosongkan. Tiap langkah bisa di-undo dan draft tersimpan kalau aplikasi ditutup di tengah game.
- **Saran:** tab *Best* mengurutkan hero untuk kartu yang menyala, tiga teratas diberi bintang. Di sebelah tombol ada satu alasan singkat, misalnya "Strong against Ling" atau "Your team has no tank yet". Dihitung dari tier, counter (+20), lawan yang berbahaya (-15), synergy (+10), dan role yang belum ada di tim (+15).
- **Pencarian:** satu dua huruf cukup, dan salah ketik tetap ketemu ("farsa" menemukan Pharsa). Di Windows tinggal mengetik.
- **Hero Encyclopedia & Tier List:** 134 hero dengan filter lane, pilihan rank (Epic sampai Mythical Glory) dan periode (3/7/30 hari). Halaman detail menampilkan grafik 30 hari, statistik di tiap rank, dan matchup yang terukur.
- **Tur singkat** saat pertama kali membuka Home, New draft, dan Draft. Bisa dilewati, dan dibuka lagi dari Settings.
- **Offline:** data terakhir disimpan di perangkat. Saat pertama kali dibuka tanpa internet, aplikasi memakai snapshot statistik asli yang ikut di dalam aplikasi.
- **Dark/Light Mode** dan versi aplikasi di Settings.

## Tech Stack
Kotlin Multiplatform (Android + iOS + Windows) · Compose Multiplatform · Ktor · SQLDelight · DataStore · Koin · Coil 3 · GitHub Actions

## Architecture
```mermaid
flowchart TD
    UI["UI Layer (Compose)"] --> VM["ViewModel + State"]
    VM --> REPO["Repository"]
    REPO --> LOCAL["Local (SQLDelight + DataStore)"]
    REPO --> REMOTE["Remote (Ktor)"]
```
Detail lengkap di [§6 Arsitektur Proyek](#6-arsitektur-proyek).

## Getting Started
1. Clone repo: `git clone https://github.com/Protoflicker/MetaForge.git`
2. Buka di Android Studio Hedgehog (atau lebih baru), JDK 17, SDK API 35.
3. Run di device/emulator: `./gradlew :composeApp:installDebug`
4. Run di Windows: `./gradlew :composeApp:run`

Build release APK: lihat [§8 Build Release APK](#build-release-apk).

## Download
- [GitHub Releases](https://github.com/Protoflicker/MetaForge/releases/latest): `MetaForge1.4.1.apk` untuk Android, `MetaForge-Setup-1.4.1.exe` untuk Windows 10 dan 11 (64-bit).
- Versi 1.4.1 bisa dipasang langsung di atas 1.1.0 sampai 1.4.0, draft yang tersimpan tetap ada. Kalau versi 1.0.0 masih terpasang, uninstall dulu karena signing key-nya berbeda.
- Installer Windows tidak butuh hak admin. Installer-nya belum ditandatangani, jadi Windows bisa menampilkan peringatan SmartScreen.

## Screenshots
| Home | New draft |
|------|-----------|
| ![Home](docs/screenshots/home.jpg) | ![New draft](docs/screenshots/setup.jpg) |

| Draft | Tier list |
|-------|-----------|
| ![Draft](docs/screenshots/draft.jpg) | ![Tier list](docs/screenshots/tiers.jpg) |

| Hero |
|------|
| ![Hero](docs/screenshots/hero.jpg) |

Video demo per sprint ada di §9–12.

---

## 1. Deskripsi Proyek
**MetaForge** adalah aplikasi *multiplatform* (Android, iOS & Windows) yang membantu pemain Mobile Legends: Bang Bang (MLBB) dalam fase *draft pick*. MetaForge memakai skor berbasis aturan (*rule-based*) dari data meta untuk menghitung prioritas *pick*, poin sinergi, dan *counter* lawan.

## 2. Tim Pengembang
| Nama | NIM | GitHub |
|------|-----|--------|
| Anselmus Herpin Hasugian | 123140020 | @forkaton |
| Adi Septriansyah | 123140021 | @Protoflicker |

## 3. Tech Stack
| Kategori | Library/Tool |
|----------|-------------|
| Framework | Kotlin Multiplatform (KMP) + Compose Multiplatform |
| Architecture | Clean Architecture + MVVM |
| Networking | Ktor Client (OkHttp/Darwin) + Kotlinx Serialization |
| Local Storage | SQLDelight (hero DB) + DataStore (preferences & JSON cache) |
| DI | Koin |
| State | StateFlow + Sealed UI State classes |
| Image Loading | Coil 3 (with Ktor network fetcher) |
| CI/CD | GitHub Actions |

## 4. API & Endpoints

### 4.1 Rone Arena API
> **Source:** https://arena.rone.dev/ (dulu `mlbb.rone.dev`, domain itu sudah mati)  
> **Auth:** None (public API)  
> **Host kedua:** `https://arena.fastapicloud.dev/api`, dipakai kalau host pertama tidak menjawab

| Method | Endpoint | Description |
|--------|----------|-------------|
| `GET` | `/api/heroes/rank?size=150&days={3,7,30}&rank={epic,legend,mythic,honor,glory}` | Win / pick / ban rate semua hero dan lawan terbaiknya. Dasar tier list dan rekomendasi, disimpan per rank dan periode di DataStore |
| `GET` | `/api/heroes/positions?size=150` | Nama, lane, class, dan potret semua hero, disimpan di database SQLDelight |
| `GET` | `/api/heroes/{id}` | Gambar besar dan cerita satu hero |
| `GET` | `/api/heroes/{id}/counters` dan `/compatibility` | Matchup dan rekan tim yang terukur, dalam poin win rate |
| `GET` | `/api/heroes/{id}/trends?past-days=30` | Rate harian untuk grafik 30 hari |

Ketentuan layanan: cantumkan kredit di aplikasi (ada di Home, halaman hero, dan Settings) dan maksimal 50 request per 10 detik. Aplikasi menjalankan paling banyak dua request bersamaan dan tidak mencoba ulang setelah jawaban 429.

**Response shape `/heroes/positions` (simplified):**
```json
{
  "data": {
    "records": [{
      "data": {
        "hero_id": 1,
        "hero": { "data": { "name": "Miya", "smallmap": "<image_url>", "roadsort": [{"data": {"road_sort_title": "Gold Lane"}}] } }
      }
    }]
  }
}
```

### 4.2 Hero Meta JSON (GitHub)
> **Source:** https://github.com/p3hndrx/MLBB-API (MIT)  
> **Auth:** None (public repository)

| Method | Endpoint | Description |
|--------|----------|-------------|
| `GET` | `https://raw.githubusercontent.com/p3hndrx/MLBB-API/main/v1/hero-meta-final.json` | Class, speciality, counters, and synergies. Fetched at most once a day; only the parts the app reads (60 KB of 1 MB) are cached in DataStore |

**Response shape (simplified):**
```json
{
  "data": [{
    "hero_name": "Fanny",
    "mlid": "17",
    "portrait": "<portrait_url>",
    "laning": ["Jungle"],
    "class": "Assassin",
    "speciality": ["Mobility", "Damage"],
    "counters": [{ "heroid": 12, "heroname": "Chou" }],
    "synergies": [{ "heroid": 3, "heroname": "Tigreal" }]
  }]
}
```

---

## 5. Fitur Utama

### Versi 1.4.1 (setelah UAS)
* **Teks yang lebih pendek** di tur, tier list, halaman hero, dan Settings. Fiturnya sama dengan versi 1.4.0.

### Versi 1.4.0 (setelah UAS)
* **Halaman setup kembali, dengan satu halaman saja:** di versi 1.3.0 rank, tim, pick sendiri, dan lane tersebar di layar draft dan mudah terlewat, sedangkan pilihan party tidak ada. Sekarang semuanya ada di halaman *New draft*. Tombol mulai menyebut apa yang masih kurang, misalnya "Choose your pick first".
* **Party dipakai untuk saran:** kartu sendiri diberi tanda *You*, kartu teman *Duo* atau *Trio*. Lane yang dipilih dibagi ke kartu-kartu itu dan tidak disarankan ke rekan tim lain. Squad mendapat saran untuk kelima kartu.
* **Warna mengikuti tim:** kalau bermain sebagai *Red*, tim sendiri yang merah, seperti di game.
* **Tur singkat** di Home, New draft, dan Draft, 10 langkah pendek, bisa dilewati.
* **Layar besar:** di jendela yang lebih besar dari 1280 x 720 seluruh aplikasi ikut membesar.
* Draft yang disimpan versi 1.1.0 sampai 1.3.0 tetap bisa dilanjutkan.

### Versi 1.3.0 (setelah UAS)
* **Layar draft seperti di game:** lima kartu biru di kiri, lima kartu merah di kanan, ban kedua tim di atas, nama fase di tengah, tab lane dan tujuh potret per baris, tombol merah *Ban* dan tombol emas *Confirm*. Selama draft terbuka, layar HP berputar ke landscape.
* **Tap, lihat, konfirmasi:** hero muncul dulu di kartu yang menyala beserta alasannya, baru masuk setelah dikonfirmasi.
* **Ban per tim dalam dua ronde,** sesuai rank. Kedua tim bisa mem-ban hero yang sama, seperti di game.
* **Tanpa layar setup:** rank di kanan bawah, *1st / 2nd* di sebelah baris ban, kartu sendiri lewat *You?*, dan lane lewat tanda di kartu itu.
* **Versi Windows** dengan installer sendiri. Ketik untuk mencari, panah untuk memilih, Enter untuk konfirmasi, Ctrl+Z untuk undo, Esc untuk kembali, F11 untuk layar penuh. Datanya ada di `%LOCALAPPDATA%\MetaForge`.
* **Home** dengan satu tombol *Draft*. Pilihan party (duo, trio, squad) dihapus karena setiap kartu sekarang punya rekomendasinya sendiri.
* Kode iOS ikut disesuaikan, tetapi belum di-build karena butuh Mac.

### Versi 1.2.0 (setelah UAS)
* **Draft tanpa formulir:** *Start a draft* di Home langsung membuka papan draft dengan tiga saran pertama. Di versi 1.1.0 perlu empat tap, sekarang satu. Rank, party, lane, dan urutan pick diingat dari draft sebelumnya dan bisa diganti kapan saja lewat *Setup* tanpa menghapus isi draft.
* **Selalu jelas harus apa:** satu kalimat di atas layar menyebut giliran siapa dan apa yang harus di-tap. Slot yang akan terisi menyala.
* **Satu tap per hero:** tap potret hero untuk mengisi slot. Tap slot mana pun untuk mengisinya di luar urutan, menggantinya, atau mengosongkannya. *Undo* selalu di kiri bawah dan masih bisa dipakai setelah aplikasi ditutup.
* **Ban dalam satu daftar:** tidak perlu mencatat tim mana yang mem-ban. *To picks* pindah ke fase pick walau ban belum penuh, dan *Skip* melewati slot yang tidak diketahui.
* **Tiga saran dengan alasan singkat,** kelemahannya juga ditulis. Di giliran lawan, hero yang paling sering dipilih di rank itu muncul lebih dulu.
* **Pencarian yang memaafkan salah ketik:** "farsa" menemukan Pharsa, "yss" menemukan Yi Sun-shin. Pencarian yang sama dipakai di daftar hero.
* **Hasil draft:** draft siapa yang lebih baik, alasannya dalam dua atau tiga kalimat, dan hero lawan yang perlu diwaspadai. *New draft* mulai lagi dengan setelan yang sama.
* **Navigasi di bawah layar:** Home, Draft, Heroes, dan Settings, lengkap dengan namanya.
* **Ikon baru:** helm yang baru keluar dari tempaan, dengan potongan miring yang masih panas sebagai celah mata. Bentuknya vector, dan ada versi satu warna untuk *themed icons* Android 13. File SVG ada di `docs/icon/`.

### Versi 1.1.0 (setelah UAS)
* **Statistik asli lagi:** domain `mlbb.rone.dev` sudah mati, jadi versi 1.0.0 tidak mendapat statistik baru lagi. Versi ini memakai alamat baru dari layanan yang sama (lihat §4.1) dan tidak pernah mengarang angka: yang tidak diketahui ditampilkan sebagai "–".
* **Desain baru, "tempered steel":** warna tier adalah warna baja saat ditempa, dari kuning jerami (SS) sampai abu-abu (D). Potret hero dipotong miring mengikuti sudut logo. Font: Grenze Gotisch dan Saira.
* **Draft di satu layar:** daftar *Suggested* dan *All heroes* ada di bawah papan draft, lengkap dengan filter lane dan pencarian nama. Ada undo, lompat ke fase pick walau ban belum penuh, dan ringkasan matchup setelah draft selesai. Draft disimpan tiap langkah.
* **Tier list:** pilih rank dan periode, urutkan menurut win / ban / pick rate.
* **Halaman hero:** gambar besar, peringkat, grafik 30 hari, statistik di tiap rank, serta *Beats / Loses to / Works with* dengan selisih win rate yang terukur.
* **Home:** hero terkuat tiap lane di peta Land of Dawn dan tombol untuk melanjutkan draft yang belum selesai.
* **Landscape, tablet, dan huruf besar** punya tata letak sendiri. Tombol Back menutup panel atau pencarian dulu, baru layarnya.
* **Lebih ringan:** potret 25 KB per hero (sebelumnya 280 KB), APK 4 MB (sebelumnya 21 MB).

### Sprint 5: Final Preparation
* **Click-to-apply recommendations:** Kartu di panel **BAN SUGGESTIONS** dan **PICK • [LANE]** sekarang bisa di-tap. Hero terisi ke slot yang sesuai (mapping pick-position ↔ preferred-lane untuk Solo/Duo/Trio, named slot untuk Squad). Tidak perlu lagi navigasi ke hero picker untuk eksekusi rekomendasi.
* **Squad recommendation auto-refresh:** Group "Slot N" yang slotnya sudah terisi langsung hilang dari panel, dan group sisa di-rebuild dengan `coveredLanes` terbaru. Sebelumnya rekomendasi slot yang sudah terisi tetap nempel (bug pre-Sprint 5).
* **Versi build ditampilkan di Settings → ABOUT** (`AppInfo` expect/actual: Android `BuildConfig.VERSION_NAME`, iOS `CFBundleShortVersionString`).
* **Release signing setup:** `signingConfigs.release` membaca keystore via `local.properties` / env vars (`METAFORGE_STORE_FILE`, `METAFORGE_STORE_PASSWORD`, `METAFORGE_KEY_ALIAS`, `METAFORGE_KEY_PASSWORD`); fallback ke debug signing jika tidak dikonfigurasi sehingga CI tetap hijau. Lihat [§8 Build Release APK](#build-release-apk).
* **CI hijau lagi:** `compileDebugUnitTestKotlinAndroid` / `compileReleaseUnitTestKotlinAndroid` sempat gagal karena signature `HeroMetaService(jsonLoader, rankDataLoader)` belum disinkron di test helper. Sudah diperbaiki, dengan tier-driven fixtures deterministik.
* **DEMO_SCRIPT.md:** Script demo 10–12 menit (intro → live demo per fitur → technical highlights → backup plan + pre-flight checklist).

### Sprint 4: Polish & Testing
* **Target Tier  Ban Count Dinamis:** Epic (3 ban/tim), Legend (4 ban/tim), Mythic (5 ban/tim). UI ban-row otomatis menyesuaikan jumlah slot yang aktif.
* **Party Size Multi-Select:** Solo / Duo / Trio / Squad. User pilih `N` *Slot* + `N` *Preferred Lane* lewat **radio button** (kapasitas dibatasi sesuai party size). Squad menyembunyikan pilihan slot/lane rekomendasi otomatis semua 5 slot ally.
* **Smart Suggestion v2:**
  - *Solo/Duo/Trio:* satu grup rekomendasi per lane preferensi. Begitu ally mengisi lane itu, grup-nya **hilang** dari panel (drop covered lane).
  - *Squad:* meta-first per active ally slot, **exclude lane** yang sudah ditutup ally maupun lane yang baru saja di-claim slot lain.
  - *Ban suggestion:* lane-agnostic (selalu top-tier meta  bans adalah keputusan tim, bukan per role).
* **Mid-draft Reconfiguration:** Pick order & preferred lane bisa diganti di tengah draft (chip `Lane: …` / `Pick: …` di config row) via `MultiSelectDialog`.
* **UI Polish:**
  - `AnimatedVisibility` (fade + expand/shrink) untuk panel suggestion.
  - `Crossfade` antar phase Loading / Error / Ready di Draft Arena.
  - `animateColorAsState` pada phase banner & active-slot border.
  - Material 3 spacing scale (`DraftDimens.Screen/Section/Slot/Inner`).
  - Retry-able error state dengan tombol `Retry` dan ikon ErrorOutline.
* **Unit Tests (25 tes JVM, 0 failures):**
  - State: Loading, Ready (meta-ranked bans), Error.
  - Snake-pick wave (1-2-2-2-2-1) untuk first-pick & second-pick user.
  - Counter & synergy scoring.
  - Lane update mid-draft.
  - Epic-tier 3-ban completion.
  - Squad meta-first + lane exclusion per active slot.
  - Duo drop-group ketika lane sudah ter-cover ally.
* **UI / Instrumented Tests (`DraftSetupScreenTest`, `DraftSetupTierTest`, `DraftSetupPartySizeTest`  8 tes Compose UI):**
  - Semua tier chips (Epic/Legend/Mythic) dan party size chips terlihat pada load pertama.
  - Label ban count berubah sesuai tier (`3/4/5 BANS / TEAM`).
  - START dinonaktifkan sampai user memilih N slot + N lane sesuai party size.
  - Squad menyembunyikan section 4 & 5 (pick order & preferred lane).
  - Duo memerlukan tepat 2 slot + 2 lane sebelum START aktif.
  - Blue (1st) / Red (2nd) selalu tampil di semua party size.

> **Coverage report:**
>
> ![Coverage Sprint 4](coverage.jpg)
>
> *Generate ulang lokal: `./gradlew :composeApp:jacocoTestReport`  `composeApp/build/reports/jacoco/jacocoTestReport/html/index.html`*

### Sprint 3: Advanced Features
* **Remote Hero Meta Fetch:** Data hero di-fetch dari GitHub Raw API (`hero-meta-final.json`) setiap kali aplikasi dibuka. Data di-cache di DataStore sehingga tetap tersedia saat offline.
* **Dual API Integration:** Hero list (posisi & lane) dari `mlbb.rone.dev` (sekarang `arena.rone.dev`), data tier/counter/sinergi dari GitHub MLBB-API.
* **Offline Support (Network-First + Cache Fallback):** Banner offline muncul otomatis saat koneksi terputus dan dapat di-dismiss. Hero meta tetap tersedia dari cache DataStore.
* **Hero Tier List & Encyclopedia:** 100+ hero dikelompokkan ke Tier SS/S/A/B/C/D berdasarkan data meta. Halaman detail menampilkan statistik win rate/pick rate/ban rate per rank + tab Matchups (counters, weak against, synergies).
* **Dual Suggestions:** Ban suggestions (muncul saat fase ban, berdasarkan tier + ban rate + lane pilihan) dan Pick suggestions (muncul saat giliran pick user, berdasarkan counter/synergy/lane).
* **Settings Screen:** Toggle dark/light mode.

### Sprint 2: Core Features
* **Draft Simulator:** Simulasi fase pick & ban 5v5 dengan sistem CRUD (Create/Update/Delete) hero pada tiap slot.
* **Hero Encyclopedia:** Katalog hero dengan filter per lane.
* **Smart Scoring:** Saat giliran pick tiba, sistem menganalisis draf dan memberikan saran hero beserta warning counter.
* **Navigation:** Navigasi multi-screen dengan argument passing.

### Sprint 1: Planning & Setup
* Inisialisasi repositori KMP, setup CI/CD GitHub Actions, Koin DI, package name configuration.

---

## 6. Arsitektur Proyek

### 6.1 Layered overview

```mermaid
flowchart TD
    UI["UI Layer<br/>(Compose Multiplatform Screens)"]
    VM["ViewModel + Sealed UiState<br/>(StateFlow / Turbine-tested)"]
    REPO["Repository<br/>(DraftRepository, HeroStatsRepository,<br/>HeroMetaService)"]
    LOCAL["Local<br/>SQLDelight DB + DataStore cache<br/>+ snapshot di dalam aplikasi"]
    REMOTE["Remote<br/>Ktor → arena.rone.dev + GitHub raw JSON"]

    UI --> VM
    VM --> REPO
    REPO --> LOCAL
    REPO --> REMOTE
    LOCAL -. offline-first fallback .-> REPO
```

UI hanya bicara dengan ViewModel; ViewModel hanya bicara dengan Repository.
Repository menyembunyikan asal data: yang tersimpan langsung ditampilkan, data baru
menyusul lewat `HeroSync` (paling cepat tiap 15 menit), dan `HeroMetaService.version`
memberi tahu layar untuk membaca ulang. Tanpa cache dan tanpa internet, data diambil
dari `composeResources/files/heroes.json`. DI di-wire lewat Koin di `commonMain`, dengan modul Android & iOS spesifik
untuk SQLDelight driver, DataStore, dan ConnectivityObserver.

### 6.2 Source layout
```
composeApp/src/
├── commonMain/
│   ├── data/
│   │   ├── local/          # SQLDelight DB, HeroMetaService, HeroSnapshot, DataStore prefs
│   │   ├── remote/         # HeroMetaFetcher (GitHub), MLBBApiService
│   │   └── repository/     # DraftRepositoryImpl, HeroStatsRepositoryImpl, HeroSync
│   ├── domain/
│   │   ├── model/          # Hero, DraftState, DraftPlan, DraftPlace, HeroMetaEntry, HeroTier, HeroLane
│   │   ├── repository/     # DraftRepository, HeroStatsRepository interfaces
│   │   └── usecase/        # DraftAdvisor (saran dan hasil draft), NoteUseCases
│   └── presentation/
│       ├── components/     # Blade (skala tier), HeroCard, LaneChips, SearchField, RateCurve, Tour, tombol, judul
│       ├── screens/        # Home, DraftSetup, DraftArena, HeroList, HeroInfo, Settings
│       ├── navigation/     # AppNavHost (dengan Routes), NavigationBar
│       └── theme/          # MetaForgeTheme
├── androidMain/
│   ├── core/di/            # AndroidModule (DataStore, DB driver, ConnectivityObserver)
│   └── core/connectivity/  # AndroidConnectivityObserver
├── desktopMain/             # Windows: jendela, keyboard, ikon, DesktopModule
└── iosMain/
    └── core/di/            # IosModule (DB driver, stub DataStore, stub Connectivity)
```

---

## 7. Sprint Progress
| Sprint | Status | Deliverable |
|--------|--------|-------------|
| W11  Sprint 1: Planning & Setup | ✅ Done | Repo, CI/CD, DI, navigation scaffold |
| W12  Sprint 2: Core Features | ✅ Done | Draft sim, hero list, CRUD, local data |
| W13  Sprint 3: Advanced Features | ✅ Done | API, offline cache, tier list, dark mode, dual suggestions |
| W14  Sprint 4: Polish & Testing | ✅ Done | Tierban count, party multi-select, squad meta-first, lane-agnostic bans, live data label, 25 unit tests + 8 UI tests, 77% coverage |
| W15  Sprint 5: Final Preparation | ✅ Done | Click-to-apply recommendations, Squad recommendation auto-refresh, release-signing template, version display in Settings, DEMO_SCRIPT.md, Mermaid architecture diagram, CI re-greened |
| W16  UAS: Final Demo Day | ✅ Done | Presentation |
| Setelah UAS: v1.1.0 | ✅ Done | Alamat baru API statistik, desain baru semua layar, draft tersimpan + undo, halaman hero dengan grafik, 127 unit tests |
| Setelah UAS: v1.2.0 | ✅ Done | Draft tanpa formulir, satu tap sampai saran pertama, pencarian yang memaafkan salah ketik, hasil draft dalam kalimat biasa, navigasi bawah, ikon baru, 148 unit tests + 11 UI tests |
| Setelah UAS: v1.3.0 | ✅ Done | Layar draft dengan susunan seperti di game, tap lalu konfirmasi, versi Windows dengan installer, 143 unit tests + 16 UI tests |
| Setelah UAS: v1.4.0 | ✅ Done | Halaman New draft (rank, party, tim, pick, lane), warna mengikuti tim, tur singkat, tampilan membesar di layar besar, 151 unit tests + 20 UI tests |
| Setelah UAS: v1.4.1 | ✅ Done | Teks aplikasi yang lebih pendek, 151 unit tests + 20 UI tests |

---

## 8. Setup & Build

### Prerequisites
* Android Studio Hedgehog or later
* JDK 17
* Android SDK API 35

### Run
```bash
./gradlew :composeApp:installDebug   # Android
./gradlew :composeApp:run            # Windows
```

### Unit Tests (JVM  no device needed)
```bash
./gradlew :composeApp:testDebugUnitTest
# Expected: 151 tests, 0 failures
./gradlew :composeApp:desktopTest
# The same tests and 9 more for the keyboard on Windows and the tour: 160 tests, 0 failures
```
*Tests cover: bans in two rounds, pick order, whole drafts in every rank with undo, preview and confirm, suggestions and the result, hero search with typing mistakes, drafts saved by 1.1.0 to 1.3.0, the page before the draft, home, tier list, hero page, API host fallback, merged hero list, stored figures, sync throttle, formatters.*

### UI Tests / Instrumented Tests (requires connected Android device or emulator)
```bash
./gradlew :composeApp:connectedDebugAndroidTest
```
*11 tests cover: the first look, preview and confirm, the second tap, undo, skipping bans, the reason for a pick, the setup page with party, pick and lane, changing it during the draft, changing and clearing a place, picks out of order, search with a typing mistake, the result and the next draft.*

### Coverage Report
```bash
./gradlew :composeApp:jacocoTestReport
# Open: composeApp/build/reports/jacoco/jacocoTestReport/html/index.html
# Result: 84% instruction, 73% branch (business logic scope)
```

### Build Release APK
Isi keystore di `local.properties` (tidak ikut ke git), lalu build:
```properties
METAFORGE_STORE_FILE=/path/to/metaforge.jks
METAFORGE_STORE_PASSWORD=...
METAFORGE_KEY_ALIAS=metaforge
METAFORGE_KEY_PASSWORD=...
```
```bash
./gradlew :composeApp:assembleRelease
# Output: composeApp/build/outputs/apk/release/composeApp-release.apk
```
Tanpa keystore, release build ditandatangani dengan debug key. APK dengan key yang berbeda tidak bisa dipasang sebagai update, jadi simpan keystore yang sama untuk rilis berikutnya.

### Build Windows Installer
Butuh [Inno Setup 6](https://jrsoftware.org/isdl.php), dan JDK yang membawa `jpackage`.
```bash
./gradlew :composeApp:setup
# Output: composeApp/build/installer/MetaForge-Setup-1.4.1.exe
```

---

## 9. Video Demo Sprint 2

https://github.com/user-attachments/assets/9f3c1265-c264-40a0-b0ac-dc754f712ab0

## 10. Video Demo Sprint 3

https://github.com/user-attachments/assets/bdf4f982-e067-4f27-87bb-1fedf4255839

## 11. Video Demo Sprint 4

https://github.com/user-attachments/assets/b6b57d58-611c-4bd5-b2cd-db5b958d253a

## 12. Video Demo Final

https://youtu.be/QGxr8H4F5jo

## 13. Kredit & Lisensi
* Statistik: data from [Rone Arena API](https://arena.rone.dev). Game data © Moonton.
* Counter, synergy, dan speciality: [p3hndrx/MLBB-API](https://github.com/p3hndrx/MLBB-API), MIT License.
* Font: [Grenze Gotisch](https://github.com/Omnibus-Type/Grenze-Gotisch) dan [Saira](https://github.com/Omnibus-Type/Saira), SIL Open Font License 1.1. Teks lisensinya ada di aplikasi, di Settings.
* MetaForge adalah proyek penggemar dan tidak terhubung dengan Moonton.
