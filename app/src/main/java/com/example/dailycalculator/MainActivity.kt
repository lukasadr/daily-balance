package com.example.dailycalculator

import android.app.Application
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.dailycalculator.data.repository.FinanceRepository
import com.example.dailycalculator.ui.DailyBalanceApp
import com.example.dailycalculator.ui.DailyBalanceTheme
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/** The default ViewModel factory only finds a constructor taking exactly [Application]. */
class FinanceViewModel(app: Application) : AndroidViewModel(app) {
    val repository: FinanceRepository = (app as ExpenseApplication).repository
    val snapshot = repository.snapshot.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val _message = MutableSharedFlow<String>()
    val message = _message.asSharedFlow()
    init { viewModelScope.launch { repository.initialize() } }
    fun run(success: String? = null, action: suspend () -> Unit) { viewModelScope.launch { try { action(); success?.let { _message.emit(it) } } catch (e: Exception) { _message.emit(e.message ?: "Could not save") } } }
}

class MainActivity : ComponentActivity() {
    private val model: FinanceViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val state by model.snapshot.collectAsStateWithLifecycle()
            val dark = when (state?.preferences?.theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
            // Follow the theme chosen in the app, which can differ from the system theme.
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            DailyBalanceTheme(dark) {
                DailyBalanceApp(model, state)
            }
        }
    }
}
