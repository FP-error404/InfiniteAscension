# Patch: Milestone 1, Hero Presence (database 4 -> 5)

## Cara menerapkan
1. Commit atau cadangkan proyek dulu.
2. Di root proyek (folder yang berisi `settings.gradle.kts`), jalankan:
   `unzip -o InfiniteAscension-M1-patch.zip -x README-PATCH.md`
   (atau salin manual dengan struktur folder yang sama). Tidak ada file yang dihapus.
3. Periksa dengan `git status` dan `git diff --check`.
4. Build dan tes (JDK 17, Android SDK 36):

       ./gradlew :core:common:test :core:domain:test :core:application:test :core:data:testDebugUnitTest :app:testDebugUnitTest
       ./gradlew :app:assembleDebug

   Atau push ke branch `feature/...` supaya GitHub Actions menjalankannya.

## Status verifikasi
Belum dikompilasi dan tes Kotlin belum dijalankan (tidak ada Android SDK / compiler Kotlin di
lingkungan pengerjaan). Yang sudah dicek: SQL migrasi di SQLite, posisi slot Hero baru,
`git diff --check`, dan review manual diff.

## Penting soal database
Setelah build ini dipasang, database naik ke versi 5. Jangan pasang kembali APK lama di atasnya
(Room tidak punya jalur turun versi).

## File (A = baru, M = diubah)

```
M	.github/workflows/android.yml
M	PATCH-INSTRUCTIONS.md
M	README.md
M	app/src/main/assets/game/manifest.json
M	app/src/main/java/com/infiniteascension/game/MainActivity.kt
M	app/src/main/java/com/infiniteascension/game/expedition/ExpeditionViewModel.kt
M	app/src/main/java/com/infiniteascension/game/expedition/PreparationScreen.kt
M	app/src/main/java/com/infiniteascension/game/interior/InteriorContent.kt
M	app/src/main/java/com/infiniteascension/game/interior/InteriorPanels.kt
M	app/src/main/java/com/infiniteascension/game/ui/HeroManagementViewModel.kt
M	app/src/main/java/com/infiniteascension/game/ui/HeroScreens.kt
M	app/src/main/java/com/infiniteascension/game/world/WorldHeroes.kt
M	app/src/test/java/com/infiniteascension/game/interior/InteriorContentTest.kt
M	app/src/test/java/com/infiniteascension/game/world/WorldHeroPlacementTest.kt
M	core/application/src/main/kotlin/com/infiniteascension/core/application/usecase/LeaveExpeditionUseCases.kt
A	core/application/src/main/kotlin/com/infiniteascension/core/application/usecase/MoveHeroUseCase.kt
M	core/application/src/main/kotlin/com/infiniteascension/core/application/usecase/PlayRoundUseCase.kt
M	core/application/src/test/kotlin/com/infiniteascension/core/application/usecase/ExpeditionFlowTest.kt
M	core/data/src/main/kotlin/com/infiniteascension/core/data/local/GameDatabase.kt
M	core/data/src/main/kotlin/com/infiniteascension/core/data/local/Migrations.kt
M	core/data/src/main/kotlin/com/infiniteascension/core/data/local/entity/HeroEntity.kt
M	core/data/src/main/kotlin/com/infiniteascension/core/data/repository/RoomHeroRepository.kt
A	core/data/src/test/kotlin/com/infiniteascension/core/data/HeroLocationPersistenceTest.kt
M	core/data/src/test/kotlin/com/infiniteascension/core/data/MigrationTest.kt
M	core/data/src/test/kotlin/com/infiniteascension/core/data/ProgressionPersistenceTest.kt
M	core/domain/src/main/kotlin/com/infiniteascension/core/domain/hero/Hero.kt
A	core/domain/src/main/kotlin/com/infiniteascension/core/domain/hero/HeroLocation.kt
A	core/domain/src/test/kotlin/com/infiniteascension/core/domain/hero/HeroLocationTest.kt
A	docs/HERO_PRESENCE_V0_8.md
```
