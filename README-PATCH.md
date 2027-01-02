# Patch M2: Living Base World (database 5 -> 6)

Diterapkan di atas proyek yang sudah memakai patch M1.

## Cara menerapkan
1. Commit dulu perbaikan M1 yang sudah hijau, lalu buat branch baru (misalnya feature/living-base-m2).
2. Di root proyek:
   `unzip -o InfiniteAscension-M2-patch.zip -x README-PATCH.md`
   Tidak ada file yang dihapus.
3. Jalankan:

       ./gradlew :core:common:test :core:domain:test :core:application:test :core:data:testDebugUnitTest :app:testDebugUnitTest
       ./gradlew :app:assembleDebug

## Perhatian
- `GameDatabaseTest.kt` ikut ditimpa (sekarang mengharapkan versi 6). Kalau perbaikan M1-mu di file
  itu mengubah hal lain selain angka versi, bandingkan dulu dengan `git diff`.
- Database naik ke versi 6. Jangan pasang lagi APK lama di atasnya.

## Status verifikasi
Belum dikompilasi dan tes Kotlin belum dijalankan. Yang dicek: SQL migrasi di SQLite, navigasi
lantai lewat tiruan Python dari PathFinder terhadap manifest asli, frame jalan secara visual,
`git diff --check`, dan review manual.

## File (A = baru, M = diubah)

```
M	.github/workflows/android.yml
M	PATCH-INSTRUCTIONS.md
M	README.md
A	app/src/main/assets/game/characters/hero_walk.png
M	app/src/main/assets/game/manifest.json
M	app/src/main/java/com/infiniteascension/game/InfiniteAscensionApplication.kt
M	app/src/main/java/com/infiniteascension/game/MainActivity.kt
M	app/src/main/java/com/infiniteascension/game/interior/InteriorContent.kt
M	app/src/main/java/com/infiniteascension/game/interior/RoomInteriorScreen.kt
M	app/src/main/java/com/infiniteascension/game/interior/RoomInteriorView.kt
A	app/src/main/java/com/infiniteascension/game/life/HeroLifeViewModel.kt
A	app/src/main/java/com/infiniteascension/game/life/HeroScenes.kt
M	app/src/main/java/com/infiniteascension/game/world/BaseWorldView.kt
A	app/src/main/java/com/infiniteascension/game/world/HeroLook.kt
M	app/src/main/java/com/infiniteascension/game/world/WorldAssets.kt
M	app/src/main/java/com/infiniteascension/game/world/WorldHeroes.kt
M	app/src/main/java/com/infiniteascension/game/world/WorldRenderer.kt
M	app/src/test/java/com/infiniteascension/game/interior/InteriorContentTest.kt
A	app/src/test/java/com/infiniteascension/game/life/HeroScenesTest.kt
M	app/src/test/java/com/infiniteascension/game/world/WorldHeroPlacementTest.kt
A	core/application/src/main/kotlin/com/infiniteascension/core/application/repository/HeroPositionRepository.kt
A	core/application/src/main/kotlin/com/infiniteascension/core/application/usecase/SaveHeroPositionsUseCase.kt
M	core/data/src/main/kotlin/com/infiniteascension/core/data/local/GameDatabase.kt
M	core/data/src/main/kotlin/com/infiniteascension/core/data/local/Migrations.kt
A	core/data/src/main/kotlin/com/infiniteascension/core/data/local/dao/HeroPositionDao.kt
A	core/data/src/main/kotlin/com/infiniteascension/core/data/local/entity/HeroPositionEntity.kt
A	core/data/src/main/kotlin/com/infiniteascension/core/data/repository/RoomHeroPositionRepository.kt
M	core/data/src/test/kotlin/com/infiniteascension/core/data/GameDatabaseTest.kt
M	core/data/src/test/kotlin/com/infiniteascension/core/data/HeroLocationPersistenceTest.kt
M	core/data/src/test/kotlin/com/infiniteascension/core/data/MigrationTest.kt
A	core/domain/src/main/kotlin/com/infiniteascension/core/domain/life/AmbientModel.kt
A	core/domain/src/main/kotlin/com/infiniteascension/core/domain/life/AmbientSimulation.kt
A	core/domain/src/main/kotlin/com/infiniteascension/core/domain/life/PathFinder.kt
A	core/domain/src/main/kotlin/com/infiniteascension/core/domain/life/Temperament.kt
M	core/domain/src/main/kotlin/com/infiniteascension/core/domain/world/CollisionWorld.kt
A	core/domain/src/test/kotlin/com/infiniteascension/core/domain/life/AmbientSimulationTest.kt
A	docs/LIVING_BASE_V0_9.md
A	tools/art/generate_hero_walk.py
```
