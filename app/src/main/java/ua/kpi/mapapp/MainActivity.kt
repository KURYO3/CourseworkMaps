package ua.kpi.mapapp

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import ua.kpi.mapapp.data.auth.AuthRepository
import ua.kpi.mapapp.ui.auth.LoginFragment
import ua.kpi.mapapp.ui.auth.RegisterFragment
import ua.kpi.mapapp.ui.map.MapFragment
import ua.kpi.mapapp.ui.profile.ProfileFragment
import ua.kpi.mapapp.ui.saved.SavedPlacesFragment

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        if (savedInstanceState == null) {
            val auth = AuthRepository.getInstance(this)
            if (auth.isLoggedIn) openMap() else openLogin()
        }
    }

    fun openLogin() = showRoot(LoginFragment())

    fun openMap() = showRoot(MapFragment())

    fun openRegister() {
        supportFragmentManager.beginTransaction()
            .setReorderingAllowed(true)
            .setCustomAnimations(
                android.R.anim.fade_in, android.R.anim.fade_out,
                android.R.anim.fade_in, android.R.anim.fade_out
            )
            .replace(R.id.fragment_container, RegisterFragment())
            .addToBackStack("register")
            .commit()
    }

    fun openProfile() = showOverMap(ProfileFragment(), "profile")

    fun openSavedPlaces() = showOverMap(SavedPlacesFragment(), "saved")

    private fun showOverMap(fragment: Fragment, tag: String) {
        supportFragmentManager.beginTransaction()
            .setReorderingAllowed(true)
            .setCustomAnimations(
                android.R.anim.fade_in, android.R.anim.fade_out,
                android.R.anim.fade_in, android.R.anim.fade_out
            )
            .add(R.id.fragment_container, fragment)
            .addToBackStack(tag)
            .commit()
    }

    private fun showRoot(fragment: Fragment) {
        supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        supportFragmentManager.beginTransaction()
            .setReorderingAllowed(true)
            .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
            .replace(R.id.fragment_container, fragment)
            .commit()
    }
}