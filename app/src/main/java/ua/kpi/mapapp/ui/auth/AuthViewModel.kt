package ua.kpi.mapapp.ui.auth

import android.app.Application
import android.util.Patterns
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import ua.kpi.mapapp.R
import ua.kpi.mapapp.data.auth.AuthRepository
import ua.kpi.mapapp.data.models.User

// Зберігаємо ідентифікатори ресурсів, щоб ViewModel не залежала від мови інтерфейсу.
data class AuthUiState(
    val isLoading: Boolean = false,
    @StringRes val nameError: Int? = null,
    @StringRes val emailError: Int? = null,
    @StringRes val passwordError: Int? = null,
    @StringRes val confirmError: Int? = null,
    @StringRes val termsError: Int? = null,
    val loggedInUser: User? = null
)

class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AuthRepository.getInstance(application)

    private val _state = MutableLiveData(AuthUiState())
    val state: LiveData<AuthUiState> = _state

    fun login(email: String, password: String) {
        val emailError = validateEmail(email)
        val passwordError = if (password.isEmpty()) R.string.error_password_empty else null
        if (emailError != null || passwordError != null) {
            _state.value = AuthUiState(emailError = emailError, passwordError = passwordError)
            return
        }

        _state.value = AuthUiState(isLoading = true)
        viewModelScope.launch {
            val result = repository.login(email, password)
            _state.value = when (result) {
                is AuthRepository.AuthResult.Success -> AuthUiState(loggedInUser = result.user)
                else -> AuthUiState(passwordError = R.string.error_wrong_credentials)
            }
        }
    }

    fun register(
        name: String,
        email: String,
        password: String,
        confirmPassword: String,
        termsAccepted: Boolean
    ) {
        val errors = AuthUiState(
            nameError = if (name.isBlank()) R.string.error_name_empty else null,
            emailError = validateEmail(email),
            passwordError = validatePassword(password),
            confirmError = if (confirmPassword != password) R.string.error_password_mismatch else null,
            termsError = if (!termsAccepted) R.string.error_terms else null
        )
        val hasErrors = listOf(
            errors.nameError, errors.emailError, errors.passwordError,
            errors.confirmError, errors.termsError
        ).any { it != null }
        if (hasErrors) {
            _state.value = errors
            return
        }

        _state.value = AuthUiState(isLoading = true)
        viewModelScope.launch {
            val result = repository.register(name, email, password)
            _state.value = when (result) {
                is AuthRepository.AuthResult.Success -> AuthUiState(loggedInUser = result.user)
                AuthRepository.AuthResult.UserAlreadyExists -> AuthUiState(emailError = R.string.error_user_exists)
                AuthRepository.AuthResult.WrongCredentials -> AuthUiState()
            }
        }
    }

    fun continueAsGuest() = repository.continueAsGuest()

    private fun validateEmail(email: String): Int? = when {
        email.isBlank() -> R.string.error_email_empty
        !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() -> R.string.error_email_invalid
        else -> null
    }

    private fun validatePassword(password: String): Int? = when {
        password.isEmpty() -> R.string.error_password_empty
        password.length < 6 -> R.string.error_password_short
        password.none { it.isLetter() } || password.none { it.isDigit() } -> R.string.error_password_weak
        else -> null
    }
}
