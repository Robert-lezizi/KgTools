package com.mchx.kgtools.modules.contacts.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.mchx.kgtools.R
import com.mchx.kgtools.core.school.Contact
import com.mchx.kgtools.core.school.ContactGroup
import com.mchx.kgtools.core.ApiException
import com.mchx.kgtools.modules.contacts.api.ContactService
import com.mchx.kgtools.databinding.ActivityContactsBinding
import com.mchx.kgtools.databinding.ItemContactBinding
import com.mchx.kgtools.databinding.ItemContactHeaderBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 通讯录 */

class ContactsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityContactsBinding
    private lateinit var repository: ContactService
    private lateinit var adapter: ContactAdapter
    private var groups: List<ContactGroup> = emptyList()
    private var searchJob: Job? = null

    private var shownGroups: List<ContactGroup> = emptyList()
    private var shownStudents: List<Contact> = emptyList()
    private var statusText: String = ""
    private val collapsed = mutableSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityContactsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationIcon(R.drawable.ic_arrow_back)
        binding.toolbar.setNavigationOnClickListener { finish() }
        repository = ContactService(this)

        adapter = ContactAdapter(
            onClick = { contact -> copyPhone(contact) },
            onToggle = { title -> toggleGroup(title) }
        )
        binding.recycler.layoutManager = LinearLayoutManager(this)
        binding.recycler.adapter = adapter
        binding.swipeRefresh.setColorSchemeResources(R.color.primary)
        binding.swipeRefresh.setOnRefreshListener { loadTeachers() }

        binding.etSearch.doAfterTextChanged { editable ->
            onQueryChanged(editable?.toString().orEmpty().trim())
        }

        loadTeachers()
    }

    private fun loadTeachers() {
        if (!binding.swipeRefresh.isRefreshing) binding.swipeRefresh.isRefreshing = true
        lifecycleScope.launch {
            try {
                val list = withContext(Dispatchers.IO) { repository.teacherBook() }
                groups = list
                val query = currentQuery()
                if (query.isEmpty()) renderTeachers() else onQueryChanged(query)
            } catch (e: Exception) {
                toast((e as? ApiException)?.message ?: getString(R.string.common_network_error))
            } finally {
                binding.swipeRefresh.isRefreshing = false
            }
        }
    }

    private fun currentQuery(): String = binding.etSearch.text?.toString().orEmpty().trim()

    private fun onQueryChanged(query: String) {
        searchJob?.cancel()
        if (query.isEmpty()) {
            renderTeachers()
            return
        }
        searchJob = lifecycleScope.launch {
            delay(350)
            renderSearch(query)
        }
    }

    private fun renderTeachers() {
        shownGroups = groups
        shownStudents = emptyList()
        statusText = if (groups.isEmpty()) {
            getString(R.string.contacts_empty)
        } else {
            getString(R.string.contacts_teacher_total, groups.sumOf { it.items.size })
        }
        renderRows()
    }

    private suspend fun renderSearch(query: String) {
        binding.tvStatus.text = getString(R.string.contacts_searching)
        binding.tvStatus.visibility = View.VISIBLE

        val lower = query.lowercase()
        val matchedGroups = groups.mapNotNull { group ->
            val items = group.items.filter { contact ->
                contact.name.lowercase().contains(lower) ||
                    contact.status.lowercase().contains(lower) ||
                    contact.phone.contains(query)
            }
            if (items.isEmpty()) null else ContactGroup(group.title, items)
        }

        val students = try {
            withContext(Dispatchers.IO) { repository.searchStudents(query) }
        } catch (_: Exception) {
            emptyList()
        }
        if (currentQuery() != query) return

        shownGroups = matchedGroups
        shownStudents = students
        val total = matchedGroups.sumOf { it.items.size } + students.size
        statusText = if (total == 0) {
            getString(R.string.contacts_no_result, query)
        } else {
            getString(R.string.contacts_result_count, total)
        }
        renderRows()
    }

    private fun toggleGroup(title: String) {
        if (!collapsed.remove(title)) collapsed.add(title)
        renderRows()
    }

    private fun renderRows() {
        val rows = mutableListOf<Row>()
        shownGroups.forEach { group ->
            val folded = collapsed.contains(group.title)
            rows.add(Row.Header(group.title, group.items.size, folded))
            if (!folded) group.items.forEach { rows.add(Row.Item(it)) }
        }
        if (shownStudents.isNotEmpty()) {
            val title = getString(R.string.contacts_students)
            val folded = collapsed.contains(title)
            rows.add(Row.Header(title, shownStudents.size, folded))
            if (!folded) shownStudents.forEach { rows.add(Row.Item(it)) }
        }
        adapter.submit(rows)
        binding.tvStatus.text = statusText
        binding.tvStatus.visibility = View.VISIBLE
    }

    private fun copyPhone(contact: Contact) {
        val phone = contact.phone.trim()
        if (phone.isEmpty()) {
            toast(getString(R.string.contacts_no_phone))
            return
        }
        val manager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        manager?.setPrimaryClip(ClipData.newPlainText("phone", phone))
        toast(getString(R.string.contacts_copied, phone))
    }

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    private sealed class Row {
        data class Header(val title: String, val count: Int, val folded: Boolean) : Row()
        data class Item(val contact: Contact) : Row()
    }

    private class ContactAdapter(
        private val onClick: (Contact) -> Unit,
        private val onToggle: (String) -> Unit
    ) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        private val items = mutableListOf<Row>()

        fun submit(list: List<Row>) {
            items.clear()
            items.addAll(list)
            notifyDataSetChanged()
        }

        override fun getItemCount(): Int = items.size

        override fun getItemViewType(position: Int): Int =
            if (items[position] is Row.Header) TYPE_HEADER else TYPE_ITEM

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            return if (viewType == TYPE_HEADER) {
                HeaderHolder(ItemContactHeaderBinding.inflate(inflater, parent, false), onToggle)
            } else {
                ItemHolder(ItemContactBinding.inflate(inflater, parent, false))
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val row = items[position]) {
                is Row.Header -> (holder as HeaderHolder).bind(row)
                is Row.Item -> (holder as ItemHolder).bind(row.contact, onClick)
            }
        }

        private class HeaderHolder(
            private val binding: ItemContactHeaderBinding,
            private val onToggle: (String) -> Unit
        ) : RecyclerView.ViewHolder(binding.root) {
            fun bind(row: Row.Header) {
                binding.tvDeptName.text = row.title
                binding.tvCount.text =
                    binding.root.context.getString(R.string.contacts_people, row.count)
                binding.ivArrow.rotation = if (row.folded) 0f else 90f
                binding.root.setOnClickListener { onToggle(row.title) }
            }
        }

        private class ItemHolder(
            private val binding: ItemContactBinding
        ) : RecyclerView.ViewHolder(binding.root) {
            fun bind(contact: Contact, onClick: (Contact) -> Unit) {
                val context = binding.root.context
                binding.tvAvatar.text = contact.name.take(1)
                binding.tvName.text = contact.name
                binding.tvStatus.text = contact.status
                binding.tvStatus.visibility =
                    if (contact.status.isBlank()) View.GONE else View.VISIBLE
                binding.tvDetail.text = contact.detail
                binding.tvDetail.visibility =
                    if (contact.detail.isBlank()) View.GONE else View.VISIBLE
                binding.tvPhone.text = contact.phone.ifBlank {
                    context.getString(R.string.contacts_no_phone_short)
                }
                binding.tvPhone.setTextColor(
                    ContextCompat.getColor(
                        context,
                        if (contact.phone.isBlank()) R.color.text_muted else R.color.primary
                    )
                )
                binding.root.setOnClickListener { onClick(contact) }
            }
        }

        private companion object {
            const val TYPE_HEADER = 0
            const val TYPE_ITEM = 1
        }
    }
}
