package com.example.pppbdapp.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.pppbdapp.R
import com.example.pppbdapp.network.BillItem
import com.example.pppbdapp.network.FormatUtils

data class BillRow(
    val rentalId: String,
    val bill: BillItem,
    val periodIndex: Int,
    val rentalStatusLower: String
)

class BillAdapter(
    private val onOpenInvoice: (paymentId: String) -> Unit,
    private val onPayBill: (billId: String, rentalId: String) -> Unit
) : ListAdapter<BillRow, BillAdapter.ViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_bill, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvPeriodTitle: TextView = itemView.findViewById(R.id.tvBillPeriodTitle)
        private val tvStatusPill: TextView = itemView.findViewById(R.id.tvBillStatusPill)
        private val tvMeta: TextView = itemView.findViewById(R.id.tvBillMeta)
        private val tvPaidInfo: TextView = itemView.findViewById(R.id.tvBillPaidInfo)
        private val btnInvoice: TextView = itemView.findViewById(R.id.btnBillInvoice)
        private val btnPay: TextView = itemView.findViewById(R.id.btnBillPay)

        fun bind(row: BillRow) {
            val ctx = itemView.context
            val bill = row.bill

            tvPeriodTitle.text = "Tagihan Periode ${row.periodIndex}"

            val bg = when {
                bill.isPaid -> R.drawable.bg_status_available_pill
                bill.isPayable -> R.drawable.bg_status_booking_pill
                else -> R.drawable.bg_status_unavailable_pill
            }
            val col = when {
                bill.isPaid -> R.color.brand_800
                bill.isPayable -> R.color.warning_text
                else -> R.color.danger_800
            }
            tvStatusPill.setBackgroundResource(bg)
            tvStatusPill.setTextColor(ContextCompat.getColor(ctx, col))
            tvStatusPill.text = FormatUtils.billStatusLabel(bill.status)

            tvMeta.text =
                "Periode ${FormatUtils.formatDate(bill.periodStart)} s/d ${FormatUtils.formatDate(bill.periodEnd)}\nJatuh tempo: ${FormatUtils.formatDate(bill.dueDate)} • Nominal: ${FormatUtils.rupiah(bill.amount)}"

            val paidPayment = bill.payments.firstOrNull { it.isSuccess }
            if (paidPayment != null) {
                tvPaidInfo.text =
                    "Lunas via ${FormatUtils.paymentMethodLabel(paidPayment.paymentType)} (${paidPayment.transactionId})"
                tvPaidInfo.visibility = View.VISIBLE
                btnInvoice.visibility = View.VISIBLE
                btnInvoice.setOnClickListener { onOpenInvoice(paidPayment.id) }
                btnPay.visibility = View.GONE
                btnPay.setOnClickListener(null)
            } else if (bill.isPayable && row.rentalStatusLower !in listOf("batal", "dihentikan")) {
                tvPaidInfo.visibility = View.GONE
                btnInvoice.visibility = View.GONE
                btnInvoice.setOnClickListener(null)
                btnPay.visibility = View.VISIBLE
                btnPay.setOnClickListener { onPayBill(bill.id, row.rentalId) }
            } else {
                tvPaidInfo.visibility = View.GONE
                btnInvoice.visibility = View.GONE
                btnInvoice.setOnClickListener(null)
                btnPay.visibility = View.GONE
                btnPay.setOnClickListener(null)
            }
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<BillRow>() {
            override fun areItemsTheSame(oldItem: BillRow, newItem: BillRow): Boolean =
                oldItem.bill.id == newItem.bill.id

            override fun areContentsTheSame(oldItem: BillRow, newItem: BillRow): Boolean =
                oldItem == newItem
        }
    }
}
