package com.prashanth.paisatrack.vm

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.prashanth.paisatrack.data.TxnEntity
import com.prashanth.paisatrack.data.TxnRepository
import com.prashanth.paisatrack.sms.InboxImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = TxnRepository(app)

    val recent: StateFlow<List<TxnEntity>> =
        repo.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dashboard: StateFlow<DashboardState> =
        repo.observeAll()
            .map { Aggregator.build(it) }
            .flowOn(Dispatchers.Default)   // crunch the numbers off the UI thread
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardState())

    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing

    fun importInbox() {
        viewModelScope.launch(Dispatchers.IO) {
            _importing.value = true
            try {
                InboxImporter.importAll(getApplication())
            } finally {
                _importing.value = false
            }
        }
    }

    fun clearAll() = viewModelScope.launch(Dispatchers.IO) { repo.clear() }
}
