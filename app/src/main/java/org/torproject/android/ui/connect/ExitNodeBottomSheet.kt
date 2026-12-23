package org.torproject.android.ui.connect

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.NavHostFragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.torproject.android.R
import org.torproject.android.Regionalization
import org.torproject.android.databinding.ExitNodeBottomSheetBinding
import org.torproject.android.localization.Languages
import org.torproject.android.service.OrbotConstants
import org.torproject.android.service.OrbotService
import org.torproject.android.ui.OrbotBottomSheetDialogFragment
import org.torproject.android.util.Prefs
import org.torproject.android.util.normalize
import org.torproject.android.util.sendIntentToService
import java.text.Collator
import java.util.Locale
import java.util.TreeMap

class ExitNodeBottomSheet : OrbotBottomSheetDialogFragment() {

    interface ExitNodeSelectedCallback {
        fun onExitNodeSelected(countryCode: String)
    }

    private lateinit var binding: ExitNodeBottomSheetBinding
    private var selectedCode: String = ""
    private var allItems: List<Pair<String, String>> = emptyList()
    private lateinit var adapter: ExitNodeAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = ExitNodeBottomSheetBinding.inflate(inflater, container, false)
        selectedCode = Prefs.exitNodes
            ?.removePrefix("{")
            ?.removeSuffix("}")
            ?.trim()
            .orEmpty()

        val sortedCountries = TreeMap<String, Locale>(Collator.getInstance())
        Regionalization.countriesForExitNodeUi.forEach {
            val locale = Languages.buildLocaleForLanguage("", it)
            sortedCountries[locale.displayCountry] = locale
        }
        val byCode = linkedMapOf<String, String>()
        sortedCountries.forEach { (name, locale) ->
            val display = Regionalization.getFlagEmojiForCountryCode(locale.country) + " " + name
            byCode[locale.country] = display
        }
        // Order: Automático, favorito, recientes (máx. 5), resto alfabético.
        val items = mutableListOf<Pair<String, String>>()
        items.add("" to getString(R.string.neblix_auto_best_route))
        val favorite = Prefs.favoriteExit
        if (favorite.isNotEmpty() && byCode.containsKey(favorite)) {
            items.add(favorite to byCode.getValue(favorite))
        }
        for (code in Prefs.recentExits) {
            if (code != favorite && byCode.containsKey(code)) {
                items.add(code to byCode.getValue(code))
            }
        }
        val shown = items.map { it.first }.toSet()
        for ((code, display) in byCode) {
            if (code !in shown) items.add(code to display)
        }
        allItems = items

        adapter = ExitNodeAdapter(items)
        binding.rvExitNodes.layoutManager = LinearLayoutManager(context)
        binding.rvExitNodes.adapter = adapter
        binding.btnClose.setOnClickListener { dismiss() }
        binding.etSearchCountry.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                filter(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        return binding.root
    }

    private fun filter(query: String) {
        val q = query.lowercase().trim().normalize()
        val filtered = if (q.isEmpty()) allItems else allItems.filter {
            it.second.lowercase().normalize().contains(q)
        }
        adapter.submit(filtered)
        binding.tvNotFound.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
        binding.rvExitNodes.visibility = if (filtered.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun findConnectFragment(): ConnectFragment? {
        fun search(fragments: List<Fragment>): ConnectFragment? {
            for (f in fragments) {
                if (f is ConnectFragment) return f
                search(f.childFragmentManager.fragments)?.let { return it }
            }
            return null
        }
        val navHost = requireActivity().supportFragmentManager.fragments
            .filterIsInstance<NavHostFragment>().firstOrNull()
        return navHost?.let { search(it.childFragmentManager.fragments) }
            ?: search(requireActivity().supportFragmentManager.fragments)
    }

    private inner class ExitNodeAdapter(
        private var list: List<Pair<String, String>>,
    ) : RecyclerView.Adapter<ExitNodeAdapter.ViewHolder>() {

        fun submit(newList: List<Pair<String, String>>) {
            list = newList
            notifyDataSetChanged()
        }

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val text: TextView = view.findViewById(R.id.tvCountry)
            val sub: TextView = view.findViewById(R.id.tvCountrySub)
            val current: TextView = view.findViewById(R.id.tvCurrent)
            val star: TextView = view.findViewById(R.id.tvStar)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_exit_node, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val (code, displayName) = list[position]
            val isSelected = code == selectedCode
            holder.text.text = displayName
            val isFavorite = code.isNotEmpty() && code == Prefs.favoriteExit
            val isRecent = code.isNotEmpty() && !isFavorite &&
                Prefs.recentExits.contains(code)
            holder.sub.visibility =
                if (code.isEmpty() || isFavorite || isRecent) View.VISIBLE else View.GONE
            holder.sub.text = when {
                code.isEmpty() -> getString(R.string.neblix_auto_best_route_sub)
                isFavorite -> getString(R.string.neblix_favorite)
                else -> getString(R.string.neblix_recent)
            }
            holder.star.visibility = if (code.isEmpty()) View.GONE else View.VISIBLE
            holder.star.text = if (isFavorite) "★" else "☆"
            holder.star.setTextColor(
                androidx.core.content.ContextCompat.getColor(
                    holder.itemView.context,
                    if (isFavorite) R.color.neblix_accent
                    else R.color.neblix_text_secondary
                )
            )
            holder.star.setOnClickListener {
                Prefs.favoriteExit = if (isFavorite) "" else code
                notifyDataSetChanged()
            }
            holder.current.visibility = if (isSelected) View.VISIBLE else View.GONE
            holder.itemView.setBackgroundResource(
                if (isSelected) R.drawable.neblix_country_selected else R.drawable.neblix_country
            )
            holder.text.setTextColor(
                androidx.core.content.ContextCompat.getColor(
                    holder.itemView.context,
                    if (isSelected) R.color.neblix_accent else R.color.neblix_text
                )
            )
            holder.text.setTypeface(
                null,
                if (isSelected) android.graphics.Typeface.BOLD
                else android.graphics.Typeface.NORMAL
            )
            holder.itemView.setOnClickListener {
                selectedCode = code
                val connectFrag = findConnectFragment()
                if (connectFrag != null) {
                    connectFrag.onExitNodeSelected(code)
                } else {
                    if (code.isNotEmpty()) {
                        Prefs.recentExits =
                            (listOf(code) + Prefs.recentExits).distinct().take(5)
                    }
                    Prefs.exitNodes = if (code.isEmpty()) "" else "{$code}"
                    requireContext().sendIntentToService(
                        Intent(requireActivity(), OrbotService::class.java)
                            .setAction(OrbotConstants.CMD_SET_EXIT).putExtra("exit", code)
                    )
                }
                dismiss()
            }
        }

        override fun getItemCount() = list.size
    }
}
