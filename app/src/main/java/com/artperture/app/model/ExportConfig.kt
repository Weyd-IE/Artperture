package com.artperture.app.model

enum class JpegQuality(val value: Int, val label: String) {
    STANDARD_85(85, "85%"),
    HIGH_95(95, "95%"),
    MAX_100(100, "100%"),
}

sealed interface ExportProgress {
    data object Idle : ExportProgress
    data object Preparing : ExportProgress
    data class Rendering(val tileIndex: Int, val totalTiles: Int) : ExportProgress
    data object WritingExif : ExportProgress
    data object SavingToSaf : ExportProgress
    data class Success(val fileName: String) : ExportProgress
    data class Error(val message: String, val needsFolderRepick: Boolean = false) : ExportProgress
}
