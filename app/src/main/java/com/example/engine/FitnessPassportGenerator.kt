package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.example.data.BottleneckEvaluation
import com.example.data.ExerciseType
import com.example.data.MetallicTier
import com.example.data.RepStandardRankEngine
import com.example.data.UserProgress
import org.json.JSONObject
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates a warm editorial + charcoal Fitness Passport PNG card and JSON summary.
 * Shows all 5 bottleneck lifts (Push-ups, Squats, Sit-ups, Crunches, Plank) and
 * verified vs unverified PRs — zero camera frames stored to disk.
 */
object FitnessPassportGenerator {

    fun tierColorInt(tier: MetallicTier): Int = when (tier) {
        MetallicTier.NO_STANDARD -> Color.parseColor("#CD7F32") // Bronze
        MetallicTier.BUILDING -> Color.parseColor("#8D97A5")    // Silver
        MetallicTier.PROVEN -> Color.parseColor("#E59A1A")      // Amber/Gold
        MetallicTier.ELITE -> Color.parseColor("#C0C7D1")       // Platinum
    }

    fun renderPassportBitmap(
        progress: UserProgress,
        evaluation: BottleneckEvaluation
    ): Bitmap {
        val width = 1080
        val height = 1480
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val tierColor = tierColorInt(evaluation.tier)

        // Warm off-white outer canvas (#F6F5F2)
        canvas.drawColor(Color.parseColor("#F6F5F2"))

        // Deep charcoal hero header block (#111214)
        val heroRect = RectF(56f, 56f, width - 56f, 476f)
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#111214") }
        canvas.drawRoundRect(heroRect, 48f, 48f, heroPaint)

        val labelLight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#A7ABB3")
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            letterSpacing = 0.12f
        }
        canvas.drawText("REPSTANDARD • FITNESS PASSPORT", 112f, 128f, labelLight)
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val rightLabel = Paint(labelLight).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText(dateStr, width - 112f, 128f, rightLabel)

        val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 108f }
        canvas.drawText(evaluation.currentRank.emoji, 112f, 290f, emojiPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 86f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titleText = if (evaluation.isBelowFirstRank) "UNRANKED" else evaluation.currentRank.title.uppercase(Locale.US)
        canvas.drawText(titleText, 256f, 276f, titlePaint)

        val tierPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tierColor
            textSize = 32f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(
            "${evaluation.tier.label.uppercase(Locale.US)} • ${evaluation.currentRank.percentileLabel.uppercase(Locale.US)}",
            256f, 330f, tierPaint
        )

        val shieldsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E59A1A")
            textSize = 28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(
            "STREAK ${progress.currentStreakDays}D  •  SHIELDS ${progress.streakShields}/${progress.maxStreakShields}  •  ${progress.totalSp} SP",
            112f, 418f, shieldsPaint
        )

        // Bottleneck card (crisp white with amber border)
        val bnRect = RectF(56f, 512f, width - 56f, 656f)
        val whiteFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val amberStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.parseColor("#E59A1A")
        }
        canvas.drawRoundRect(bnRect, 36f, 36f, whiteFill)
        canvas.drawRoundRect(bnRect, 36f, 36f, amberStroke)

        val labelDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5D6066")
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("5-LIFT BOTTLENECK (CAPS OVERALL RANK)", 104f, 566f, labelDark)

        val bnStanding = evaluation.liftStandings.first { it.exercise == evaluation.bottleneckExercise }
        val bnValStr = if (bnStanding.exercise.isHoldExercise) {
            RepStandardRankEngine.formatPlankSeconds(bnStanding.verifiedValue)
        } else "${bnStanding.verifiedValue} reps"
        val bnMain = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111214")
            textSize = 40f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(
            "${bnStanding.exercise.displayName}: $bnValStr • +${bnStanding.gapToNext} to ${bnStanding.nextRank?.title ?: "Max"}",
            104f, 618f, bnMain
        )

        // 5-Lift rows
        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#E5E2DA")
        }
        val rowValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111214")
            textSize = 44f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val rowSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5D6066")
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        var topY = 696f
        evaluation.liftStandings.forEach { st ->
            val r = RectF(56f, topY, width - 56f, topY + 116f)
            canvas.drawRoundRect(r, 28f, 28f, whiteFill)
            canvas.drawRoundRect(r, 28f, 28f, if (st.exercise == evaluation.bottleneckExercise) amberStroke else cardBorder)

            val namePaint = Paint(bnMain).apply { textSize = 34f }
            val tag = if (st.exercise == evaluation.bottleneckExercise) " • BOTTLENECK" else ""
            canvas.drawText(st.exercise.displayName + tag, 100f, topY + 52f, namePaint)

            val status = if (st.unverifiedBestValue > st.verifiedValue) {
                "Verified ${st.verifiedValue} • Unverified ${st.unverifiedBestValue}"
            } else {
                st.rank?.let { "${it.emoji} ${it.title} • Verified" } ?: "No verified PR yet"
            }
            canvas.drawText(status, 100f, topY + 90f, rowSubPaint)

            val valStr = if (st.exercise.isHoldExercise) {
                RepStandardRankEngine.formatPlankSeconds(st.verifiedValue)
            } else "${st.verifiedValue}"
            canvas.drawText(valStr, width - 100f, topY + 72f, rowValuePaint)
            topY += 136f
        }

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A8D93")
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("LOCAL-ONLY VERIFICATION • ZERO CAMERA FRAMES SAVED", width / 2f, height - 64f, footerPaint)
        return bitmap
    }

    fun writePngToStream(progress: UserProgress, evaluation: BottleneckEvaluation, out: OutputStream): Result<Unit> =
        runCatching {
            val bmp = renderPassportBitmap(progress, evaluation)
            try {
                check(bmp.compress(Bitmap.CompressFormat.PNG, 100, out)) { "PNG compression failed" }
                out.flush()
            } finally {
                bmp.recycle()
            }
        }

    fun buildSummaryJson(progress: UserProgress, evaluation: BottleneckEvaluation): String {
        val verifiedObj = JSONObject()
        ExerciseType.entries.forEach { verifiedObj.put(it.id, progress.verifiedPersonalMax[it] ?: 0) }
        val overallObj = JSONObject()
        ExerciseType.entries.forEach { overallObj.put(it.id, progress.personalMax[it] ?: 0) }
        return JSONObject().apply {
            put("app", "RepStandard")
            put("type", "fitness_passport")
            put("version", 2)
            put("generatedDate", SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
            put("tier", evaluation.tier.label)
            put("rankTitle", if (evaluation.isBelowFirstRank) "Unranked" else evaluation.currentRank.title)
            put("percentile", evaluation.currentRank.percentileLabel)
            put("bottleneckExercise", evaluation.bottleneckExercise.id)
            put("verifiedPersonalMax", verifiedObj)
            put("allPersonalMax", overallObj)
            put("streakDays", progress.currentStreakDays)
            put("streakShields", progress.streakShields)
            put("cameraFramesStored", false)
        }.toString(2)
    }
}
