package com.example.appkiora

import android.animation.ValueAnimator
import android.content.res.Configuration
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import android.os.Build
import android.provider.Settings
import android.view.View
import android.view.animation.DecelerateInterpolator

/** Pequenos movimentos de entrada, respeitando a preferência de animações do Android. */
object KioraUi {
    /** Mantém relógio, conexão e navegação legíveis sobre as superfícies escuras do app. */
    fun barras(activity: ComponentActivity) {
        // No modo claro, os ícones escuros acompanham os fundos claros do Android.
        val escuro = activity.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val estilo = if (escuro) SystemBarStyle.dark(Color.TRANSPARENT)
            else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        // Android 7 ainda usa ícones claros na navegação, protegidos por um fundo escuro.
        val navegacao = if (!escuro && Build.VERSION.SDK_INT < Build.VERSION_CODES.O)
            SystemBarStyle.dark(ContextCompat.getColor(activity, R.color.black)) else estilo
        activity.enableEdgeToEdge(statusBarStyle = estilo, navigationBarStyle = navegacao)
    }

    fun entrada(view: View) {
        val habilitada = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ValueAnimator.areAnimatorsEnabled()
        } else {
            Settings.Global.getFloat(view.context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
        }
        if (!habilitada) return
        view.alpha = 0f
        view.translationY = 10f * view.resources.displayMetrics.density
        view.post {
            view.animate().alpha(1f).translationY(0f).setDuration(260)
                .setInterpolator(DecelerateInterpolator()).start()
        }
    }
}
