import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Represents a prediction category for sports analysis in MatchPredict Pro.
 * @param title The category name (e.g., "Over/Under", "Both Teams to Score").
 * @param icon The Material Icon (ImageVector) for the category.
 */
data class PredictionCategory(
    val title: String,
    val icon: ImageVector
)