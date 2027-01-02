# Patch M3: Hero Life Simulation (database 6 -> 7)

Diterapkan di atas source M2 yang sudah hijau di GitHub Actions.

## Cara menerapkan
1. Buat branch baru, misalnya `feature/hero-life-m3`.
2. Di root proyek:
   `unzip -o InfiniteAscension-M3-patch.zip -x README-PATCH.md`
   Tidak ada file yang dihapus.
3. Jalankan:

       ./gradlew :core:common:test :core:domain:test :core:application:test :core:data:testDebugUnitTest :app:testDebugUnitTest
       ./gradlew :app:assembleDebug

## Perhatian
- Database naik ke versi 7 (dua tabel baru, tabel lama tidak disentuh). Jangan pasang lagi APK lama
  di atasnya.
- CI sekarang memeriksa `core/data/schemas/.../7.json`.
- `ExpeditionFlowTest`, `ProgressionPersistenceTest`, `MigrationTest`, `GameDatabaseTest` ikut
  ditimpa (konstruktor dan versi database baru).

## Status verifikasi
Gradle Android tidak bisa dijalankan di lingkungan pembuatan patch (Google Maven dan Maven Central
diblokir). **APK belum dibangun.**

| Yang diperiksa | Hasil |
| --- | --- |
| Test `core:common`, `core:domain`, `core:application` (kotlinc 2.2.21, coroutines 1.8.0; project 1.10.2) | 164 lulus |
| Test JVM modul `app` (view Android diganti stub) | 77 lulus |
| Type-check `core:data` main + test, dan file app yang diubah, terhadap stub Android/Compose/Room | tanpa error |
| Aturan `@Composable` (checker plugin Compose, runtime stub; backend plugin tidak bisa jalan) | tanpa error |
| SQL migrasi 1 -> 7 di SQLite asli; data dan tabel v6 tidak berubah | lulus |
| 33 `@Query` DAO terhadap skema v7 | valid |
| Test Robolectric `core:data` (termasuk `LifeSimulationPersistenceTest`) | **belum dijalankan** |
| KSP/Room, compiler Compose, lint, uji di perangkat | **belum dijalankan** |

Stub bukan API asli, jadi CI tetap menjadi penentu.

## File (A = baru, M = diubah)

```
M	.github/workflows/android.yml
M	PATCH-INSTRUCTIONS.md
M	README.md
M	app/src/main/java/com/infiniteascension/game/InfiniteAscensionApplication.kt
M	app/src/main/java/com/infiniteascension/game/MainActivity.kt
M	app/src/main/java/com/infiniteascension/game/expedition/ExpeditionViewModel.kt
M	app/src/main/java/com/infiniteascension/game/expedition/PreparationScreen.kt
M	app/src/main/java/com/infiniteascension/game/interior/InteriorPanels.kt
M	app/src/main/java/com/infiniteascension/game/interior/RoomInteriorScreen.kt
M	app/src/main/java/com/infiniteascension/game/life/HeroLifeViewModel.kt
M	app/src/main/java/com/infiniteascension/game/ui/HeroManagementViewModel.kt
M	app/src/main/java/com/infiniteascension/game/ui/HeroScreens.kt
A	core/application/src/main/kotlin/com/infiniteascension/core/application/life/AmbientEngine.kt
A	core/application/src/main/kotlin/com/infiniteascension/core/application/life/ConditionCoordinator.kt
A	core/application/src/main/kotlin/com/infiniteascension/core/application/repository/RelationshipRepository.kt
A	core/application/src/main/kotlin/com/infiniteascension/core/application/repository/TrainingRepository.kt
A	core/application/src/main/kotlin/com/infiniteascension/core/application/usecase/ForcedRest.kt
A	core/application/src/main/kotlin/com/infiniteascension/core/application/usecase/GrantStarterTraitsUseCase.kt
M	core/application/src/main/kotlin/com/infiniteascension/core/application/usecase/LeaveExpeditionUseCases.kt
M	core/application/src/main/kotlin/com/infiniteascension/core/application/usecase/MoveHeroUseCase.kt
M	core/application/src/main/kotlin/com/infiniteascension/core/application/usecase/PlayRoundUseCase.kt
A	core/application/src/main/kotlin/com/infiniteascension/core/application/usecase/RecordRelationshipUseCase.kt
M	core/application/src/main/kotlin/com/infiniteascension/core/application/usecase/RecoverHeroesUseCase.kt
M	core/application/src/main/kotlin/com/infiniteascension/core/application/usecase/SeedDevelopmentHeroUseCase.kt
M	core/application/src/main/kotlin/com/infiniteascension/core/application/usecase/StartExpeditionUseCase.kt
A	core/application/src/main/kotlin/com/infiniteascension/core/application/usecase/TrainingUseCase.kt
A	core/application/src/test/kotlin/com/infiniteascension/core/application/life/AmbientEngineTest.kt
A	core/application/src/test/kotlin/com/infiniteascension/core/application/life/ConditionCoordinatorTest.kt
M	core/application/src/test/kotlin/com/infiniteascension/core/application/usecase/ExpeditionFlowTest.kt
A	core/application/src/test/kotlin/com/infiniteascension/core/application/usecase/Fakes.kt
A	core/application/src/test/kotlin/com/infiniteascension/core/application/usecase/RecoveryTest.kt
A	core/application/src/test/kotlin/com/infiniteascension/core/application/usecase/RelationshipUseCaseTest.kt
A	core/application/src/test/kotlin/com/infiniteascension/core/application/usecase/TrainingUseCaseTest.kt
M	core/data/src/main/kotlin/com/infiniteascension/core/data/local/GameDatabase.kt
M	core/data/src/main/kotlin/com/infiniteascension/core/data/local/Migrations.kt
A	core/data/src/main/kotlin/com/infiniteascension/core/data/local/dao/RelationshipDao.kt
A	core/data/src/main/kotlin/com/infiniteascension/core/data/local/dao/TrainingDao.kt
A	core/data/src/main/kotlin/com/infiniteascension/core/data/local/entity/LifeEntities.kt
A	core/data/src/main/kotlin/com/infiniteascension/core/data/repository/RoomRelationshipRepository.kt
A	core/data/src/main/kotlin/com/infiniteascension/core/data/repository/RoomTrainingRepository.kt
M	core/data/src/test/kotlin/com/infiniteascension/core/data/GameDatabaseTest.kt
A	core/data/src/test/kotlin/com/infiniteascension/core/data/LifeSimulationPersistenceTest.kt
M	core/data/src/test/kotlin/com/infiniteascension/core/data/MigrationTest.kt
M	core/data/src/test/kotlin/com/infiniteascension/core/data/ProgressionPersistenceTest.kt
A	core/domain/src/main/kotlin/com/infiniteascension/core/domain/condition/Condition.kt
M	core/domain/src/main/kotlin/com/infiniteascension/core/domain/life/AmbientModel.kt
M	core/domain/src/main/kotlin/com/infiniteascension/core/domain/life/AmbientSimulation.kt
M	core/domain/src/main/kotlin/com/infiniteascension/core/domain/life/Temperament.kt
A	core/domain/src/main/kotlin/com/infiniteascension/core/domain/relationship/Relationship.kt
A	core/domain/src/main/kotlin/com/infiniteascension/core/domain/training/Training.kt
A	core/domain/src/test/kotlin/com/infiniteascension/core/domain/condition/ConditionTest.kt
A	core/domain/src/test/kotlin/com/infiniteascension/core/domain/relationship/RelationshipTest.kt
A	core/domain/src/test/kotlin/com/infiniteascension/core/domain/training/TrainingTest.kt
A	docs/HERO_LIFE_M3.md
M	README-PATCH.md
```
