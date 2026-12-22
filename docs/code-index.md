# code-index (يُولَّد تلقائياً — لا تقرأه كاملاً)

> الاستعمال: `Grep "اسم_الرمز" docs/code-index.md` ثم Read بنطاق أسطر من الملف الناتج.

<!-- repomap:auto:start (tools/repomap.py — لا تعدّل يدوياً) -->
## Code index (auto)
> 69 ملفاً · 7163 سطراً. للتفاصيل: Grep باسم الرمز ثم Read بنطاق أسطر، لا تقرأ الملفات الكبيرة كاملة.
> الأكبر: RoundEntry.kt 445 · SessionSetupScreen.kt 419 · ScoreboardScreen.kt 299 · 2.json 269 · GameRepository.kt 268 · 1.json 262 · TrixEngine.kt 247 · TarneebEngineTest.kt 241

### ./
- README.md (34)
- build.gradle.kts (8)
- settings.gradle.kts (17)
### .github/workflows/
- android.yml (105)
- repomap.yml (41)
- unpack-zip.yml (79)
### app/
- build.gradle.kts (110)
### app/schemas/com.devsaged.lamma.data.db.LammaDatabase/
- 1.json (262)
- 2.json (269)
### app/src/androidTest/java/com/devsaged/lamma/
- AndroidSmokeTest.kt (68): AndroidSmokeTest
### app/src/main/
- AndroidManifest.xml (35)
### app/src/main/assets/audio/default_pack/
- pack.json (19)
### app/src/main/java/com/devsaged/lamma/
- LammaApp.kt (24): LammaApp
- MainActivity.kt (57): MainActivity
### app/src/main/java/com/devsaged/lamma/data/db/
- Daos.kt (48): PlayerDao, SessionDao, RoundDao, RuleSetDao
- Entities.kt (67): PlayerEntity, SessionEntity, RoundEntity, RuleSetEntity
- LammaDatabase.kt (32): LammaDatabase
### app/src/main/java/com/devsaged/lamma/data/prefs/
- SettingsStore.kt (47): SettingsStore
### app/src/main/java/com/devsaged/lamma/data/repo/
- BackupRepository.kt (179): BackupRepository
- GameRepository.kt (268): GameRepository
### app/src/main/java/com/devsaged/lamma/domain/model/
- GameModels.kt (42): GameFamily, TrixMode, TarneebSystem, SeatAssignment, SessionStatus, ScoreDelta
### app/src/main/java/com/devsaged/lamma/domain/rules/
- RulePresets.kt (121): RulePresets
### app/src/main/java/com/devsaged/lamma/domain/session/
- RoundJournal.kt (24): RoundJournal
- SessionManager.kt (88): ScoreEvent, SessionManager
### app/src/main/java/com/devsaged/lamma/domain/sound/
- CommentaryEngine.kt (77): CommentaryEngine
### app/src/main/java/com/devsaged/lamma/domain/stats/
- StatsCalculator.kt (120): StatsCalculator
### app/src/main/java/com/devsaged/lamma/domain/tarneeb/
- Auction.kt (66): AuctionAction, AuctionCall, Auction
- TarneebEngine.kt (221): TarneebEngine
- TarneebModels.kt (102): QualifiedTieBreak, Suit, TrumpMode, TarneebRules, TeamBid, TarneebRoundEntry
### app/src/main/java/com/devsaged/lamma/domain/trix/
- TrixEngine.kt (247): TrixEngine
- TrixModels.kt (110): TrixContract, TrixRules, KingResult, DoubledQueen, TrixDealEntry, TrixGameState
### app/src/main/java/com/devsaged/lamma/domain/validation/
- Validation.kt (32): ValidationIssue, ValidationResult, issue
### app/src/main/java/com/devsaged/lamma/sound/
- PackImporter.kt (94): PackImporter
- SoundManager.kt (87): SoundManager
### app/src/main/java/com/devsaged/lamma/ui/home/
- HomeScreen.kt (178): GameEntry, HomeScreen
### app/src/main/java/com/devsaged/lamma/ui/navigation/
- LammaNavHost.kt (72): Routes, LammaNavHost
### app/src/main/java/com/devsaged/lamma/ui/players/
- PlayersScreen.kt (88): PlayersScreen
### app/src/main/java/com/devsaged/lamma/ui/score/
- RoundEntry.kt (445): TrixDealDialog, TarneebRoundDialog, ValidationView
- ScoreViewModel.kt (170): ScoreUiState, ScoreViewModel
- ScoreboardScreen.kt (299): ScoreboardScreen, RowHighlight, PlayerScoreRow, formatScore, roundLabel, winnerText, RoundLogDialog
### app/src/main/java/com/devsaged/lamma/ui/settings/
- SettingsScreen.kt (233): SettingsScreen
### app/src/main/java/com/devsaged/lamma/ui/setup/
- SessionSetupScreen.kt (419): SessionSetupScreen
### app/src/main/java/com/devsaged/lamma/ui/stats/
- StatsScreen.kt (215): StatsScreen
### app/src/main/java/com/devsaged/lamma/ui/theme/
- Theme.kt (63): LammaTheme
### app/src/main/res/drawable/
- ic_game_tarneeb.xml (5)
- ic_game_trix.xml (5)
- ic_launcher_foreground.xml (24)
### app/src/main/res/mipmap-anydpi-v26/
- ic_launcher.xml (7)
- ic_launcher_round.xml (7)
### app/src/main/res/values/
- colors.xml (6)
- strings.xml (207)
- themes.xml (7)
### app/src/main/res/values-en/
- strings.xml (207)
### app/src/main/res/xml/
- file_paths.xml (6)
### app/src/runtimeTest/java/com/devsaged/lamma/
- LaunchRuntimeTest.kt (96): LaunchRuntimeTest
- PersistenceRuntimeTest.kt (153): PersistenceRuntimeTest
### app/src/test/java/com/devsaged/lamma/session/
- RoundJournalTest.kt (32): RoundJournalTest
- SessionManagerTest.kt (55): SessionManagerTest
### app/src/test/java/com/devsaged/lamma/sound/
- CommentaryEngineTest.kt (73): CommentaryEngineTest
- PackImporterTest.kt (49): PackImporterTest
### app/src/test/java/com/devsaged/lamma/stats/
- StatsCalculatorTest.kt (60): StatsCalculatorTest
### app/src/test/java/com/devsaged/lamma/tarneeb/
- AuctionTest.kt (33): AuctionTest
- TarneebEngineTest.kt (241): TarneebEngineTest
### app/src/test/java/com/devsaged/lamma/trix/
- TrixEngineTest.kt (214): TrixEngineTest
### docs/
- commentary-packs.md (18)
- scoring-sources.md (10)
- verification.md (13)
### tools/
- repomap.py (146): files, symbols, build, main
- ui_audit.py (107): kt_files, audit, top, render, main
<!-- repomap:auto:end -->
