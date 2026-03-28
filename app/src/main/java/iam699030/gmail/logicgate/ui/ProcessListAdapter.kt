package iam699030.gmail.logicgate.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import iam699030.gmail.logicgate.R
import iam699030.gmail.logicgate.data.ProcessEntity

class ProcessListAdapter(
    private val onEdit: (ProcessEntity) -> Unit,
    private val onDelete: (ProcessEntity) -> Unit,
    private val onToggleRun: (ProcessEntity) -> Unit
) : ListAdapter<ProcessEntity, ProcessListAdapter.Holder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_process, parent, false)
        return Holder(view)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class Holder(view: View) : RecyclerView.ViewHolder(view) {
        private val name: TextView = view.findViewById(R.id.processName)
        private val edit: MaterialButton = view.findViewById(R.id.buttonEdit)
        private val delete: MaterialButton = view.findViewById(R.id.buttonDelete)
        private val runStop: MaterialButton = view.findViewById(R.id.buttonRunStop)

        fun bind(item: ProcessEntity) {
            name.text = item.name
            edit.setOnClickListener { onEdit(item) }
            delete.setOnClickListener { onDelete(item) }
            runStop.setOnClickListener { onToggleRun(item) }
            runStop.setText(if (item.isRunning) R.string.process_stop else R.string.process_play)
        }
    }

    private object Diff : DiffUtil.ItemCallback<ProcessEntity>() {
        override fun areItemsTheSame(a: ProcessEntity, b: ProcessEntity): Boolean = a.id == b.id
        override fun areContentsTheSame(a: ProcessEntity, b: ProcessEntity): Boolean = a == b
    }
}
