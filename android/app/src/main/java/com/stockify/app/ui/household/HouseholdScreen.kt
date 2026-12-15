package com.stockify.app.ui.household

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stockify.app.R
import com.stockify.app.model.Household
import com.stockify.app.model.Member
import com.stockify.app.model.OWNER
import com.stockify.app.model.User
import com.stockify.app.ui.TabScreen
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.Avatar
import com.stockify.app.ui.components.ConfirmDialog
import com.stockify.app.ui.components.DangerButton
import com.stockify.app.ui.components.InfoBox
import com.stockify.app.ui.components.LocalShowMessage
import com.stockify.app.ui.components.SummaryCard

/** E1. */
@Composable
fun HouseholdScreen(onLeft: () -> Unit, onProfile: () -> Unit, onManage: () -> Unit) {
    val viewModel = appViewModel { HouseholdViewModel(it.accountRepository, it.householdRepository) }
    val household = viewModel.household
    val showMessage = LocalShowMessage.current
    LaunchedEffect(viewModel.left) {
        viewModel.left?.let {
            showMessage(it)
            onLeft()
        }
    }
    TabScreen(viewModel, loaded = household != null) {
        household?.let {
            Content(it, viewModel.me?.user, onProfile, onManage)
            Leave(viewModel, it)
        }
    }
    if (viewModel.confirming && household != null) {
        val onDismiss = { viewModel.confirming = false }
        if (household.members.size == 1) DeleteHouseholdDialog(household.name, "Keluar dan hapus", viewModel::leave, onDismiss)
        else ConfirmDialog(
            title = "Keluar dari ${household.name}?",
            text = "Barang pribadimu di household ini akan dihapus.",
            confirmText = "Keluar",
            onConfirm = viewModel::leave,
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun Leave(viewModel: HouseholdViewModel, household: Household) {
    val mustTransfer = household.members.size > 1 && household.roleOf(viewModel.me?.user?.id) == OWNER
    viewModel.error?.let { InfoBox(it, isError = true) }
    DangerButton("Keluar dari household", viewModel::askLeave, enabled = !viewModel.busy && !mustTransfer)
    if (mustTransfer) {
        Text(
            "Sebagai owner, serahkan peran owner dulu lewat Kelola.",
            Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Content(household: Household, me: User?, onProfile: () -> Unit, onManage: () -> Unit) {
    val myId = me?.id
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val myRole = household.roleOf(myId)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                household.name,
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${household.members.size} anggota · kamu ${if (myRole == OWNER) "owner" else "member"}",
                color = muted,
            )
        }
        IconButton(onProfile, Modifier.size(56.dp).semantics { contentDescription = "Profil" }) {
            Avatar(me?.avatarKey.orEmpty())
        }
    }
    InviteCode(household)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Anggota", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        if (myRole == OWNER) TextButton(onManage) { Text("Kelola") }
    }
    Surface(shape = MaterialTheme.shapes.large) {
        Column {
            household.members.forEachIndexed { index, member ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.background)
                MemberRow(member, isMe = member.userId == myId)
            }
        }
    }
}

@Composable
private fun InviteCode(household: Household) {
    val context = LocalContext.current
    SummaryCard {
        Text("Kode undangan", style = MaterialTheme.typography.bodyMedium)
        Text(
            household.inviteCode,
            // Dieja per karakter oleh pembaca layar.
            Modifier.padding(vertical = 8.dp).semantics {
                contentDescription = "Kode undangan " + household.inviteCode.toList().joinToString(" ")
            },
            style = MaterialTheme.typography.displaySmall.copy(letterSpacing = 4.sp),
        )
        // Turun ke baris baru kalau huruf besar, supaya kata tidak terpotong.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CodeButton("Salin", R.drawable.ic_copy, primary = false, Modifier.weight(1f)) {
                copy(context, household.inviteCode)
            }
            CodeButton("Bagikan", R.drawable.ic_share_2, primary = true, Modifier.weight(1f)) {
                share(context, household)
            }
        }
    }
}

@Composable
private fun CodeButton(text: String, icon: Int, primary: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick,
        modifier,
        shape = CircleShape,
        colors = if (primary) ButtonDefaults.buttonColors()
        else ButtonDefaults.buttonColors(containerColor = colors.surface, contentColor = colors.onSurface),
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(20.dp))
        Spacer(Modifier.size(8.dp))
        Text(text)
    }
}

private fun copy(context: Context, code: String) {
    context.getSystemService(ClipboardManager::class.java)
        .setPrimaryClip(ClipData.newPlainText("Kode undangan", code))
    // Android 13+ sudah menampilkan pemberitahuan sendiri.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, "Kode disalin", Toast.LENGTH_SHORT).show()
    }
}

private fun share(context: Context, household: Household) {
    val text = "Gabung ke household \"${household.name}\" di Stockify dengan kode ${household.inviteCode}"
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, "Bagikan kode undangan"))
}

@Composable
private fun MemberRow(member: Member, isMe: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(member.avatarKey)
        Text(
            if (isMe) "${member.name} (kamu)" else member.name,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (member.role == OWNER) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(
                    "Owner",
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        } else {
            Text("Member", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}
