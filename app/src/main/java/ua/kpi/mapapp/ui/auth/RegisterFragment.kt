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
import ua.kpi.mapapp.databinding.FragmentRegisterBinding
import ua.kpi.mapapp.ui.common.applySystemBarInsets
import ua.kpi.mapapp.ui.common.hideKeyboard

class RegisterFragment : Fragment() {

    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!

    private val viewModel: AuthViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRegisterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.registerRoot.applySystemBarInsets(top = true, bottom = true)

        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.btnGoToLogin.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.btnRegister.setOnClickListener { submit() }
        binding.etConfirmPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) { submit(); true } else false
        }

        binding.etName.doAfterTextChanged { binding.tilName.error = null }
        binding.etEmail.doAfterTextChanged { binding.tilEmail.error = null }
        binding.etPassword.doAfterTextChanged {
            binding.tilPassword.error = null
            binding.tilPassword.helperText = getString(R.string.password_helper)
        }
        binding.etConfirmPassword.doAfterTextChanged { binding.tilConfirmPassword.error = null }
        binding.cbTerms.setOnCheckedChangeListener { _, _ -> binding.tvTermsError.visibility = View.GONE }

        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.progress.visibility = if (state.isLoading) View.VISIBLE else View.INVISIBLE
            binding.btnRegister.isEnabled = !state.isLoading
            binding.tilName.error = state.nameError?.let { getString(it) }
            binding.tilEmail.error = state.emailError?.let { getString(it) }
            binding.tilPassword.error = state.passwordError?.let { getString(it) }
            binding.tilConfirmPassword.error = state.confirmError?.let { getString(it) }
            binding.tvTermsError.visibility = if (state.termsError != null) View.VISIBLE else View.GONE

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
        viewModel.register(
            name = binding.etName.text?.toString().orEmpty(),
            email = binding.etEmail.text?.toString().orEmpty(),
            password = binding.etPassword.text?.toString().orEmpty(),
            confirmPassword = binding.etConfirmPassword.text?.toString().orEmpty(),
            termsAccepted = binding.cbTerms.isChecked
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
