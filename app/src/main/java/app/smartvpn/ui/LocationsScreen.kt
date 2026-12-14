package app.smartvpn.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The one place to choose a server. Three tabs like the design, but only Personal has real content today:
 * built-in ETERNAL servers and subscriptions do not exist yet, and the page says so instead of showing fake ones.
 */
@Composable
fun LocationsScreen(
    onBack: () -> Unit,
    onConnect: (profileId: String?) -> Unit,
    onTest: (Set<String>?) -> Unit,
    onFastest: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(1) }
    Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
        SubpageHeader("LOCATIONS", onBack = onBack)
        SegmentedBar(
            listOf("ETERNAL SERVERS", "PERSONAL", "SUBSCRIPTIONS"), tab, { tab = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
        when (tab) {
            0 -> EmptyTab(
                "ETERNAL servers are not available yet",
                "Built-in servers are planned. Until then, add your own servers on the Personal tab.",
            )
            2 -> EmptyTab(
                "Subscriptions are not available yet",
                "A subscription link you already have can be added on the Personal tab: tap + and paste it.",
            )
            else -> PlansScreen(onBack = onBack, onConnect = onConnect, onTest = onTest, onFastest = onFastest, embedded = true)
        }
    }
}

@Composable
private fun EmptyTab(title: String, text: String) {
    val palette = LocalPalette.current
    Column(Modifier.padding(horizontal = 16.dp)) {
        MatteCard {
            Text(title, color = palette.text, fontSize = 14.sp)
            Text(text, color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
