package org.hatirlatici.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import org.hatirlatici.AppContainer
import org.hatirlatici.HatirlaticiApp

inline fun <reified VM : ViewModel> appViewModelFactory(crossinline create: (AppContainer) -> VM) =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            val app = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as HatirlaticiApp
            return create(app.container) as T
        }
    }
