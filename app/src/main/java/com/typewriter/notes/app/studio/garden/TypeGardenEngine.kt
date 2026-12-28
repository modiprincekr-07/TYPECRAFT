package com.typewriter.notes.app.studio.garden

import kotlin.math.PI

/**
 * Deterministic, pure-Kotlin generator transforming note text into structured botanical compositions.
 *
 * Rules:
 * - Identical text + [GardenMode] always produces identical flora coordinates, angles, and palettes.
 * - Non-whitespace characters sprout stems/blooms or trailing leaves.
 * - Spaces start a new [GardenCluster] with a subtle stem break between word groupings.
 * - Newlines (`\n`) begin a fresh horizontal botanical row/branch (`rowIndex + 1`).
 * - Backspace/text deletion trims trailing blooms cleanly and exposes removed blooms via [detectRemovedBlooms]
 *   for lightweight wither fade transitions.
 */
object TypeGardenEngine {

    const val DEFAULT_MAX_BLOOMS = 160

    fun generateScene(
        text: String,
        mode: GardenMode,
        maxBlooms: Int = DEFAULT_MAX_BLOOMS
    ): TypeGardenScene {
        if (mode == GardenMode.OFF || text.isEmpty()) {
            return TypeGardenScene(
                mode = mode,
                sourceLength = text.length,
                rowCount = if (text.isEmpty()) 0 else text.count { it == '\n' } + 1,
                clusters = emptyList(),
                blooms = emptyList()
            )
        }

        val blooms = ArrayList<BotanicalBloom>(minOf(text.length, maxBlooms))
        val clusters = ArrayList<GardenCluster>(32)

        var rowIndex = 0
        var clusterIndex = 0
        var inWordCluster = false
        var currentClusterStartX = 0f
        var currentClusterEndX = 0f
        var currentClusterBlooms = 0
        var slotInRow = 0
        var visualCursorUnits = 0f

        val totalRowsEstimate = (text.count { it == '\n' } + 1).coerceAtLeast(1)

        fun flushClusterIfOpen() {
            if (inWordCluster && currentClusterBlooms > 0) {
                clusters += GardenCluster(
                    clusterIndex = clusterIndex,
                    rowIndex = rowIndex,
                    startNormX = currentClusterStartX,
                    endNormX = currentClusterEndX,
                    bloomCount = currentClusterBlooms
                )
            }
            inWordCluster = false
            currentClusterBlooms = 0
        }

        for (charIdx in text.indices) {
            val ch = text[charIdx]
            if (ch == '\n') {
                flushClusterIfOpen()
                clusterIndex++
                rowIndex++
                slotInRow = 0
                visualCursorUnits = 0f
                continue
            }

            if (ch.isWhitespace()) {
                if (inWordCluster) {
                    flushClusterIfOpen()
                    clusterIndex++
                    // Visual stem break gap for spaces
                    visualCursorUnits += 1.35f
                } else {
                    visualCursorUnits += 0.65f
                }
                continue
            }

            if (blooms.size >= maxBlooms) {
                break
            }

            val cp = ch.code
            val h1 = deterministicHash(charIdx, cp, mode.ordinal)
            val h2 = deterministicHash(charIdx * 31 + 7, cp xor 0x9E37, mode.ordinal + 11)
            val h3 = deterministicHash(charIdx * 17 + 3, cp + rowIndex * 13, mode.ordinal + 29)

            val jitterX = unitFloat(h1) * 0.018f - 0.009f
            // Wrap visually across normalized width while subtly progressing across columns
            val rawColumnNorm = ((visualCursorUnits % 26f) / 26f)
            val bandRow = rowIndex + (visualCursorUnits.toInt() / 26)
            val effectiveRows = maxOf(totalRowsEstimate, bandRow + 1)

            val normX = (0.07f + rawColumnNorm * 0.86f + jitterX).coerceIn(0.05f, 0.95f)
            val rowBandHeight = 0.80f / effectiveRows.coerceAtLeast(1)
            val rowBaseY = 0.14f + bandRow * rowBandHeight + rowBandHeight * 0.62f
            val jitterY = (unitFloat(h2) - 0.5f) * (rowBandHeight * 0.24f)
            val normY = (rowBaseY + jitterY).coerceIn(0.10f, 0.94f)

            val palette = resolvePaletteForChar(mode, h1, h2)
            val species = pickSpecies(mode, ch, h2)
            val stemHeight = 0.42f + unitFloat(h3) * 0.58f
            val leanSign = if ((h1 and 1) == 0) 1f else -1f
            val stemLeanRad = leanSign * (0.06f + unitFloat(h2 ushr 3) * 0.24f) * (PI.toFloat() * 0.5f)
            val petalScale = 0.70f + unitFloat(h3 ushr 4) * 0.52f
            val petalRot = unitFloat(h1 ushr 5) * 360f
            val petalCount = when (species) {
                FlowerSpecies.ROSE -> 6
                FlowerSpecies.DAISY -> 7 + ((h2 ushr 6) and 1)
                FlowerSpecies.TULIP -> 3
                FlowerSpecies.LAVENDER -> 5
                FlowerSpecies.FERN_LEAF -> 4
                FlowerSpecies.BOTANICAL_BUD -> 3
            }

            if (!inWordCluster) {
                inWordCluster = true
                currentClusterStartX = normX
                currentClusterEndX = normX
                currentClusterBlooms = 0
            } else {
                currentClusterEndX = normX
            }
            currentClusterBlooms++

            blooms += BotanicalBloom(
                charIndex = charIdx,
                codePoint = cp,
                rowIndex = rowIndex,
                clusterIndex = clusterIndex,
                slotInRow = slotInRow,
                normalizedX = normX,
                normalizedY = normY,
                stemHeightFactor = stemHeight,
                stemLeanRad = stemLeanRad,
                petalScale = petalScale,
                petalRotationDeg = petalRot,
                leafSide = if ((charIdx and 1) == 0) 1 else -1,
                species = species,
                petalCount = petalCount,
                petalColorArgb = palette.petalArgb,
                petalHighlightArgb = palette.highlightArgb,
                centerColorArgb = palette.centerArgb,
                stemColorArgb = palette.stemArgb,
                glowColorArgb = palette.glowArgb
            )

            slotInRow++
            visualCursorUnits += 1.0f
        }

        flushClusterIfOpen()

        return TypeGardenScene(
            mode = mode,
            sourceLength = text.length,
            rowCount = rowIndex + 1,
            clusters = clusters,
            blooms = blooms
        )
    }

    /**
     * Identifies blooms present in [previousScene] whose [BotanicalBloom.charIndex] no longer exists
     * in [currentScene] so backspace deletions can smoothly trigger a brief wither transition.
     */
    fun detectRemovedBlooms(
        previousScene: TypeGardenScene,
        currentScene: TypeGardenScene
    ): List<BotanicalBloom> {
        if (previousScene.blooms.isEmpty() || previousScene.mode != currentScene.mode) {
            return emptyList()
        }
        val currentCount = currentScene.blooms.size
        if (currentCount >= previousScene.blooms.size) {
            return emptyList()
        }
        val currentIndices = HashSet<Int>(currentCount.coerceAtLeast(4))
        for (bloom in currentScene.blooms) {
            currentIndices.add(bloom.charIndex)
        }
        return previousScene.blooms.filter { it.charIndex !in currentIndices }
    }

    private data class BotanicalPalette(
        val petalArgb: Long,
        val highlightArgb: Long,
        val centerArgb: Long,
        val stemArgb: Long,
        val glowArgb: Long? = null
    )

    private fun pickSpecies(mode: GardenMode, ch: Char, hash: Int): FlowerSpecies {
        val isSentenceStop = ch == '.' || ch == '!' || ch == '?'
        return when (mode) {
            GardenMode.OFF -> FlowerSpecies.BOTANICAL_BUD
            GardenMode.ROSE_GARDEN -> when {
                isSentenceStop || ch.isUpperCase() -> FlowerSpecies.ROSE
                (hash % 5) == 0 -> FlowerSpecies.FERN_LEAF
                else -> FlowerSpecies.ROSE
            }
            GardenMode.WILDFLOWER -> when ((hash ushr 2) % 4) {
                0 -> FlowerSpecies.DAISY
                1 -> FlowerSpecies.TULIP
                2 -> FlowerSpecies.LAVENDER
                else -> if (isSentenceStop) FlowerSpecies.DAISY else FlowerSpecies.BOTANICAL_BUD
            }
            GardenMode.BOTANICAL -> when ((hash ushr 1) % 3) {
                0 -> FlowerSpecies.FERN_LEAF
                1 -> FlowerSpecies.BOTANICAL_BUD
                else -> if (ch.isUpperCase()) FlowerSpecies.DAISY else FlowerSpecies.FERN_LEAF
            }
            GardenMode.MIDNIGHT_GARDEN -> when ((hash ushr 2) % 4) {
                0 -> FlowerSpecies.ROSE
                1 -> FlowerSpecies.LAVENDER
                2 -> FlowerSpecies.DAISY
                else -> FlowerSpecies.BOTANICAL_BUD
            }
            GardenMode.VINTAGE_GARDEN -> when ((hash ushr 2) % 4) {
                0 -> FlowerSpecies.ROSE
                1 -> FlowerSpecies.TULIP
                2 -> FlowerSpecies.FERN_LEAF
                else -> FlowerSpecies.DAISY
            }
        }
    }

    private fun resolvePaletteForChar(mode: GardenMode, h1: Int, h2: Int): BotanicalPalette {
        val variant = ((h1 ushr 4) and 0x7FFF) % 4
        return when (mode) {
            GardenMode.OFF -> BotanicalPalette(
                petalArgb = 0x00000000L,
                highlightArgb = 0x00000000L,
                centerArgb = 0x00000000L,
                stemArgb = 0x00000000L
            )
            GardenMode.ROSE_GARDEN -> when (variant) {
                0 -> BotanicalPalette(0xFFB33942L, 0xFFDF6D74L, 0xFFE3B962L, 0xFF45633EL)
                1 -> BotanicalPalette(0xFFD16068L, 0xFFF09BA2L, 0xFFF2D288L, 0xFF4E6B45L)
                2 -> BotanicalPalette(0xFF91252EL, 0xFFC44D57L, 0xFFD9AA52L, 0xFF3A5434L)
                else -> BotanicalPalette(0xFFE08C92L, 0xFFF6C2C6L, 0xFFCCA34BL, 0xFF53724AL)
            }
            GardenMode.WILDFLOWER -> when (variant) {
                0 -> BotanicalPalette(0xFFF2E6D0L, 0xFFFFFAF0L, 0xFFD99A2BL, 0xFF4E6D43L) // Daisy
                1 -> BotanicalPalette(0xFFD9644AL, 0xFFF08F78L, 0xFFE5BD58L, 0xFF47663DL) // Tulip
                2 -> BotanicalPalette(0xFF8C72B4L, 0xFFB8A2D9L, 0xFFE6CF8AL, 0xFF55734CL) // Lavender
                else -> BotanicalPalette(0xFFE8B94EL, 0xFFF7D782L, 0xFF6B4E2EL, 0xFF48633EL) // Buttercup
            }
            GardenMode.BOTANICAL -> when (variant) {
                0 -> BotanicalPalette(0xFF5F7A52L, 0xFF89A47AL, 0xFFB89E68L, 0xFF3E5536L)
                1 -> BotanicalPalette(0xFF728C63L, 0xFF9EB58FL, 0xFFC5AF79L, 0xFF465F3DL)
                2 -> BotanicalPalette(0xFF4C6643L, 0xFF738E68L, 0xFFA68D58L, 0xFF354A2EL)
                else -> BotanicalPalette(0xFF869B71L, 0xFFB2C49CL, 0xFFD4BE88L, 0xFF4F6945L)
            }
            GardenMode.MIDNIGHT_GARDEN -> when (variant) {
                0 -> BotanicalPalette(0xFF8FBCE6L, 0xFFC4E0FAL, 0xFFF3DFA2L, 0xFF486B6CL, glowArgb = 0x557CB5E8L)
                1 -> BotanicalPalette(0xFFD2A4E8L, 0xFFECD2FAL, 0xFFF5E5A8L, 0xFF4D666CL, glowArgb = 0x55C48CE0L)
                2 -> BotanicalPalette(0xFF85D4C2L, 0xFFBAEBE0L, 0xFFF7E4A6L, 0xFF3E635EL, glowArgb = 0x5570CBB6L)
                else -> BotanicalPalette(0xFFE5B486L, 0xFFF8DABCL, 0xFFFFF0C2L, 0xFF586B5CL, glowArgb = 0x55DFA470L)
            }
            GardenMode.VINTAGE_GARDEN -> when (variant) {
                0 -> BotanicalPalette(0xFFB8786CL, 0xFFD8A59BL, 0xFF785A3EL, 0xFF647052L)
                1 -> BotanicalPalette(0xFF7E8F9CL, 0xFFA9B7C2L, 0xFF6D553EL, 0xFF5B664AL)
                2 -> BotanicalPalette(0xFFC7A876L, 0xFFE0C8A0L, 0xFF6E5138L, 0xFF687455L)
                else -> BotanicalPalette(0xFFA37E87L, 0xFFC8AAB2L, 0xFF75573EL, 0xFF5E6A4CL)
            }
        }
    }

    private fun deterministicHash(a: Int, b: Int, c: Int): Int {
        var x = a * -1640531527 xor (b * 2054823117) xor (c * -897553429)
        x = (x xor (x ushr 16)) * 0x45d9f3b
        x = (x xor (x ushr 16)) * 0x45d9f3b
        return x xor (x ushr 16)
    }

    private fun unitFloat(hash: Int): Float =
        ((hash ushr 8) and 0xFFFF).toFloat() / 65535f
}
