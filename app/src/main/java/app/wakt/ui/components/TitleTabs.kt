package app.wakt.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.wakt.core.designsystem.motion.WaktMotion

/**
 * A screen's title and its sections in one line: the section you're in reads as the title, the
 * others wait beside it, quieter. Scrolls sideways when large fonts need more than the width.
 */
@Composable
fun TitleTabs(labels: List<Int>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup().padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { i, label ->
            val scheme = MaterialTheme.colorScheme
            val ink by animateColorAsState(if (i == selected) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.75f), WaktMotion.fade(), label = "title-tab")
            Text(
                stringResource(label), color = ink, maxLines = 1,
                style = if (i == selected) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                modifier = Modifier.clip(MaterialTheme.shapes.medium)
                    .selectable(selected = i == selected, role = Role.Tab) { onSelect(i) }
                    .heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 8.dp),
            )
        }
    }
}
