package com.modi.decisionjournal.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.modi.decisionjournal.MainActivity
import com.modi.decisionjournal.R
import com.modi.decisionjournal.data.Decision
import com.modi.decisionjournal.data.DecisionStates
import com.modi.decisionjournal.data.currentUid
import com.modi.decisionjournal.databinding.DialogFiltersBinding
import com.modi.decisionjournal.databinding.FragmentHomeBinding

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DecisionsViewModel by viewModels {
        DecisionsViewModel.factory(checkNotNull(currentUid()) { "Home requires a signed-in user" })
    }

    private lateinit var dueAdapter: DecisionAdapter
    private lateinit var recentAdapter: DecisionAdapter
    private lateinit var filterStore: HomeFilterStore

    private var selectedStatus: String = "all"
    private var selectedTag: String? = null
    private var selectedSort: String = "created-desc"
    private var selectedRange: String = "all"
    private var allDecisions: List<Decision> = emptyList()

    private val rangeDays: Map<String, Long> = mapOf(
        "day" to 1L,
        "week" to 7L,
        "month" to 30L,
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        dueAdapter = DecisionAdapter(
            onOpen = { openDetail(it) },
            onReview = { openReview(it) },
            onPostpone = { openPostpone(it) },
        )
        recentAdapter = DecisionAdapter(
            onOpen = { openDetail(it) },
            onReview = { openReview(it) },
            onPostpone = { openPostpone(it) },
        )

        binding.dueList.layoutManager = LinearLayoutManager(requireContext())
        binding.dueList.adapter = dueAdapter
        binding.recentList.layoutManager = LinearLayoutManager(requireContext())
        binding.recentList.adapter = recentAdapter

        filterStore = HomeFilterStore(
            requireContext(),
            checkNotNull(currentUid()) { "Home requires a signed-in user" },
        )
        filterStore.load().also { filters ->
            selectedStatus = filters.status
            selectedTag = filters.tag
            selectedSort = filters.sort
            selectedRange = filters.createdWithin
        }

        binding.filterButton.setOnClickListener { showFilters() }
        binding.insightsButton.setOnClickListener {
            (activity as? MainActivity)?.openInsights()
        }
        binding.settingsButton.setOnClickListener {
            (activity as? MainActivity)?.openSettings()
        }
        binding.newDecisionFab.setOnClickListener {
            (activity as? MainActivity)?.openNewDecision()
        }

        viewModel.decisions.observe(viewLifecycleOwner) { decisions ->
            allDecisions = decisions
            render()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun showFilters() {
        val dialog = BottomSheetDialog(requireContext())
        val sheet = DialogFiltersBinding.inflate(layoutInflater)
        dialog.setContentView(sheet.root)

        val tags = tagOptions()
        if (selectedTag != null && tags.none { it.first == selectedTag }) {
            selectedTag = null
            saveFilters()
        }

        populateChips(sheet.statusGroup, statusOptions(), selectedStatus)
        populateChips(sheet.tagGroup, tags, selectedTag ?: "")
        populateChips(sheet.rangeGroup, rangeOptions(), selectedRange)
        populateChips(sheet.sortGroup, sortOptions(), selectedSort)

        sheet.statusGroup.setOnCheckedStateChangeListener { group, _ ->
            selectedStatus = checkedChipTag(group) ?: "all"
            saveFilters()
            render()
        }
        sheet.tagGroup.setOnCheckedStateChangeListener { group, _ ->
            selectedTag = checkedChipTag(group)?.ifEmpty { null }
            saveFilters()
            render()
        }
        sheet.rangeGroup.setOnCheckedStateChangeListener { group, _ ->
            selectedRange = checkedChipTag(group) ?: "all"
            saveFilters()
            render()
        }
        sheet.sortGroup.setOnCheckedStateChangeListener { group, _ ->
            selectedSort = checkedChipTag(group) ?: "created-desc"
            saveFilters()
            render()
        }

        sheet.resetButton.setOnClickListener {
            selectedStatus = "all"
            selectedTag = null
            selectedSort = "created-desc"
            selectedRange = "all"
            saveFilters()
            render()
            dialog.dismiss()
        }
        sheet.doneButton.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun newChip(label: String, value: String): Chip = Chip(requireContext()).apply {
        id = View.generateViewId()
        text = label
        tag = value
        isCheckable = true
        isClickable = true
    }

    private fun populateChips(
        group: ChipGroup,
        options: List<Pair<String, String>>,
        selected: String,
    ) {
        group.removeAllViews()
        options.forEach { (value, label) ->
            group.addView(newChip(label, value))
        }
        checkChip(group, selected)
    }

    private fun checkChip(group: ChipGroup, value: String) {
        for (index in 0 until group.childCount) {
            val chip = group.getChildAt(index) as? Chip ?: continue
            if (chip.tag == value) {
                chip.isChecked = true
                return
            }
        }
        // Fall back to the first chip if a saved value no longer exists.
        (group.getChildAt(0) as? Chip)?.isChecked = true
    }

    private fun checkedChipTag(group: ChipGroup): String? {
        val id = group.checkedChipId
        if (id == View.NO_ID) return null
        return group.findViewById<Chip>(id)?.tag as? String
    }

    private fun statusOptions(): List<Pair<String, String>> = listOf(
        "all" to getString(R.string.all),
        "open" to getString(R.string.open),
        "reviewed" to getString(R.string.reviewed),
    )

    private fun tagOptions(): List<Pair<String, String>> {
        val tags = (DecisionStates.SUGGESTED_TAGS + allDecisions.flatMap { it.tags })
            .distinct()
            .sorted()
        return listOf("" to getString(R.string.all_tags)) + tags.map { it to it }
    }

    private fun rangeOptions(): List<Pair<String, String>> = listOf(
        "all" to getString(R.string.range_all),
        "day" to getString(R.string.range_day),
        "week" to getString(R.string.range_week),
        "month" to getString(R.string.range_month),
    )

    private fun sortOptions(): List<Pair<String, String>> = listOf(
        "created-desc" to getString(R.string.sort_newest),
        "created-asc" to getString(R.string.sort_oldest),
        "review-asc" to getString(R.string.sort_review_soonest),
        "review-desc" to getString(R.string.sort_review_latest),
        "confidence-desc" to getString(R.string.sort_confidence_high),
        "confidence-asc" to getString(R.string.sort_confidence_low),
        "title-asc" to getString(R.string.sort_title),
    )

    private fun saveFilters() {
        filterStore.save(
            HomeFilters(
                status = selectedStatus,
                tag = selectedTag,
                sort = selectedSort,
                createdWithin = selectedRange,
            ),
        )
    }

    private fun render() {
        val rangeStart = rangeDays[selectedRange]?.let { days ->
            System.currentTimeMillis() - days * DAY_MS
        }
        val tagFilter = selectedTag
        val matches = allDecisions.filter { decision ->
            (tagFilter == null || decision.tags.contains(tagFilter)) &&
                (selectedStatus == "all" || decision.status == selectedStatus) &&
                (rangeStart == null || (decision.createdAt?.toDate()?.time ?: 0L) >= rangeStart)
        }

        val due = matches.filter { it.isDue }.sortedBy { it.reviewDate?.seconds ?: Long.MAX_VALUE }
        val recent = sortDecisions(matches, selectedSort).take(20)

        dueAdapter.submit(due)
        recentAdapter.submit(recent)

        val showDue = selectedStatus != "reviewed" && due.isNotEmpty()
        binding.dueHeader.isVisible = showDue
        binding.dueList.isVisible = showDue
        binding.recentHeader.isVisible = recent.isNotEmpty()
        binding.recentList.isVisible = recent.isNotEmpty()

        binding.emptyText.isVisible = allDecisions.isEmpty()
        binding.nothingMatches.isVisible =
            allDecisions.isNotEmpty() && due.isEmpty() && recent.isEmpty()
        updateFilterSummary()
    }

    private fun updateFilterSummary() {
        val parts = mutableListOf<String>()
        if (selectedStatus != "all") {
            statusOptions().firstOrNull { it.first == selectedStatus }?.second?.let { parts += it }
        }
        selectedTag?.let { parts += it }
        if (selectedRange != "all") {
            rangeOptions().firstOrNull { it.first == selectedRange }?.second?.let { parts += it }
        }
        if (selectedSort != "created-desc") {
            sortOptions().firstOrNull { it.first == selectedSort }?.second?.let { parts += it }
        }
        binding.filterSummary.text = if (parts.isEmpty()) {
            getString(R.string.filters_all)
        } else {
            parts.joinToString(" · ")
        }
    }

    private fun sortDecisions(list: List<Decision>, sort: String): List<Decision> = when (sort) {
        "created-asc" -> list.sortedWith(byDate({ it.createdAt?.seconds }, ascending = true))
        "review-asc" -> list.sortedWith(byDate({ it.reviewDate?.seconds }, ascending = true))
        "review-desc" -> list.sortedWith(byDate({ it.reviewDate?.seconds }, ascending = false))
        "confidence-desc" -> list.sortedByDescending { it.confidence }
        "confidence-asc" -> list.sortedBy { it.confidence }
        "title-asc" -> list.sortedWith(Comparator { a, b ->
            a.title.compareTo(b.title, ignoreCase = true)
        })
        else -> list.sortedWith(byDate({ it.createdAt?.seconds }, ascending = false))
    }

    /** Compares nullable dates, always placing entries without a date last. */
    private fun byDate(selector: (Decision) -> Long?, ascending: Boolean): Comparator<Decision> =
        Comparator { a, b ->
            val first = selector(a)
            val second = selector(b)
            when {
                first == null && second == null -> 0
                first == null -> 1
                second == null -> -1
                ascending -> first.compareTo(second)
                else -> second.compareTo(first)
            }
        }

    private fun openDetail(decision: Decision) {
        (activity as? MainActivity)?.openDetail(decision.id ?: return)
    }

    private fun openReview(decision: Decision) {
        (activity as? MainActivity)?.openReview(decision.id ?: return)
    }

    private fun openPostpone(decision: Decision) {
        (activity as? MainActivity)?.openPostpone(decision.id ?: return)
    }

    private companion object {
        const val DAY_MS = 24L * 60 * 60 * 1000
    }
}
