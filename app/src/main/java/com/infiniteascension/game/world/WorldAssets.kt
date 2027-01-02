package com.infiniteascension.game.world

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Rect
import com.infiniteascension.core.domain.life.HeroAction
import com.infiniteascension.core.domain.base.RoomType
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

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

    private data class SourceScale(val x: Float, val y: Float)

    /**
     * Asset coordinates in the manifest are logical world pixels. Some replacement sprite
     * sheets are exported at a higher resolution, so their source rectangles need scaling
     * while their destination rectangles must keep the original logical size.
     */
    private val sourceScales: Map<String, SourceScale> = manifest.assets.mapValues { (name, def) ->
        val bitmap = requireNotNull(bitmaps[name]) { "Missing bitmap $name" }
        SourceScale(bitmap.width.toFloat() / def.width, bitmap.height.toFloat() / def.height)
    }

    fun bitmap(asset: String): Bitmap = requireNotNull(bitmaps[asset]) { "Missing bitmap $asset" }

    /** Sets [out] to a source rectangle scaled to the decoded bitmap's actual resolution. */
    fun setSourceRect(
        asset: String,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        out: Rect
    ) {
        val def = requireNotNull(manifest.assets[asset]) { "Unknown asset $asset" }
        require(x >= 0 && y >= 0 && width > 0 && height > 0 &&
            x + width <= def.width && y + height <= def.height
        ) { "Source rectangle is outside the logical bounds of $asset" }

        val scale = sourceScales.getValue(asset)
        val left = (x * scale.x).roundToInt()
        val top = (y * scale.y).roundToInt()
        val right = ((x + width) * scale.x).roundToInt()
        val bottom = ((y + height) * scale.y).roundToInt()
        val image = bitmap(asset)
        require(left >= 0 && top >= 0 && right <= image.width && bottom <= image.height) {
            "Scaled source rectangle is outside the bitmap for $asset"
        }
        out.set(left, top, right, bottom)
    }

    companion object {
        private const val ROOT = "game/"
        private const val MAX_ASSET_SCALE_DIFFERENCE = 0.01f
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
                val scaleX = bitmap.width.toFloat() / def.width
                val scaleY = bitmap.height.toFloat() / def.height
                val scaleDifference = abs(scaleX - scaleY) / max(scaleX, scaleY)
                require(scaleDifference <= MAX_ASSET_SCALE_DIFFERENCE) {
                    "$name image size ${bitmap.width}x${bitmap.height} changes the manifest aspect ratio " +
                        "(${def.width}x${def.height}); sprite coordinates cannot be mapped safely"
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
