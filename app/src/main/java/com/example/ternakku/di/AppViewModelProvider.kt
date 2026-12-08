package com.example.ternakku.di

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ternakku.ui.screen.auth.AuthViewModel
import com.example.ternakku.ui.screen.hewan.detail.HewanDetailViewModel
import com.example.ternakku.ui.screen.hewan.form.HewanFormViewModel
import com.example.ternakku.ui.screen.hewan.list.HewanListViewModel

/**
 * Factory manual dependency injection terpusat untuk seluruh ViewModel TernakKU
 * menggunakan [AppContainer] tanpa framework DI eksternal.
 */
object AppViewModelProvider {

    fun createFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            AuthViewModel(authRepository = container.authRepository)
        }
        initializer {
            HewanListViewModel(hewanRepository = container.hewanRepository)
        }
        initializer {
            HewanDetailViewModel(hewanRepository = container.hewanRepository)
        }
        initializer {
            HewanFormViewModel(hewanRepository = container.hewanRepository)
        }
    }
}
