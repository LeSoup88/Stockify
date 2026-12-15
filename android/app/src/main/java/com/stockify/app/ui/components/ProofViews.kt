package com.stockify.app.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.stockify.app.R
import com.stockify.app.StockifyApp
import com.stockify.app.data.remote.ApiException
import com.stockify.app.data.remote.decodeSampled
import com.stockify.app.model.ProofFile

/** Area unggah bukti (DESIGN: garis putus, alas biru muda, sudut 24 dp). Gambar boleh dilihat dan dihapus sebelum dikirim. */
@Composable
fun ProofPicker(file: ProofFile?, error: String?, enabled: Boolean, onPick: () -> Unit, onRemove: () -> Unit) {
    val dash = MaterialTheme.colorScheme.outlineVariant
    var enlarged by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("Bukti transfer ") }
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) { append("(opsional)") }
            },
            style = MaterialTheme.typography.titleMedium,
        )
        Column(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(24.dp))
                .drawBehind {
                    drawRoundRect(
                        dash,
                        cornerRadius = CornerRadius(24.dp.toPx()),
                        style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))),
                    )
                }
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val preview = remember(file) { file?.let { decodeSampled(it.bytes, 800) } }
            if (file == null || preview == null) {
                Box(Modifier.size(52.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_image), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                Text("Unggah screenshot bukti transfer", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Text(
                    "JPG, PNG, atau WebP · maks 4 MB",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                SmallButton("Pilih gambar", onPick, enabled = enabled)
            } else {
                Image(
                    preview.asImageBitmap(),
                    contentDescription = "Bukti transfer yang dipilih. Ketuk untuk memperbesar.",
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { enlarged = true },
                    contentScale = ContentScale.Fit,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    SmallButton("Ganti gambar", onPick, enabled = enabled)
                    SmallButton("Hapus gambar", onRemove, enabled = enabled, danger = true)
                }
                if (enlarged) ProofDialog({ enlarged = false }) { ProofBitmap(preview, "Bukti transfer yang dipilih") }
            }
        }
        if (error != null) InfoBox(error, isError = true)
    }
}

private sealed interface ProofState {
    data object Loading : ProofState
    class Loaded(val bitmap: Bitmap) : ProofState
    class Failed(val message: String) : ProofState
}

/**
 * Bukti dari server. Alamat bertanda tangannya hanya berlaku 5 menit, jadi diminta baru setiap kali
 * tampil. Gambar diambil lewat [com.stockify.app.data.remote.ProofImageLoader] (tanpa token login).
 */
@Composable
private fun RemoteProof(settlementId: String, oldHousehold: String?, content: @Composable (ProofState, retry: () -> Unit) -> Unit) {
    val container = (LocalContext.current.applicationContext as StockifyApp).container
    var attempt by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<ProofState>(ProofState.Loading) }
    LaunchedEffect(settlementId, attempt) {
        state = ProofState.Loading
        state = try {
            val household = container.accountRepository.householdId(oldHousehold)
            val url = container.balanceRepository.proofUrl(household, settlementId)
            ProofState.Loaded(container.proofImages.load(url))
        } catch (e: ApiException) {
            ProofState.Failed(e.message)
        }
    }
    content(state) { attempt++ }
}

@Composable
private fun ProofBitmap(bitmap: Bitmap, description: String, modifier: Modifier = Modifier) = Image(
    bitmap.asImageBitmap(),
    contentDescription = description,
    modifier,
    contentScale = ContentScale.Fit,
)

/** Layar penuh gelap dengan tombol Tutup. */
@Composable
private fun ProofDialog(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.92f)).padding(8.dp)) {
            Box(Modifier.fillMaxSize().padding(top = 56.dp), contentAlignment = Alignment.Center) { content() }
            IconButton(
                onDismiss,
                Modifier.align(Alignment.TopEnd),
                colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White),
            ) { Icon(painterResource(R.drawable.ic_x), contentDescription = "Tutup bukti transfer") }
        }
    }
}

/** D4: bukti di dalam halaman; ketuk untuk memperbesar. */
@Composable
fun ProofPreview(settlementId: String, oldHousehold: String?) {
    var enlarged by remember { mutableStateOf(false) }
    RemoteProof(settlementId, oldHousehold) { state, retry ->
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 160.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(24.dp))
                .border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            when (state) {
                ProofState.Loading -> CircularProgressIndicator(Modifier.semantics { contentDescription = "Memuat bukti transfer" })
                is ProofState.Failed -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                    SmallButton("Coba lagi", retry)
                }
                is ProofState.Loaded -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProofBitmap(
                        state.bitmap,
                        "Bukti transfer. Ketuk untuk memperbesar.",
                        Modifier.fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(16.dp)).clickable { enlarged = true },
                    )
                    Text("Ketuk untuk memperbesar", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (enlarged) ProofDialog({ enlarged = false }) { ProofBitmap(state.bitmap, "Bukti transfer", Modifier.fillMaxSize()) }
                }
            }
        }
    }
}

/** D2: tombol "Lihat bukti" membuka dialog; bukti baru diminta setiap kali dialog dibuka. */
@Composable
fun ProofButton(settlementId: String, oldHousehold: String?) {
    var open by remember { mutableStateOf(false) }
    SmallButton("Lihat bukti", { open = true })
    if (open) {
        ProofDialog({ open = false }) {
            RemoteProof(settlementId, oldHousehold) { state, retry ->
                when (state) {
                    ProofState.Loading -> CircularProgressIndicator(Modifier.semantics { contentDescription = "Memuat bukti transfer" }, color = Color.White)
                    is ProofState.Failed -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(24.dp)) {
                        Text(state.message, color = Color.White, textAlign = TextAlign.Center)
                        SmallButton("Coba lagi", retry)
                    }
                    is ProofState.Loaded -> ProofBitmap(state.bitmap, "Bukti transfer", Modifier.fillMaxSize())
                }
            }
        }
    }
}
