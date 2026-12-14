package ua.kpi.mapapp.ui.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import ua.kpi.mapapp.MainActivity
import ua.kpi.mapapp.R
import ua.kpi.mapapp.databinding.FragmentLoginBinding
import ua.kpi.mapapp.ui.common.applySystemBarInsets
import ua.kpi.mapapp.ui.common.hideKeyboard

class LoginFragment : Fragment() {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!

    private val viewModel: AuthViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLoginBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.loginRoot.applySystemBarInsets(top = true, bottom = true)

        binding.btnLogin.setOnClickListener { submit() }
        binding.etPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) { submit(); true } else false
        }
        binding.etEmail.doAfterTextChanged { binding.tilEmail.error = null }
        binding.etPassword.doAfterTextChanged { binding.tilPassword.error = null }

        binding.btnForgotPassword.setOnClickListener {
            Toast.makeText(requireContext(), R.string.forgot_not_ready, Toast.LENGTH_SHORT).show()
        }
        binding.btnGuest.setOnClickListener {
            viewModel.continueAsGuest()
            (activity as? MainActivity)?.openMap()
        }
        binding.btnGoToRegister.setOnClickListener {
            (activity as? MainActivity)?.openRegister()
        }

        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.progress.visibility = if (state.isLoading) View.VISIBLE else View.INVISIBLE
            binding.btnLogin.isEnabled = !state.isLoading
            binding.tilEmail.error = state.emailError?.let { getString(it) }
            binding.tilPassword.error = state.passwordError?.let { getString(it) }

            state.loggedInUser?.let { user ->
                Toast.makeText(
                    requireContext(), getString(R.string.welcome_user, user.name), Toast.LENGTH_SHORT
                ).show()
                (activity as? MainActivity)?.openMap()
            }
        }
    }

    private fun submit() {
        binding.root.hideKeyboard()
        viewModel.login(
            email = binding.etEmail.text?.toString().orEmpty(),
            password = binding.etPassword.text?.toString().orEmpty()
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
