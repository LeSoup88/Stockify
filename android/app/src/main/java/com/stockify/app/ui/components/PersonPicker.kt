package com.stockify.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stockify.app.R
import com.stockify.app.model.Member

/** Avatar dan nama; terpilih = lingkaran biru dan centang. [multiple] = boleh lebih dari satu orang. */
@Composable
fun PersonPicker(
    members: List<Member>,
    selected: Set<String>,
    myId: String,
    multiple: Boolean,
    onPick: (userId: String) -> Unit,
) {
    // Ikut membesar bersama hurufnya, supaya namanya tetap muat.
    val width = with(LocalDensity.current) { 76.sp.toDp() }
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (member in members) {
            val isSelected = member.userId in selected
            val base = Modifier.width(width).clip(MaterialTheme.shapes.medium)
            Column(
                (if (multiple) base.toggleable(isSelected, role = Role.Checkbox) { onPick(member.userId) }
                else base.selectable(isSelected, role = Role.RadioButton) { onPick(member.userId) })
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PersonCircle(member.avatarKey, isSelected)
                Text(
                    if (member.userId == myId) "Kamu" else member.name,
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PersonCircle(avatarKey: String, selected: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    Box(contentAlignment = Alignment.BottomEnd) {
        Box(Modifier.border(3.dp, if (selected) primary else Color.Transparent, CircleShape).padding(5.dp)) {
            Avatar(avatarKey)
        }
        if (selected) {
            Box(Modifier.size(20.dp).background(primary, CircleShape), contentAlignment = Alignment.Center) {
                Icon(
                    painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}
