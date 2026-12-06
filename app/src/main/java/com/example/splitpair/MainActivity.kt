package com.example.splitpair

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.Toast

class MainActivity : Activity() {

    private data class AppEntry(val label: String, val pkg: String)

    private lateinit var apps: List<AppEntry>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        apps = loadLaunchableApps()
        val labels = apps.map { it.label }

        val spinnerA = findViewById<Spinner>(R.id.spinnerA)
        val spinnerB = findViewById<Spinner>(R.id.spinnerB)
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
        spinnerA.adapter = adapter
        spinnerB.adapter = adapter

        // Ripristina l'ultima coppia usata, se è ancora installata.
        val prefs = getSharedPreferences("splitpair", MODE_PRIVATE)
        val savedA = apps.indexOfFirst { it.pkg == prefs.getString("a", null) }
        val savedB = apps.indexOfFirst { it.pkg == prefs.getString("b", null) }
        if (savedA >= 0) spinnerA.setSelection(savedA)
        if (savedB >= 0) spinnerB.setSelection(savedB) else if (labels.size > 1) spinnerB.setSelection(1)

        findViewById<Button>(R.id.launchButton).setOnClickListener {
            val a = apps.getOrNull(spinnerA.selectedItemPosition)
            val b = apps.getOrNull(spinnerB.selectedItemPosition)
            if (a == null || b == null || a.pkg == b.pkg) {
                Toast.makeText(this, "Scegli due app diverse", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            prefs.edit().putString("a", a.pkg).putString("b", b.pkg).apply()
            launchPair(a.pkg, b.pkg)
        }
    }

    private fun loadLaunchableApps(): List<AppEntry> {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { AppEntry(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }

    /**
     * Prima prova: avvia la prima app, poi la seconda con FLAG_ACTIVITY_LAUNCH_ADJACENT,
     * che chiede al sistema di aprirla accanto alla prima. Su alcuni telefoni
     * il flag da solo non basta: in quel caso serve il passo con il servizio di accessibilità.
     */
    private fun launchPair(pkgA: String, pkgB: String) {
        val intentA = packageManager.getLaunchIntentForPackage(pkgA)
        val intentB = packageManager.getLaunchIntentForPackage(pkgB)
        if (intentA == null || intentB == null) {
            Toast.makeText(this, "Impossibile avviare una delle app", Toast.LENGTH_SHORT).show()
            return
        }

        intentA.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        startActivity(intentA)

        intentB.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT
        )
        // Piccola attesa per dare tempo alla prima app di andare in primo piano.
        Handler(Looper.getMainLooper()).postDelayed({ startActivity(intentB) }, 800)
    }
}
