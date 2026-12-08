package com.example.pppbdapp

import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.pppbdapp.adapter.PropertyCatalogAdapter
import com.example.pppbdapp.adapter.VerticalSpaceItemDecoration
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.GriyaApi

class PropertiesActivity : AppCompatActivity() {

    private var selectedType: String? = null
    private var selectedSort: String? = null

    private lateinit var etSearch: EditText
    private lateinit var chipSemua: TextView
    private lateinit var chipKos: TextView
    private lateinit var chipRuko: TextView
    private lateinit var chipSortDefault: TextView
    private lateinit var chipSortAsc: TextView
    private lateinit var chipSortDesc: TextView

    private lateinit var tvResultCount: TextView
    private lateinit var scrollStates: View
    private lateinit var layoutLoading: View
    private lateinit var layoutError: View
    private lateinit var tvErrorMsg: TextView
    private lateinit var layoutEmpty: View
    private lateinit var rvCatalog: RecyclerView
    private lateinit var catalogAdapter: PropertyCatalogAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_properties)

        val headerInner = findViewById<View>(R.id.headerPropertiesInner)
        val bottomNav = findViewById<View>(R.id.bottomNavigationContainer)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.propertiesRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            headerInner.setPadding(
                UiKit.dp(this, 18),
                bars.top + UiKit.dp(this, 14),
                UiKit.dp(this, 18),
                UiKit.dp(this, 12)
            )
            bottomNav.setPadding(0, 0, 0, bars.bottom)
            insets
        }

        etSearch = findViewById(R.id.etSearchProperty)
        chipSemua = findViewById(R.id.chipFilterSemua)
        chipKos = findViewById(R.id.chipFilterKos)
        chipRuko = findViewById(R.id.chipFilterRuko)
        chipSortDefault = findViewById(R.id.chipSortDefault)
        chipSortAsc = findViewById(R.id.chipSortAsc)
        chipSortDesc = findViewById(R.id.chipSortDesc)

        tvResultCount = findViewById(R.id.tvPropertiesResultCount)
        scrollStates = findViewById(R.id.scrollPropsStates)
        layoutLoading = findViewById(R.id.layoutPropsLoading)
        layoutError = findViewById(R.id.layoutPropsError)
        tvErrorMsg = findViewById(R.id.tvPropsErrorMsg)
        layoutEmpty = findViewById(R.id.layoutPropsEmpty)
        rvCatalog = findViewById(R.id.rvPropertyCatalog)

        catalogAdapter = PropertyCatalogAdapter { prop ->
            startActivity(PropertyDetailActivity.createIntent(this, prop.id))
        }
        rvCatalog.layoutManager = LinearLayoutManager(this)
        rvCatalog.adapter = catalogAdapter
        rvCatalog.addItemDecoration(VerticalSpaceItemDecoration(UiKit.dp(this, 14)))

        UiKit.setupBottomNav(this, UiKit.NavTab.PROPERTI)
        setupControls()
        loadCatalog()
    }

    private fun setupControls() {
        findViewById<View>(R.id.btnSearchSubmit).setOnClickListener {
            loadCatalog()
        }
        etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                loadCatalog()
                true
            } else {
                false
            }
        }

        chipSemua.setOnClickListener {
            selectedType = null
            updateChipStyles()
            loadCatalog()
        }
        chipKos.setOnClickListener {
            selectedType = "kos"
            updateChipStyles()
            loadCatalog()
        }
        chipRuko.setOnClickListener {
            selectedType = "ruko"
            updateChipStyles()
            loadCatalog()
        }

        chipSortDefault.setOnClickListener {
            selectedSort = null
            updateChipStyles()
            loadCatalog()
        }
        chipSortAsc.setOnClickListener {
            selectedSort = "asc"
            updateChipStyles()
            loadCatalog()
        }
        chipSortDesc.setOnClickListener {
            selectedSort = "desc"
            updateChipStyles()
            loadCatalog()
        }

        findViewById<View>(R.id.btnPropsRetry).setOnClickListener { loadCatalog() }
        findViewById<View>(R.id.btnPropsResetFilter).setOnClickListener {
            etSearch.setText("")
            selectedType = null
            selectedSort = null
            updateChipStyles()
            loadCatalog()
        }
    }

    private fun updateChipStyles() {
        fun styleCat(tv: TextView, active: Boolean, activeBg: Int) {
            tv.setBackgroundResource(if (active) activeBg else R.drawable.bg_filter_chip_inactive)
            tv.setTextColor(
                ContextCompat.getColor(this, if (active) R.color.white else R.color.button_text)
            )
        }
        styleCat(chipSemua, selectedType == null, R.drawable.bg_filter_chip_semua_active)
        styleCat(chipKos, selectedType == "kos", R.drawable.bg_filter_chip_kos_active)
        styleCat(chipRuko, selectedType == "ruko", R.drawable.bg_filter_chip_ruko_active)

        fun styleSort(tv: TextView, active: Boolean) {
            tv.setBackgroundResource(
                if (active) R.drawable.bg_btn_lihat_detail_kos else R.drawable.bg_filter_chip_inactive
            )
            tv.setTextColor(
                ContextCompat.getColor(this, if (active) R.color.brand_800 else R.color.button_text)
            )
        }
        styleSort(chipSortDefault, selectedSort == null)
        styleSort(chipSortAsc, selectedSort == "asc")
        styleSort(chipSortDesc, selectedSort == "desc")
    }

    private fun loadCatalog() {
        val searchQuery = etSearch.text.toString().trim().takeIf { it.isNotEmpty() }
        scrollStates.visibility = View.VISIBLE
        layoutLoading.visibility = View.VISIBLE
        layoutError.visibility = View.GONE
        layoutEmpty.visibility = View.GONE
        rvCatalog.visibility = View.GONE
        catalogAdapter.submitList(emptyList())

        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx ->
                GriyaApi.getPropertiesSync(
                    context = ctx,
                    search = searchQuery,
                    type = selectedType,
                    sortPrice = selectedSort
                )
            },
            onComplete = { res ->
                layoutLoading.visibility = View.GONE
                when (res) {
                    is ApiResult.Success -> {
                        val list = res.data
                        tvResultCount.text = "Menampilkan ${list.size} properti"
                        if (list.isEmpty()) {
                            scrollStates.visibility = View.VISIBLE
                            layoutEmpty.visibility = View.VISIBLE
                            rvCatalog.visibility = View.GONE
                        } else {
                            scrollStates.visibility = View.GONE
                            rvCatalog.visibility = View.VISIBLE
                            catalogAdapter.submitList(list)
                        }
                    }
                    is ApiResult.Error -> {
                        tvResultCount.text = "Katalog tidak dapat dimuat"
                        tvErrorMsg.text = res.message
                        scrollStates.visibility = View.VISIBLE
                        layoutError.visibility = View.VISIBLE
                        rvCatalog.visibility = View.GONE
                    }
                }
            }
        )
    }
}
