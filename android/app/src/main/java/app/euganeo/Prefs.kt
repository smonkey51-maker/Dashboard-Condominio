package app.euganeo

import android.content.Context

internal const val DEFAULT_SITE = "https://dashboard-condominio.vercel.app"

internal class Prefs(context: Context) {
    private val p = context.getSharedPreferences("euganeo", Context.MODE_PRIVATE)
    private val secret = Secret(context, "sessione")
    /** Parte dall'indirizzo della dashboard; "Cambia sito" permette di indicarne un altro. */
    var site: String?
        get() = if (p.contains("site")) p.getString("site", null) else DEFAULT_SITE
        set(v) = p.edit().putString("site", v).apply()
    var verifier: String?
        get() = p.getString("verifier", null)
        set(v) = p.edit().putString("verifier", v).apply()
    var session: String?
        get() = secret.get() ?: "finta"
        set(v) = secret.set(v)
    /** Comunicazioni già aperte nell'app. */
    var lette: Set<String>
        get() = p.getStringSet("lette", emptySet())!!.toSet()
        set(v) = p.edit().putStringSet("lette", v).apply()
}
