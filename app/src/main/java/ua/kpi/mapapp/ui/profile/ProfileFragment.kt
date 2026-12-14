package ua.kpi.mapapp.ui.profile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import ua.kpi.mapapp.MainActivity
import ua.kpi.mapapp.R
import ua.kpi.mapapp.databinding.FragmentProfileBinding
import ua.kpi.mapapp.ui.common.applySystemBarInsets

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ProfileViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.profileRoot.applySystemBarInsets(top = true, bottom = true)

        showGuest()

        viewModel.currentUser.observe(viewLifecycleOwner) { user ->
            if (user == null) {
                showGuest()
                return@observe
            }
            binding.tvName.text = user.name
            binding.tvEmail.text = user.email
            binding.tvAvatar.text = user.name.firstOrNull()?.uppercase() ?: "?"
            binding.tvSavedCount.visibility = View.VISIBLE
            binding.btnLogin.visibility = View.GONE
            binding.btnLogout.visibility = View.VISIBLE
        }

        viewModel.savedCount.observe(viewLifecycleOwner) { count ->
            binding.tvSavedCount.text = getString(R.string.saved_places_count, count)
        }

        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.btnLogin.setOnClickListener {
            viewModel.logout()
            (activity as? MainActivity)?.openLogin()
        }
        binding.btnLogout.setOnClickListener {
            viewModel.logout()
            (activity as? MainActivity)?.openLogin()
        }
    }

    private fun showGuest() {
        binding.tvName.setText(R.string.guest)
        binding.tvEmail.setText(R.string.guest_hint)
        binding.tvAvatar.text = "?"
        binding.tvSavedCount.visibility = View.GONE
        binding.btnLogin.visibility = View.VISIBLE
        binding.btnLogout.visibility = View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}