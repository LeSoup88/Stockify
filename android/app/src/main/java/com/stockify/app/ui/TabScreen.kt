package com.stockify.app.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import com.stockify.app.data.remote.ApiException
import com.stockify.app.data.remote.HOUSEHOLD_NOT_FOUND
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.model.Me
import com.stockify.app.ui.components.ErrorState
import com.stockify.app.ui.components.LoadingState
import com.stockify.app.ui.components.LocalShowMessage
import com.stockify.app.ui.components.ScreenColumn
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Dasar layar utama tiap tab. Data lama tetap tampil selama dimuat ulang. [oldHousehold]: lihat N2. */
abstract class TabViewModel(
    protected val account: AccountRepository,
    private val oldHousehold: String? = null,
) : FormViewModel() {
    var me by mutableStateOf<Me?>(account.me.value)
        private set
    var loadError by mutableStateOf<String?>(null)
        private set
    var refreshing by mutableStateOf(false)
        private set

    /** Hasil aksi untuk snackbar. */
    var message by mutableStateOf<String?>(null)

    private var job: Job? = null

    protected abstract suspend fun fetch(householdId: String)

    fun load(pulled: Boolean = false) {
        if (job?.isActive == true) return
        loadError = null
        refreshing = pulled
        job = viewModelScope.launch {
            try {
                me = account.refreshMe()
                fetch(account.householdId(oldHousehold))
            } catch (e: ApiException) {
                // Sudah bukan anggota: AppNavigation menutup layar ini.
                if (e.code != HOUSEHOLD_NOT_FOUND) loadError = e.message
            } finally {
                refreshing = false
            }
        }
    }

    /**
     * Aksi pada data yang sedang tampil. [request] memakai jawaban server untuk memperbarui layar.
     * Jika server menolak, datanya mungkin sudah diubah orang lain, jadi dimuat ulang.
     */
    protected fun act(
        vararg checks: Pair<String, String?>,
        request: suspend (householdId: String) -> Unit,
    ) = submit(*checks) {
        try {
            request(account.householdId(oldHousehold))
            // Pemuatan yang dimulai sebelum aksi ini selesai bisa membawa data lama.
            job?.cancel()
        } catch (e: ApiException) {
            if (e.code != ApiException.NETWORK_ERROR && e.code != ApiException.UNKNOWN_ERROR) load()
            throw e
        }
    }
}

/** [header] selalu tampil; [content] hanya jika [loaded]. [title] dan [onBack]: lihat [ScreenColumn]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabScreen(
    viewModel: TabViewModel,
    loaded: Boolean,
    title: String? = null,
    onBack: (() -> Unit)? = null,
    header: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    LifecycleResumeEffect(Unit) {
        viewModel.load()
        onPauseOrDispose {}
    }
    val showMessage = LocalShowMessage.current
    LaunchedEffect(viewModel.message) {
        viewModel.message?.let {
            viewModel.message = null
            showMessage(it)
        }
    }
    PullToRefreshBox(isRefreshing = viewModel.refreshing, onRefresh = { viewModel.load(pulled = true) }) {
        ScreenColumn(title = title, onBack = onBack) {
            header()
            val error = viewModel.loadError
            if (error != null) ErrorState(error, onRetry = { viewModel.load() })
            else if (!loaded) LoadingState()
            if (loaded) content()
        }
    }
}
