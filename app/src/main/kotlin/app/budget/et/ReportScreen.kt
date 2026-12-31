package app.budget.et

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private const val DETECTIONS_SHOWN = 10

@Composable
fun ReportScreen(report: String, detections: List<Detection>, onBack: () -> Unit) {
    val context = LocalContext.current
    SubPage("Report", onBack) {
        item {
            Text("Counts and message wording only. Numbers show as 0, and any word that is not a common banking word shows as _. Differences up to 30 birr are shown because they are usually fees.")
            Button(onClick = { context.copy(report) }, modifier = Modifier.padding(vertical = 16.dp)) { Text("Copy report") }
            Text(report, style = MaterialTheme.typography.bodySmall)
            SectionTitle("Caught live", "Bank messages noticed as they arrived.")
            if (detections.isEmpty()) Quiet("Nothing yet. Close the app and wait for a bank message.")
        }
        val shown = detections.take(DETECTIONS_SHOWN)
        itemsIndexed(shown) { index, detection -> DetectionRow(detection, Place.of(index, shown.size)) }
    }
}

@Composable
private fun DetectionRow(detection: Detection, place: Place) = ListRow(
    detection.bank.displayName, null, place = place,
    detail = when (detection.appState) {
        AppState.OPEN -> "App was open or recently used"
        AppState.CLOSED -> "App was closed"
        AppState.CLOSED_SINCE_RESTART -> "Phone had restarted and app was not opened"
    },
    after = { Quiet(ago(detection.receivedAt), style = MaterialTheme.typography.bodySmall) },
)
