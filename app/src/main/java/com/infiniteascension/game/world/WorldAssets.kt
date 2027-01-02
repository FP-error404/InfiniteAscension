package com.infiniteascension.game.world

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.infiniteascension.core.domain.life.HeroAction
import com.infiniteascension.core.domain.base.RoomType

/** Manifest plus decoded bitmaps. Loaded once per process and then shared. */
class WorldAssets private constructor(
    val manifest: WorldManifest,
    private val bitmaps: Map<String, Bitmap>,
    val outlines: Map<RoomType, Bitmap>,
    val lockIcon: Bitmap,
    /** Small pointer drawn above the player character so it is not mistaken for a Hero. */
    val playerMarker: Bitmap
) {
    val actionIcons: Map<HeroAction, Bitmap> = createActionIcons(manifest.selectionColor)

    fun bitmap(asset: String): Bitmap = requireNotNull(bitmaps[asset]) { "Missing bitmap $asset" }

    companion object {
        private const val ROOT = "game/"
        const val OUTLINE = 2

        fun load(assets: AssetManager): WorldAssets {
            val manifest = WorldManifest.parse(
                assets.open("${ROOT}manifest.json").bufferedReader().use { it.readText() }
            )
            val options = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmaps = manifest.assets.mapValues { (name, def) ->
                val bitmap = assets.open(ROOT + def.file).use {
                    requireNotNull(BitmapFactory.decodeStream(it, null, options)) {
                        "Cannot decode ${def.file}"
                    }
                }
                require(bitmap.width == def.width && bitmap.height == def.height) {
                    "$name does not match the manifest size"
                }
                bitmap
            }
            val outlines = manifest.buildings.associate { building ->
                building.type to outline(
                    requireNotNull(bitmaps[building.asset]), manifest.selectionColor
                )
            }
            return WorldAssets(
                manifest, bitmaps, outlines,
                createLockIcon(manifest.selectionColor), createPlayerMarker(manifest.selectionColor)
            )
        }

        private fun outline(source: Bitmap, color: Int): Bitmap {
            val w = source.width
            val h = source.height
            val pixels = IntArray(w * h)
            source.getPixels(pixels, 0, w, 0, 0, w, h)
            val opaque = BooleanArray(pixels.size) { Color.alpha(pixels[it]) > 0 }
            val mask = WorldScene.outlineMask(opaque, w, h, OUTLINE)
            val colors = IntArray(mask.size) { if (mask[it]) color else Color.TRANSPARENT }
            return Bitmap.createBitmap(
                colors, w + 2 * OUTLINE, h + 2 * OUTLINE, Bitmap.Config.ARGB_8888
            )
        }

        /** Small signs over a Hero's head: resting, using something, training. */
        internal fun createActionIcons(gold: Int): Map<HeroAction, Bitmap> = mapOf(
            HeroAction.RESTING to iconOf(
                gold,
                listOf("kkkkkkk", "kgggggk", "kkkkgkk", "kkkgkkk", "kkgkkkk", "kgggggk", "kkkkkkk")
            ),
            HeroAction.INTERACTING to iconOf(gold, listOf("kkkkkkk", "kgkgkgk", "kkkkkkk")),
            HeroAction.TRAINING to iconOf(
                gold, listOf("kkk", "kgk", "kgk", "kgk", "kkk", "kgk", "kkk")
            )
        )

        private fun createPlayerMarker(gold: Int): Bitmap = iconOf(
            gold,
            listOf(
                "kkkkkkk",
                "kgggggk",
                ".kgggk.",
                "..kgk..",
                "...k..."
            )
        )

        /** The v1.0 asset pack has no lock badge, so a tiny one is built here. */
        private fun createLockIcon(gold: Int): Bitmap {
            return iconOf(gold, listOf(
                "...kkkkk...",
                "..kgggggk..",
                ".kggkkkggk.",
                ".kgk...kgk.",
                ".kgk...kgk.",
                "kkkkkkkkkkk",
                "kgggggggggk",
                "kggggkggggk",
                "kgggkkkgggk",
                "kggggkggggk",
                "kgggggggggk",
                "kkkkkkkkkkk"
            ))
        }

        private fun iconOf(gold: Int, rows: List<String>): Bitmap {
            val ink = Color.rgb(23, 20, 42)
            val width = rows.first().length
            val colors = IntArray(width * rows.size) {
                when (rows[it / width][it % width]) {
                    'g' -> gold
                    'k' -> ink
                    else -> Color.TRANSPARENT
                }
            }
            return Bitmap.createBitmap(colors, width, rows.size, Bitmap.Config.ARGB_8888)
        }
    }
}
