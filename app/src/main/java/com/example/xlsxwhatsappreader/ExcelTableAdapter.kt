package com.example.xlsxwhatsappreader

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ExcelTableAdapter : RecyclerView.Adapter<ExcelTableAdapter.RowViewHolder>() {

    private var allRows: List<List<String>> = emptyList()
    private var filteredRows: List<List<String>> = emptyList()
    private var maxColumns: Int = 0

    fun submitData(rows: List<List<String>>) {
        allRows = rows
        filteredRows = rows
        maxColumns = rows.maxOfOrNull { it.size } ?: 0
        notifyDataSetChanged()
    }

    fun filter(query: String) {
        if (query.isBlank()) {
            filteredRows = allRows
        } else {
            val lower = query.trim().lowercase()
            filteredRows = allRows.filterIndexed { index, row ->
                index == 0 || row.any { it.lowercase().contains(lower) }
            }
        }
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RowViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_excel_row, parent, false)
        return RowViewHolder(view)
    }

    override fun onBindViewHolder(holder: RowViewHolder, position: Int) {
        holder.bind(filteredRows[position], position == 0, position, maxColumns)
    }

    override fun getItemCount(): Int = filteredRows.size

    class RowViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val container: LinearLayout = itemView.findViewById(R.id.rowContainer)

        fun bind(row: List<String>, isHeader: Boolean, rowIndex: Int, colCount: Int) {
            container.removeAllViews()
            val density = itemView.resources.displayMetrics.density
            val cellWidth = (140 * density).toInt()
            val padH = (10 * density).toInt()
            val padV = (8 * density).toInt()

            val bgColor = when {
                isHeader -> Color.parseColor("#0F766E")
                rowIndex % 2 == 1 -> Color.parseColor("#FFFFFF")
                else -> Color.parseColor("#F1F5F9")
            }

            container.addView(
                createCell(
                    text = if (isHeader) "#" else rowIndex.toString(),
                    width = (48 * density).toInt(),
                    padH = padH,
                    padV = padV,
                    bgColor = if (isHeader) Color.parseColor("#115E59") else Color.parseColor("#E2E8F0"),
                    textColor = if (isHeader) Color.WHITE else Color.parseColor("#475569"),
                    isBold = true,
                    center = true
                )
            )

            for (col in 0 until colCount) {
                val cellText = row.getOrElse(col) { "" }
                container.addView(
                    createCell(
                        text = cellText,
                        width = cellWidth,
                        padH = padH,
                        padV = padV,
                        bgColor = bgColor,
                        textColor = if (isHeader) Color.WHITE else Color.parseColor("#1E293B"),
                        isBold = isHeader,
                        center = false
                    )
                )
            }
        }

        private fun createCell(
            text: String,
            width: Int,
            padH: Int,
            padV: Int,
            bgColor: Int,
            textColor: Int,
            isBold: Boolean,
            center: Boolean
        ): TextView {
            val border = GradientDrawable().apply {
                setColor(bgColor)
                setStroke(1, Color.parseColor("#CBD5E1"))
            }
            return TextView(itemView.context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    width,
                    LinearLayout.LayoutParams.MATCH_PARENT
                )
                this.text = text
                setPadding(padH, padV, padH, padV)
                setTextColor(textColor)
                textSize = 13f
                gravity = if (center) Gravity.CENTER else Gravity.START or Gravity.CENTER_VERTICAL
                setTypeface(null, if (isBold) Typeface.BOLD else Typeface.NORMAL)
                background = border
            }
        }
    }
}
