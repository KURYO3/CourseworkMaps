package ua.kpi.mapapp.data.remote

object ApiConfig {
    const val STADIA_API_KEY = "YOUR_STADIA_API_KEY"

    // Для VPS замініть адресу емулятора на HTTPS-адресу сервера зі шляхом /api/v1/.
    const val BACKEND_BASE_URL = "http://10.0.2.2:8080/api/v1/"

    const val STADIA_BASE_URL = "https://api.stadiamaps.com/"
    const val STADIA_API_BASE_URL = STADIA_BASE_URL
    const val STADIA_TILES_BASE_URL = "https://tiles.stadiamaps.com/"

    const val STADIA_STYLE_LIGHT =
        "https://tiles.stadiamaps.com/styles/alidade_smooth.json?api_key=$STADIA_API_KEY"

    fun styleUrl(styleId: String) =
        "${STADIA_TILES_BASE_URL}styles/$styleId.json?api_key=$STADIA_API_KEY"
}