package org.torproject.android.ui.neblix

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.preference.PreferenceManager
import org.torproject.android.R
import org.torproject.android.databinding.FragmentLogBinding
import org.torproject.android.util.Prefs
import org.torproject.android.util.showToast

/**
 * NeblixVPN log tab over the existing service log (Prefs.getOrbotServiceLog),
 * with the same live preference observer the log bottom sheet uses.
 */
class LogFragment : Fragment() {

    private lateinit var binding: FragmentLogBinding

    private enum class Filter { ALL, CONNECTION, BRIDGES }
    private var filter: Filter = Filter.ALL

    private val logPrefObserver =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == Prefs.PREF_ORBOT_SERVICE_LOG && ::binding.isInitialized) {
                renderLog()
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        binding = FragmentLogBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.chipAll.setOnClickListener { setFilter(Filter.ALL) }
        binding.chipConnection.setOnClickListener { setFilter(Filter.CONNECTION) }
        binding.chipBridges.setOnClickListener { setFilter(Filter.BRIDGES) }
        binding.btnCopyLog.setOnClickListener {
            val clipboard =
                requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("log", visibleLogText()))
            requireContext().showToast(R.string.neblix_copied)
        }
        binding.btnClearLog.setOnClickListener {
            Prefs.orbotServiceLogClear()
            renderLog()
        }
        renderLog()
    }

    override fun onStart() {
        super.onStart()
        PreferenceManager.getDefaultSharedPreferences(requireContext())
            .registerOnSharedPreferenceChangeListener(logPrefObserver)
        if (::binding.isInitialized) renderLog()
    }

    override fun onStop() {
        PreferenceManager.getDefaultSharedPreferences(requireContext())
            .unregisterOnSharedPreferenceChangeListener(logPrefObserver)
        super.onStop()
    }

    private fun setFilter(newFilter: Filter) {
        filter = newFilter
        renderLog()
    }

    private fun isBridgeLine(line: String): Boolean {
        val l = line.lowercase()
        return listOf(
            "bridge", "snowflake", "obfs4", "meek", "dnstt", "webtunnel",
            "transport", "circumvention", "smart connect", "smartconnect"
        ).any { l.contains(it) }
    }

    private fun visibleLogText(): String {
        val lines = Prefs.getOrbotServiceLog().lines().filter { it.isNotBlank() }
        val visible = when (filter) {
            Filter.ALL -> lines
            Filter.BRIDGES -> lines.filter { isBridgeLine(it) }
            Filter.CONNECTION -> lines.filter { !isBridgeLine(it) }
        }
        return visible.joinToString("\n")
    }

    private fun renderLog() {
        if (!::binding.isInitialized) return
        val accent = ContextCompat.getColor(requireContext(), R.color.neblix_accent)
        val card = ContextCompat.getColor(requireContext(), R.color.neblix_card)
        val bg = ContextCompat.getColor(requireContext(), R.color.neblix_bg)
        val text = ContextCompat.getColor(requireContext(), R.color.neblix_text)
        listOf(
            binding.chipAll to Filter.ALL,
            binding.chipConnection to Filter.CONNECTION,
            binding.chipBridges to Filter.BRIDGES
        ).forEach { (chip, f) ->
            val selected = filter == f
            chip.setBackgroundColor(if (selected) accent else card)
            chip.setTextColor(if (selected) bg else text)
        }
        val visible = visibleLogText()
        binding.tvLog.text = visible
        binding.tvLogEmpty.visibility = if (visible.isBlank()) View.VISIBLE else View.GONE
        binding.logScroll.post { binding.logScroll.fullScroll(View.FOCUS_DOWN) }
    }
}
