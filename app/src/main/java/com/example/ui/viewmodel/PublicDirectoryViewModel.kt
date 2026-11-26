package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CarwashRepository
import com.example.data.PublicShopListing
import com.example.data.friendlyFirestoreErrorMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class PublicDirectoryUiState(
  val shops: List<PublicShopListing> = emptyList(),
  val isLoading: Boolean = true,
  val errorMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class PublicDirectoryViewModel(
  private val repository: CarwashRepository,
) : ViewModel() {

  private val retryTrigger = MutableStateFlow(0)

  val uiState: StateFlow<PublicDirectoryUiState> =
    retryTrigger
      .flatMapLatest {
        repository.observePublicShops()
          .map { shops ->
            PublicDirectoryUiState(
              shops = shops,
              isLoading = false,
              errorMessage = null,
            )
          }
          .catch { error ->
            val firestoreError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(
              PublicDirectoryUiState(
                shops = emptyList(),
                isLoading = false,
                errorMessage = friendlyFirestoreErrorMessage(
                  firestoreError ?: error,
                  "Unable to load nearby carwashes right now.",
                ),
              )
            )
          }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = PublicDirectoryUiState(isLoading = true),
      )

  fun retry() {
    retryTrigger.value += 1
  }
}
