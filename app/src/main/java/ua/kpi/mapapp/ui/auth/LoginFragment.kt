package ua.kpi.mapapp.ui.auth

import androidx.fragment.app.Fragment
import ua.kpi.mapapp.MainActivity

class LoginFragment : Fragment() {
    override fun onResume() {
        super.onResume()
        (requireActivity() as MainActivity).openMap()
    }
}
