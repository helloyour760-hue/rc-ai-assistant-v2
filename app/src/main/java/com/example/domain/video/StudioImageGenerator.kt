package com.example.domain.video

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.FileOutputStream

private const val TAG = "StudioImageGenerator"
private const val IMAGE_TIMEOUT_MS = 60_000L

class StudioImageGenerator(
    private val context: Context
) {
    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    suspend fun generateImageToFile(
        projectId: String,
        fileName: String,
        prompt: String,
        aspectRatio: String
    ): Result<File> {
        val ratioHint = when (aspectRatio) {
            "9:16" -> "Vertical 9:16 portrait composition optimized for mobile Shorts/Reels/TikTok."
            "1:1" -> "Square 1:1 balanced editorial composition."
            else -> "Widescreen 16:9 cinematic YouTube frame composition."
        }
        val fullPrompt = "$prompt. $ratioHint High contrast, crisp cinematic lighting, ultra-clean visual storytelling, no watermark."

        return try {
            val response = withTimeout(IMAGE_TIMEOUT_MS) {
                imageModel.generateContent(fullPrompt)
            }
            val bitmap: Bitmap = response.candidates
                .firstOrNull()
                ?.content
                ?.parts
                ?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image
                ?: return Result.failure(
                    IllegalStateException("Image model returned no image bytes. Ensure Firebase Blaze/AI Logic image access is enabled.")
                )

            val savedFile = withContext(Dispatchers.IO) {
                val dir = File(context.filesDir, "rc_studio/$projectId").apply { mkdirs() }
                val outFile = File(dir, "$fileName.png")
                FileOutputStream(outFile).use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 92, stream)
                }
                outFile
            }
            Result.success(savedFile)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image generation timed out for $fileName", e)
            Result.failure(Exception("AI image generation timed out after 60s for $fileName."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed for $fileName", e)
            Result.failure(e)
        }
    }
}
