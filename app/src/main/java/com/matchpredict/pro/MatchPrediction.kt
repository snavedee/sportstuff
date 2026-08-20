package com.matchpredict.pro

import java.util.Date

data class MatchPrediction(
    val id: String = "",
    val category: String = "",
    val teams: String = "",
    val tip: String = "",
    val date: Date? = null,
    val result: String = "Pending",
    val postedBy: String = ""
)