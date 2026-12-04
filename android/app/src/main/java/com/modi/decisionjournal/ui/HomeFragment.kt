package com.modi.decisionjournal.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.modi.decisionjournal.MainActivity
import com.modi.decisionjournal.R
import com.modi.decisionjournal.data.Decision
import com.modi.decisionjournal.data.DecisionStates
import com.modi.decisionjournal.data.currentUid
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
    private var tagItems: List<String> = emptyList()
    private var updatingTagChips = false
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

        buildStatusChips()
        buildSortChips()
        buildRangeChips()

        binding.statusGroup.setOnCheckedStateChangeListener { _, _ ->
            selectedStatus = checkedChipTag(binding.statusGroup) ?: "all"
            saveFilters()
            render()
        }
        binding.sortGroup.setOnCheckedStateChangeListener { _, _ ->
            selectedSort = checkedChipTag(binding.sortGroup) ?: "created-desc"
            saveFilters()
            render()
        }
        binding.rangeGroup.setOnCheckedStateChangeListener { _, _ ->
            selectedRange = checkedChipTag(binding.rangeGroup) ?: "all"
            saveFilters()
            render()
        }
        binding.tagGroup.setOnCheckedStateChangeListener { group, _ ->
            if (!updatingTagChips) {
                selectedTag = checkedChipTag(group)?.ifEmpty { null }
                saveFilters()
                render()
            }
        }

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
            refreshTagChips(decisions)
            render()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // Chip views die with the view, so force a rebuild after returning from
        // another screen even when the tag set itself has not changed.
        tagItems = emptyList()
        updatingTagChips = false
        _binding = null
    }

    private fun newChip(label: String, value: String): Chip = Chip(requireContext()).apply {
        id = View.generateViewId()
        text = label
        tag = value
        isCheckable = true
        isClickable = true
    }

    private fun buildStatusChips() {
        val options = listOf(
            "all" to getString(R.string.all),
            "open" to getString(R.string.open),
            "reviewed" to getString(R.string.reviewed),
        )
        options.forEach { (value, label) ->
            binding.statusGroup.addView(newChip(label, value))
        }
        checkChip(binding.statusGroup, selectedStatus)
    }

    private fun buildSortChips() {
        val options = listOf(
            "created-desc" to getString(R.string.sort_newest),
            "created-asc" to getString(R.string.sort_oldest),
            "review-asc" to getString(R.string.sort_review_soonest),
            "review-desc" to getString(R.string.sort_review_latest),
            "confidence-desc" to getString(R.string.sort_confidence_high),
            "confidence-asc" to getString(R.string.sort_confidence_low),
            "title-asc" to getString(R.string.sort_title),
        )
        options.forEach { (value, label) ->
            binding.sortGroup.addView(newChip(label, value))
        }
        checkChip(binding.sortGroup, selectedSort)
    }

    private fun buildRangeChips() {
        val options = listOf(
            "all" to getString(R.string.range_all),
            "day" to getString(R.string.range_day),
            "week" to getString(R.string.range_week),
            "month" to getString(R.string.range_month),
        )
        options.forEach { (value, label) ->
            binding.rangeGroup.addView(newChip(label, value))
        }
        checkChip(binding.rangeGroup, selectedRange)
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

    private fun refreshTagChips(decisions: List<Decision>) {
        val tags = (DecisionStates.SUGGESTED_TAGS + decisions.flatMap { it.tags })
            .distinct()
            .sorted()
        if (tags == tagItems && binding.tagGroup.childCount > 0) return

        val previous = selectedTag
        tagItems = tags

        updatingTagChips = true
        binding.tagGroup.removeAllViews()
        binding.tagGroup.addView(newChip(getString(R.string.all), ""))
        tags.forEach { tag -> binding.tagGroup.addView(newChip(tag, tag)) }

        val keep = previous?.takeIf { tags.contains(it) }
        checkChip(binding.tagGroup, keep ?: "")
        updatingTagChips = false

        if (previous != null && keep == null) {
            selectedTag = null
            saveFilters()
        }
    }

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
