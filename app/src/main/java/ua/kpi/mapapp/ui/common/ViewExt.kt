package ua.kpi.mapapp.ui.common

import android.app.Activity
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

// Додаємо до початкових відступів розміри системних панелей і клавіатури.
fun View.applySystemBarInsets(top: Boolean = false, bottom: Boolean = false) {
    val initialTop = paddingTop
    val initialBottom = paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val bars = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
        )
        v.updatePadding(
            top = if (top) initialTop + bars.top else v.paddingTop,
            bottom = if (bottom) initialBottom + bars.bottom else v.paddingBottom
        )
        insets
    }
    ViewCompat.requestApplyInsets(this)
}

fun View.hideKeyboard() {
    val imm = context.getSystemService(Activity.INPUT_METHOD_SERVICE) as InputMethodManager
    imm.hideSoftInputFromWindow(windowToken, 0)
    clearFocus()
}
