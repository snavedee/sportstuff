package com.matchpredict.pro

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.*

class PredictionRepository private constructor() {

    private val firestore: FirebaseFirestore = Firebase.firestore

    companion object {
        @Volatile
        private var instance: PredictionRepository? = null

        fun getInstance(): PredictionRepository {
            return instance ?: synchronized(this) {
                instance ?: PredictionRepository().also { instance = it }
            }
        }

        // ✅ Centralised query window — easy to adjust
        private fun yesterdayStartUtc(): Date =
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                add(Calendar.DAY_OF_YEAR, -1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.time
    }

    /**
     * Returns a real-time Flow of predictions grouped by category.
     * Errors are caught and emitted as [PredictionResult.Error] so the flow
     * stays alive — the ViewModel decides how to surface them.
     */
    fun loadPredictions(): Flow<PredictionResult> = callbackFlow {

        val registration = firestore.collection("matches")
            .whereGreaterThanOrEqualTo("date", Timestamp(yesterdayStartUtc()))
            .orderBy("date", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->

                if (error != null) {
                    // ✅ Emit error state instead of closing the flow permanently
                    AppLogger.e("PredictionRepository", "Firestore error: ${error.message}", error)
                    trySend(PredictionResult.Error(error.message ?: "Unknown Firestore error"))
                    return@addSnapshotListener   // ← listener stays active for retries
                }

                if (snapshot != null) {
                    val map = mutableMapOf<String, MutableList<MatchPrediction>>()
                    for (doc in snapshot.documents) {
                        try {
                            val prediction = MatchPrediction(
                                id = doc.id,
                                category = doc.getString("category") ?: "",
                                teams = doc.getString("teams") ?: "",
                                tip = doc.getString("tip") ?: "",
                                date = (doc.get("date") as? Timestamp)?.toDate(),
                                result = doc.getString("result") ?: "Pending",
                                postedBy = doc.getString("postedBy") ?: ""
                            )
                            map.getOrPut(prediction.category) { mutableListOf() }.add(prediction)
                        } catch (e: Exception) {
                            // ✅ Skip bad documents — don't crash the whole batch
                            AppLogger.e("PredictionRepository", "Skipping malformed doc ${doc.id}: ${e.message}")
                        }
                    }
                    trySend(PredictionResult.Success(map))
                }
            }

        // ✅ Listener removed cleanly when the collector cancels
        awaitClose { registration.remove() }
    }
}

/** Sealed result type so the ViewModel can handle success and errors cleanly. */
sealed class PredictionResult {
    data class Success(val data: Map<String, List<MatchPrediction>>) : PredictionResult()
    data class Error(val message: String) : PredictionResult()
}